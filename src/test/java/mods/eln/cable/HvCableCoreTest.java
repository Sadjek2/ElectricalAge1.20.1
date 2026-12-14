package mods.eln.cable;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link HvCableTier} and {@link HvCableCore} on the production
 * {@link Simulator} configuration {@code Simulator(0.05, 0.05, 50, 0.0025)}.
 */
class HvCableCoreTest {
    private static final double DT = 0.05;

    private static Simulator createProductionSimulator() {
        Simulator simulator = new Simulator(0.05, 0.05, 50, 0.0025);
        simulator.init();
        return simulator;
    }

    @Test
    void tierParametersMatchReference1710Formulas() {
        // MV 200V: P_nom = 4000W, I_nom = 20A, dropFactor = 0.005
        HvCableTier mv = HvCableTier.MV_200V;
        assertEquals(200.0, mv.nominalVoltage(), 1e-9);
        assertEquals(4000.0, mv.nominalPower(), 1e-9);
        assertEquals(260.0, mv.maximalVoltage(), 1e-9);
        assertEquals(24.0, mv.maximalCurrent(), 1e-9);
        assertEquals(0.025, mv.seriesResistanceOhm(), 1e-9);
        double mvMaxDiss = 24.0 * 24.0 * 0.025 * 2.0; // 28.8 W
        assertEquals(mvMaxDiss * 30.0 / 130.0, mv.thermalCapacity(), 1e-9);
        assertEquals(130.0 / mvMaxDiss, mv.thermalRp(), 1e-9);
        assertEquals(0.5 / mv.thermalCapacity() / 2.0, mv.thermalRs(), 1e-9);

        // HV 800V: P_nom = 16000W, I_nom = 20A, dropFactor = 0.0015625
        HvCableTier hv = HvCableTier.HV_800V;
        assertEquals(800.0, hv.nominalVoltage(), 1e-9);
        assertEquals(16000.0, hv.nominalPower(), 1e-9);
        assertEquals(1040.0, hv.maximalVoltage(), 1e-9);
        assertEquals(24.0, hv.maximalCurrent(), 1e-9);
        assertEquals(0.03125, hv.seriesResistanceOhm(), 1e-9);
        double hvMaxDiss = 24.0 * 24.0 * 0.03125 * 2.0; // 36.0 W
        assertEquals(hvMaxDiss * 30.0 / 130.0, hv.thermalCapacity(), 1e-9);
        assertEquals(130.0 / hvMaxDiss, hv.thermalRp(), 1e-9);
        assertEquals(0.5 / hv.thermalCapacity() / 2.0, hv.thermalRs(), 1e-9);

        // VHV 3200V: P_nom = 64000W, I_nom = 20A, dropFactor = 0.0001953125
        HvCableTier vhv = HvCableTier.VHV_3200V;
        assertEquals(3200.0, vhv.nominalVoltage(), 1e-9);
        assertEquals(64000.0, vhv.nominalPower(), 1e-9);
        assertEquals(4160.0, vhv.maximalVoltage(), 1e-9);
        assertEquals(24.0, vhv.maximalCurrent(), 1e-9);
        assertEquals(0.015625, vhv.seriesResistanceOhm(), 1e-9);
        double vhvMaxDiss = 24.0 * 24.0 * 0.015625 * 2.0; // 18.0 W
        assertEquals(vhvMaxDiss * 30.0 / 130.0, vhv.thermalCapacity(), 1e-9);
        assertEquals(130.0 / vhvMaxDiss, vhv.thermalRp(), 1e-9);
        assertEquals(0.5 / vhv.thermalCapacity() / 2.0, vhv.thermalRs(), 1e-9);
    }

    @Test
    void allTiersPassSimulatorCheckThermalLoad() {
        Simulator simulator = createProductionSimulator();
        for (HvCableTier tier : HvCableTier.values()) {
            assertTrue(tier.checkThermalLoad(simulator), "checkThermalLoad failed for " + tier);
        }
    }

    @Test
    void allTiersSurviveNominalVoltageWithoutTripping() {
        for (HvCableTier tier : HvCableTier.values()) {
            Simulator simulator = createProductionSimulator();
            HvCableCore cable = new HvCableCore(tier, () -> 1.0);
            AtomicInteger destructCount = new AtomicInteger();
            cable.setDestructible(new IDestructible() {
                @Override
                public void destruct() {
                    destructCount.incrementAndGet();
                }

                @Override
                public String describe() {
                    return "test-" + tier.registryName();
                }
            });

            ElectricalLoad sourceLoad = new ElectricalLoad();
            sourceLoad.setSerialResistance(0.01);
            ElectricalLoad sinkLoad = new ElectricalLoad();
            sinkLoad.setSerialResistance(0.01);

            VoltageSource source = new VoltageSource("src", sourceLoad, null).setVoltage(tier.nominalVoltage());
            double loadResistance = tier.nominalVoltage() / 10.0; // 10 A (half nominal current)
            Resistor sinkResistor = new Resistor(sinkLoad, null).setResistance(loadResistance);
            ElectricalConnection connIn = new ElectricalConnection(sourceLoad, cable.getElectricalLoad());
            ElectricalConnection connOut = new ElectricalConnection(cable.getElectricalLoad(), sinkLoad);

            simulator.addElectricalLoad(sourceLoad);
            simulator.addElectricalLoad(sinkLoad);
            simulator.addElectricalComponent(source);
            simulator.addElectricalComponent(sinkResistor);
            cable.attachToSimulator(simulator);
            simulator.addElectricalComponent(connIn);
            simulator.addElectricalComponent(connOut);

            for (int i = 0; i < 200; i++) {
                simulator.step();
                cable.postSimulatorStep(DT);
            }

            assertFalse(cable.isDestroyed(), "Cable should survive nominal voltage for " + tier);
            assertEquals(0, destructCount.get());
            assertEquals(tier.nominalVoltage(), cable.getVoltage(), tier.nominalVoltage() * 0.02);
        }
    }

