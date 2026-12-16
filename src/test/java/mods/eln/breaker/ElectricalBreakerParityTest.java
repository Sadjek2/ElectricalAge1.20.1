package mods.eln.breaker;

import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent 1.7.10 parity and edge-case tests for {@link ElectricalBreakerCore}
 * without Minecraft client bootstrap.
 */
class ElectricalBreakerParityTest {

    private static final double DT = 0.05;

    @Test
    void thermalConstantsMatch1710ElectricalBreakerCutProcess() {
        assertEquals(0.0125, ElectricalBreakerCore.R_S, 1e-12);
        assertEquals(0.025, ElectricalBreakerCore.R_CLOSED, 1e-12);
        assertEquals(3.323, ElectricalBreakerCore.C_THERMAL, 1e-12);
        assertEquals(1.0 / 0.111, ElectricalBreakerCore.R_P, 1e-12);
        assertEquals(130.0, ElectricalBreakerCore.T_WARM_LIMIT, 1e-12);
        assertEquals(104.0, ElectricalBreakerCore.THERMAL_TRIP_THRESHOLD, 1e-12);
    }

    @Test
    void thermalAccumulatorMatchesExact1710FormulaAndTripsAboveThreshold() {
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.setVoltageMin(0.0);
        core.setVoltageMax(500.0);
        core.setAVoltage(50.0);

        // Attach to Simulator with a 50 V source and 0.475 Ohm load (R_total = 0.5 Ohm -> ~100 A).
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();
        // Track expectedT using the pre-trip current on every electricalProcess invocation.
        final double[] expectedT = {0.0};
        sim.addElectricalProcess(dt -> {
            double i = core.getALoad().getCurrent();
            double p = 2.0 * i * i * ElectricalBreakerCore.R_S
                    - 0.9 * expectedT[0] / ElectricalBreakerCore.R_P;
            expectedT[0] = Math.max(0.0, expectedT[0] + (p / ElectricalBreakerCore.C_THERMAL) * dt);
        });
        core.attachToSimulator(sim);
        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(0.475);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        core.setSwitchState(true);
        boolean tripped = false;
        int tripStep = -1;

        for (int step = 1; step <= 50; step++) {
            sim.step();

            assertEquals(expectedT[0], core.getThermalAccumulator(), 1e-9,
                    "Thermal accumulator mismatch at step " + step);

            if (expectedT[0] > 104.0) {
                assertFalse(core.isSwitchState(),
                        "Breaker must trip once T > 104.0 at step " + step);
                tripped = true;
                tripStep = step;
                break;
            } else {
                assertTrue(core.isSwitchState(),
                        "Breaker must remain closed while T <= 104.0 at step " + step);
            }
        }

        assertTrue(tripped, "Breaker should have tripped under ~100 A overcurrent");
        assertTrue(tripStep > 1, "Thermal trip should integrate over multiple steps");
        assertTrue(core.getThermalAccumulator() > 104.0);
    }

    @Test
    void thermalEquilibriumBelowThresholdDoesNotTripAndCoolingDecaysToZero() {
        // At I = 20 A: P_heat = 2 * 400 * 0.0125 = 10 W
        // T_eq = 10 * R_p / 0.9 = 10 / 0.0999 ~= 100.1001 C < 104.0 C
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.setVoltageMax(500.0);
        core.attachToSimulator(sim);

        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        // R_total = 2.5 Ohm -> I = 20 A => R_load = 2.5 - 0.025 = 2.475 Ohm
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(2.475);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        core.setSwitchState(true);
        // Time constant tau = C * R_p / 0.9 ~= 33.26 s; 5000 steps (250 s ~= 7.5 tau) reaches steady state.
        for (int step = 0; step < 5000; step++) {
            sim.step();
        }
        assertTrue(core.isSwitchState(), "20 A steady current should stay below 104.0 C threshold");
        assertEquals(100.1001, core.getThermalAccumulator(), 0.25);

        // Open breaker -> current drops to ~0 -> thermal accumulator cools down toward 0 (> 3 tau = 100 s)
        double peakT = core.getThermalAccumulator();
        core.setSwitchState(false);
        for (int step = 0; step < 2500; step++) {
            sim.step();
        }
        assertTrue(core.getThermalAccumulator() < peakT * 0.05,
                "Thermal accumulator should cool down when open");
        assertTrue(core.getThermalAccumulator() >= 0.0);
    }

