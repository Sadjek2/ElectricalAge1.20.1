package mods.eln.node;

import mods.eln.core.ElnConfig;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.ThermalLoadInitializer;
import mods.eln.sim.mna.component.Capacitor;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent integration tests for {@link WorldCircuitManager#createSimulator(ElnConfig.SimulationSettings)}
 * and {@link Simulator} multi-rate stepping across frequencies and oversampling settings.
 */
class WorldCircuitManagerConfigTest {

    @Test
    void multiRateSteppingAcrossFrequenciesMatchesExpectedRatesWithoutDrift() {
        double[][] cases = {
                {20.0, 20.0},
                {20.0, 400.0},
                {10.0, 400.0},
                {40.0, 400.0},
                {400.0, 400.0},
                {400.0, 2000.0},
                {1.0, 1.0},
                {30.0, 400.0},
                {60.0, 400.0}
        };

        for (double[] c : cases) {
            double eFreq = c[0];
            double tFreq = c[1];
            double expectedElecDt = 1.0 / eFreq;
            double expectedThermDt = 1.0 / tFreq;

            Simulator sim = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(eFreq, 50, tFreq));
            AtomicInteger elec = new AtomicInteger();
            AtomicInteger therm = new AtomicInteger();
            AtomicInteger slow = new AtomicInteger();

            sim.addElectricalProcess(dt -> {
                assertEquals(expectedElecDt, dt, 1e-12);
                elec.incrementAndGet();
            });
            sim.addThermalFastProcess(dt -> {
                assertEquals(expectedThermDt, dt, 1e-12);
                therm.incrementAndGet();
            });
            sim.addSlowProcess(dt -> {
                assertEquals(WorldCircuitManager.TICK_DT_SECONDS, dt, 1e-12);
                slow.incrementAndGet();
            });

            // 200 ticks = 10.0 seconds
            for (int tick = 0; tick < 200; tick++) {
                sim.step();
            }

            long expectedElec10s = Math.round(eFreq * 10.0);
            long expectedTherm10s = Math.round(tFreq * 10.0);

            assertEquals(200, slow.get(), "Slow process must run once per tick");
            // Simulator fires initial step at t=0.0, so over [0, 10s] step count is [10*f, 10*f + 1] depending on FP boundary
            assertTrue(
                    elec.get() >= expectedElec10s && elec.get() <= expectedElec10s + 1,
                    "Electrical steps over 10s for " + eFreq + " Hz out of range: " + elec.get()
            );
            assertTrue(
                    therm.get() >= expectedTherm10s && therm.get() <= expectedTherm10s + 1,
                    "Fast thermal steps over 10s for " + tFreq + " Hz out of range: " + therm.get()
            );
        }
    }

    @Test
    void default20HzElectricalWith400HzThermalMatches20HzParityStepCounts() {
        Simulator simDefault = WorldCircuitManager.createSimulator(null);
        Simulator simLegacyParity = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(20.0, 1, 20.0));

        AtomicInteger elecDefault = new AtomicInteger();
        AtomicInteger elecLegacy = new AtomicInteger();
        AtomicInteger thermFastDefault = new AtomicInteger();

        simDefault.addElectricalProcess(dt -> elecDefault.incrementAndGet());
        simDefault.addThermalFastProcess(dt -> thermFastDefault.incrementAndGet());
        simLegacyParity.addElectricalProcess(dt -> elecLegacy.incrementAndGet());

        // Simulator runs t=0.0 + t=0.05 on tick 1 (2 electrical steps), then 1 per tick thereafter.
        simDefault.step();
        simLegacyParity.step();
        assertEquals(elecLegacy.get(), elecDefault.get(), "Tick 1 electrical step count must match 20 Hz parity");
        assertEquals(2, elecDefault.get());
        assertEquals(20, thermFastDefault.get());

        for (int tick = 1; tick < 20; tick++) {
            simDefault.step();
            simLegacyParity.step();
        }
        assertEquals(elecLegacy.get(), elecDefault.get(), "1s electrical step count must match 20 Hz parity");
        assertEquals(21, elecDefault.get());
        assertEquals(400, thermFastDefault.get());
    }

    @Test
    void checkThermalLoadReflectsConfiguredThermalFrequency() {
        ThermalLoadInitializer.ThermalParams cableParams = ThermalLoadInitializer.lv50VCableThermal();
        double rs = 1.0 / cableParams.thermalConductance();
        double rp = 1.0 / cableParams.coolingFactor();
        double c = cableParams.thermalMass();

        // At 400 Hz (dt = 0.0025s), fast thermal load is stable
        Simulator fastSim = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(20.0, 50, 400.0));
        assertTrue(fastSim.checkThermalLoad(rs, rp, c));

        // At 20 Hz (dt = 0.05s), C_min ~ 2.01 < 3.323 -> still within limit
        Simulator midSim = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(20.0, 50, 20.0));
        assertTrue(midSim.checkThermalLoad(rs, rp, c));

        // At 10 Hz (dt = 0.1s), C_min ~ 4.02 > 3.323 -> checkThermalLoad throws IllegalStateException
        Simulator slowSim = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(20.0, 50, 10.0));
        assertThrows(IllegalStateException.class, () -> slowSim.checkThermalLoad(rs, rp, c));
    }

    @Test
    void interSystemOversamplingImprovesConvergenceOnPartitionedLargeNetwork() {
        double vLowOs = simulateChainMidpointVoltage(1, 1);
        double vHighOs = simulateChainMidpointVoltage(50, 1);
        double vHighOsSteady = simulateChainMidpointVoltage(50, 10);

        // 120 resistors from 100V (node 0) to node 120 + 1 resistor from node 120 to ground = 121 equal resistors.
        // Node 60 is 61 resistors above ground -> analytical = 100.0 * 61.0 / 121.0 (~50.413223 V).
        double analytical = 100.0 * 61.0 / 121.0;
        assertTrue(Double.isFinite(vLowOs));
        assertTrue(Double.isFinite(vHighOs));
        double errLow = Math.abs(vLowOs - analytical);
        double errHigh = Math.abs(vHighOs - analytical);
        assertTrue(
                errHigh <= errLow + 1e-9,
                "Higher interSystemOverSampling (50 vs 1) should converge at least as close to " + analytical
                        + "V (err50=" + errHigh + ", err1=" + errLow + ")"
        );
        assertEquals(analytical, vHighOsSteady, 1e-3);
    }

    private static double simulateChainMidpointVoltage(int overSampling, int ticks) {
        Simulator sim = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(20.0, overSampling, 400.0));
        int nodeCount = 121;
        ElectricalLoad[] nodes = new ElectricalLoad[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            nodes[i] = new ElectricalLoad();
            // Do not set canBeSimplifiedByLine so RootSystem partitions > 100 states via InterSystemAbstraction
            sim.addElectricalLoad(nodes[i]);
        }
        sim.addElectricalComponent(new VoltageSource("src", nodes[0], null).setVoltage(100.0));
        for (int i = 0; i < nodeCount - 1; i++) {
            sim.addElectricalComponent(new Resistor(nodes[i], nodes[i + 1]).setResistance(1.0));
        }
        sim.addElectricalComponent(new Resistor(nodes[nodeCount - 1], null).setResistance(1.0));

        for (int tick = 0; tick < ticks; tick++) {
            sim.step();
        }
        return nodes[60].getVoltage();
    }

    @Test
    void rcCircuitEnergyTimeScaleRemainsConsistentAcrossElectricalFrequencies() {
        double v20 = simulateRcForOneSecond(20.0);
        double v40 = simulateRcForOneSecond(40.0);
        double v400 = simulateRcForOneSecond(400.0);

        // Analytical: V(1s) = 10 * (1 - exp(-1)) ~= 6.3212 V; higher electrical frequency approaches exact integral.
        double analytical = 10.0 * (1.0 - Math.exp(-1.0));
        assertEquals(analytical, v400, 0.02);
        assertTrue(Math.abs(v400 - analytical) < Math.abs(v40 - analytical));
        assertTrue(Math.abs(v40 - analytical) < Math.abs(v20 - analytical));
    }

    @Test
    void worldCircuitManagerNullGuardsDoNotThrow() {
        assertDoesNotThrow(() -> WorldCircuitManager.register(null, null));
        assertDoesNotThrow(() -> WorldCircuitManager.unregister(null, null));
        assertDoesNotThrow(() -> WorldCircuitManager.refreshConnections(null, null));
        assertDoesNotThrow(() -> WorldCircuitManager.queueDestruction(null, null));
    }

    private static double simulateRcForOneSecond(double electricalFreq) {
        Simulator sim = WorldCircuitManager.createSimulator(ElnConfig.SimulationSettings.of(electricalFreq, 50, 400.0));
        ElectricalLoad src = new ElectricalLoad();
        ElectricalLoad capNode = new ElectricalLoad();
        sim.addElectricalLoad(src);
        sim.addElectricalLoad(capNode);
        sim.addElectricalComponent(new VoltageSource("src", src, null).setVoltage(10.0));
        sim.addElectricalComponent(new Resistor(src, capNode).setResistance(10.0));
        Capacitor cap = new Capacitor(capNode, null);
        cap.setCoulombs(0.1); // tau = R * C = 1.0s
        sim.addElectricalComponent(cap);

        // Include a fast thermal load to exercise mixed electrical/thermal stepping
        ThermalLoad th = new ThermalLoad(0.0, 10.0, 1.0, 10.0);
        sim.addThermalLoad(th);

        for (int tick = 0; tick < 20; tick++) {
            sim.step();
        }
        return capNode.getVoltage();
    }
}