    @Test
    void overvoltageTripsVoltageWatchdogAndQueuesDestruction() {
        for (HvCableTier tier : HvCableTier.values()) {
            Simulator simulator = createProductionSimulator();
            HvCableCore cable = new HvCableCore(tier, () -> 1.0);
            AtomicInteger destructCount = new AtomicInteger();
            cable.setDestructible(new IDestructible() {
                @Override
                public void destruct() {
                    destructCount.incrementAndGet();
                }

                @Override
                public String describe() {
                    return "overvoltage-" + tier.registryName();
                }
            });

            ElectricalLoad sourceLoad = new ElectricalLoad();
            sourceLoad.setSerialResistance(0.01);
            VoltageSource source = new VoltageSource("src", sourceLoad, null).setVoltage(tier.nominalVoltage() * 2.0);
            ElectricalConnection conn = new ElectricalConnection(sourceLoad, cable.getElectricalLoad());

            simulator.addElectricalLoad(sourceLoad);
            simulator.addElectricalComponent(source);
            cable.attachToSimulator(simulator);
            simulator.addElectricalComponent(conn);

            for (int i = 0; i < 400 && !cable.isDestroyed(); i++) {
                simulator.step();
                cable.postSimulatorStep(DT);
            }
            // Flush DestructionQueue on the subsequent simulator step
            simulator.step();

            assertTrue(cable.isDestroyed(), "Overvoltage should destroy cable for " + tier);
            assertEquals(1, destructCount.get());
        }
    }

    @Test
    void overcurrentOverheatsCableAndTripsThermalWatchdog() {
        Simulator simulator = createProductionSimulator();
        HvCableTier tier = HvCableTier.MV_200V;
        HvCableCore cable = new HvCableCore(tier, () -> 1.0);
        AtomicInteger destructCount = new AtomicInteger();
        cable.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destructCount.incrementAndGet();
            }

            @Override
            public String describe() {
                return "overheat-200v";
            }
        });

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.01);
        ElectricalLoad sinkLoad = new ElectricalLoad();
        sinkLoad.setSerialResistance(0.01);

        // Nominal voltage (200V, safe for VoltageWatchdog), but 80A current (>> 24A max)
        VoltageSource source = new VoltageSource("src", sourceLoad, null).setVoltage(tier.nominalVoltage());
        Resistor sinkResistor = new Resistor(sinkLoad, null).setResistance(2.4);
        ElectricalConnection connIn = new ElectricalConnection(sourceLoad, cable.getElectricalLoad());
        ElectricalConnection connOut = new ElectricalConnection(cable.getElectricalLoad(), sinkLoad);

        simulator.addElectricalLoad(sourceLoad);
        simulator.addElectricalLoad(sinkLoad);
        simulator.addElectricalComponent(source);
        simulator.addElectricalComponent(sinkResistor);
        cable.attachToSimulator(simulator);
        simulator.addElectricalComponent(connIn);
        simulator.addElectricalComponent(connOut);

        for (int i = 0; i < 1200 && !cable.isDestroyed(); i++) {
            simulator.step();
            cable.postSimulatorStep(DT);
        }
        // Flush DestructionQueue on the subsequent simulator step
        simulator.step();

        assertTrue(cable.getRelativeTemperatureCelsius() > tier.thermalWarmLimitRelC(),
                "Temperature should exceed 130C relative before destruction");
        assertTrue(cable.isDestroyed(), "Overheating should destroy cable");
        assertEquals(1, destructCount.get());
    }

    @Test
    void detachFromSimulatorRemovesAllLoadsAndProcessesCleanly() {
        Simulator simulator = createProductionSimulator();
        HvCableCore cable = new HvCableCore(HvCableTier.HV_800V, () -> 1.0);
        cable.attachToSimulator(simulator);

        assertTrue(cable.isAttached());
        assertTrue(simulator.isRegistered(cable.getElectricalLoad()));

        cable.detachFromSimulator(simulator);

        assertFalse(cable.isAttached());
        assertFalse(simulator.isRegistered(cable.getElectricalLoad()));

        // Stepping after detach should not throw or alter temperature
        double tempBefore = cable.getRelativeTemperatureCelsius();
        for (int i = 0; i < 20; i++) {
            simulator.step();
        }
        assertEquals(tempBefore, cable.getRelativeTemperatureCelsius(), 1e-9);
    }
}