    @Test
    void invalidDtIsIgnoredWithoutMutatingThermalAccumulator() {
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.setThermalAccumulator(42.0);
        core.setAVoltage(50.0);
        core.setSwitchState(true);

        core.electricalStep(0.0);
        core.electricalStep(-0.05);
        core.electricalStep(Double.NaN);
        core.electricalStep(Double.POSITIVE_INFINITY);

        assertEquals(42.0, core.getThermalAccumulator(), 1e-12);
        assertTrue(core.isSwitchState());
    }

    @Test
    void voltageBoundariesEnforceHalfOpenIntervalUminInclusiveToUmaxExclusive() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.setVoltageMin(20.0);
        core.setVoltageMax(65.0);
        core.attachToSimulator(sim);

        AtomicInteger stateChanges = new AtomicInteger(0);
        core.setOnSwitchStateChanged(stateChanges::incrementAndGet);

        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(1000.0);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        // Stable inside [20.0, 65.0)
        core.setSwitchState(true);
        for (int i = 0; i < 100; i++) {
            sim.step();
        }
        assertTrue(core.isSwitchState(), "50 V inside [20, 65) should remain closed");

        // Exactly at U_min (20.0 V) -> must stay closed (condition is U < U_min)
        source.setVoltage(20.0);
        sim.step();
        assertTrue(core.isSwitchState(), "U == U_min (20.0 V) should remain closed");

        // Just below U_max (64.99 V) -> must stay closed (condition is U >= U_max)
        source.setVoltage(64.99);
        sim.step();
        assertTrue(core.isSwitchState(), "U < U_max (64.99 V) should remain closed");

        // Exactly at U_max (65.0 V) -> must trip open
        int changesBeforeOver = stateChanges.get();
        source.setVoltage(65.0);
        sim.step();
        assertFalse(core.isSwitchState(), "U == U_max (65.0 V) must trip open");
        assertEquals(changesBeforeOver + 1, stateChanges.get());

        // Re-close at 50 V, then drop just below U_min (19.99 V) -> must trip open
        source.setVoltage(50.0);
        core.setSwitchState(true);
        sim.step();
        assertTrue(core.isSwitchState());

        int changesBeforeUnder = stateChanges.get();
        source.setVoltage(19.99);
        sim.step();
        assertFalse(core.isSwitchState(), "U < U_min (19.99 V) must trip open");
        assertEquals(changesBeforeUnder + 1, stateChanges.get());
    }

    @Test
    void openCircuitIsolatesPortsWithoutSingularMnaMatrix() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.setVoltageMin(0.0);
        core.setVoltageMax(100.0);
        core.attachToSimulator(sim);

        VoltageSource sourceA = new VoltageSource("srcA", core.getALoad(), null).setVoltage(50.0);
        Resistor loadB = new Resistor(core.getBLoad(), null).setResistance(10.0);
        sim.addElectricalComponent(sourceA);
        sim.addElectricalComponent(loadB);

        // Open state: aLoad at ~50 V, bLoad isolated at ~0 V, no NaN/Inf
        assertFalse(core.isSwitchState());
        for (int i = 0; i < 10; i++) {
            sim.step();
            core.postSimulatorStep(DT);
            double vA = core.getALoad().getVoltage();
            double vB = core.getBLoad().getVoltage();
            double iA = core.getALoad().getCurrent();
            double iB = core.getBLoad().getCurrent();

            assertTrue(Double.isFinite(vA) && Double.isFinite(vB), "Voltages must remain finite");
            assertTrue(Double.isFinite(iA) && Double.isFinite(iB), "Currents must remain finite");
            assertEquals(50.0, vA, 1e-4);
            assertTrue(Math.abs(vB) < 1e-6, "bLoad must be isolated from aLoad when open, got " + vB);
            assertTrue(Math.abs(iA) < 1e-6, "Current must be negligible when open, got " + iA);
        }

        // Also verify independent voltage on bLoad while open does not leak to aLoad
        sim.removeElectricalComponent(loadB);
        VoltageSource sourceB = new VoltageSource("srcB", core.getBLoad(), null).setVoltage(24.0);
        sim.addElectricalComponent(sourceB);

        sim.step();
        core.postSimulatorStep(DT);
        assertEquals(50.0, core.getAVoltage(), 1e-4);
        assertEquals(24.0, core.getBVoltage(), 1e-4);

        core.detachFromSimulator(sim);
    }
}
