package mods.eln.sim;

import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 8 mandatory 1.7.10 -> 1.20.1 physics parity reference tests from {@code docs/PHYSICS_RULES.md}.
 */
class PhysicsParityReferenceTest {
    private static final double DT = 0.05;
    private static final double CABLE_RS = ThermalLoadInitializer.cableSeriesResistance(1000.0, 50.0, 0.01);
    private static final double CABLE_CONN_R = CABLE_RS + CABLE_RS; // 0.025 Ohm

    @Test
    void scenario1SingleCableAndLamp() {
        // Node 0: 50V ideal-ish source (R_int=0.0125), Node 1: cable (R_s=0.0125), Node 2: 25 Ohm lamp
        CircuitNetwork net = new CircuitNetwork(3);
        net.addVoltageSource(0, 50.0, CABLE_RS);
        net.addResistor(0, 1, CABLE_CONN_R);
        net.addResistor(1, 2, CABLE_CONN_R);
        net.addLoadToGround(2, 25.0);

        CircuitNetwork.NodeResult[] res = net.solve();
        double expectedI = 50.0 / (CABLE_RS + CABLE_CONN_R + CABLE_CONN_R + 25.0);
        assertEquals(expectedI, res[2].current(), 1e-4);
        assertEquals(expectedI * 25.0, res[2].voltage(), 1e-3);
        assertEquals(expectedI * expectedI * 25.0, res[2].power(), 1e-3);
        // Cable node 1 sees Joule losses I^2 * R_conn = 0.025 * I^2
        assertEquals(expectedI * expectedI * CABLE_CONN_R, res[1].power(), 1e-3);
    }

    @Test
    void scenario2FiveCableChainVoltageDropAndThermalTrajectory() {
        ThermalLoadInitializer.ThermalParams cableTh = ThermalLoadInitializer.lv50VCableThermal();
        // Node 0: 50V source -> Nodes 1..5: 5 cables -> Node 5 has 5 Ohm load (~10A)
        CircuitNetwork net = new CircuitNetwork(6);
        net.addVoltageSource(0, 50.0, 0.0125);
        for (int i = 0; i < 5; i++) {
            net.addResistor(i, i + 1, CABLE_CONN_R);
        }
        net.addLoadToGround(5, 5.0);
        CircuitNetwork.NodeResult[] res = net.solve();

        // Monotonic voltage drop along the chain
        for (int i = 0; i < 5; i++) {
            assertTrue(res[i].voltage() > res[i + 1].voltage(), "Voltage must drop at node " + (i + 1));
        }

        double[] temps = new double[5];
        for (int i = 0; i < 5; i++) {
            temps[i] = ThermalModel.AMBIENT_TEMP_C;
        }

        // Simulate 40 ticks (2.0s) of thermal trajectory with conduction
        for (int tick = 0; tick < 40; tick++) {
            double[] prev = temps.clone();
            for (int i = 0; i < 5; i++) {
                double gSum = 0.0;
                double wSum = 0.0;
                double gPair = cableTh.thermalConductance() / 2.0;
                if (i > 0) {
                    gSum += gPair;
                    wSum += gPair * prev[i - 1];
                }
                if (i < 4) {
                    gSum += gPair;
                    wSum += gPair * prev[i + 1];
                }
                temps[i] = ThermalModel.stepWithConduction(
                        prev[i],
                        res[i + 1].power(),
                        cableTh.coolingFactor(),
                        cableTh.thermalMass(),
                        gSum,
                        wSum,
                        cableTh.maxSelfHeatingRateCPerSec(),
                        DT
                );
            }
        }
        for (int i = 0; i < 5; i++) {
            assertTrue(temps[i] > ThermalModel.AMBIENT_TEMP_C, "Cable " + i + " should heat up");
            assertTrue(temps[i] < 150.0, "10A on 20A cable should stay well below 150C");
        }
    }

    @Test
    void scenario3ThreeBranchLoadDistribution() {
        // Node 0: 50V source -> Node 1: junction -> Branches to Node 2 (10 Ohm), Node 3 (25 Ohm), Node 4 (50 Ohm)
        CircuitNetwork net = new CircuitNetwork(5);
        net.addVoltageSource(0, 50.0, 0.0125);
        net.addResistor(0, 1, CABLE_CONN_R);
        net.addResistor(1, 2, CABLE_CONN_R);
        net.addResistor(1, 3, CABLE_CONN_R);
        net.addResistor(1, 4, CABLE_CONN_R);
        net.addLoadToGround(2, 10.0);
        net.addLoadToGround(3, 25.0);
        net.addLoadToGround(4, 50.0);

        CircuitNetwork.NodeResult[] res = net.solve();
        double iSum = res[2].current() + res[3].current() + res[4].current();
        assertEquals(res[0].current(), iSum, 1e-3);
        assertTrue(res[2].current() > res[3].current());
        assertTrue(res[3].current() > res[4].current());
    }

    @Test
    void scenario4TwoPowerSourceGeneratorsSharingLoad() {
        // Two 50V/1200W FuelGenerator PowerSources connected to a shared 1.5 Ohm load (P ~ 1666W > 1200W)
        CircuitNetwork net = new CircuitNetwork(3);
        net.addPowerSource(0, 1200.0, 62.5, 0.25, 96.0);
        net.addPowerSource(2, 1200.0, 62.5, 0.25, 96.0);
        net.addResistor(0, 1, CABLE_CONN_R);
        net.addResistor(2, 1, CABLE_CONN_R);
        net.addLoadToGround(1, 1.5);

        CircuitNetwork.NodeResult[] res = net.solve();
        // Symmetric generators should share voltage and power equally
        assertEquals(res[0].voltage(), res[2].voltage(), 1e-2);
        assertEquals(res[0].power(), res[2].power(), 1.0);
        assertTrue(res[1].power() > 1200.0, "Combined generators should deliver > 1200W");
        assertTrue(res[1].power() <= 2400.0, "Combined generators should not exceed 2400W");
    }

    @Test
    void scenario5ShortCircuitPeakCurrentAndExactTripTime() {
        FuelGeneratorLogic gen = new FuelGeneratorLogic(FuelGeneratorLogic.Tier.LV_50V);
        gen.setTankLevel(1.0);
        gen.toggle();

        // Near-short-circuit load (0.1 Ohm) -> voltage sags below 0.5 * 62.5 = 31.25V
        CircuitNetwork net = new CircuitNetwork(2);
        net.addPowerSource(0, gen.getTargetPower(), gen.getTier().maxVoltage, gen.getTier().internalResistance, gen.getMaxCurrent());
        net.addResistor(0, 1, CABLE_CONN_R);
        net.addLoadToGround(1, 0.1);
        CircuitNetwork.NodeResult[] res = net.solve();

        assertTrue(res[0].voltage() < 31.25, "Short circuit must sag voltage below bailout threshold");
        assertTrue(res[0].current() > 40.0, "Short circuit must produce high peak current");

        int tripTick = -1;
        for (int tick = 1; tick <= 30; tick++) {
            gen.tick(DT, res[0].power(), res[0].voltage());
            if (!gen.isRunning()) {
                tripTick = tick;
                break;
            }
        }
        // Grace period = 1.0s (20 ticks) -> trips on tick 21
        assertEquals(21, tripTick);
        assertTrue(gen.wasTrippedByOverload());
    }

    @Test
    void scenario6OvervoltageDualSwitchWatchdogs() {
        AtomicReference<Double> vA = new AtomicReference<>(200.0);
        AtomicReference<Double> vB = new AtomicReference<>(0.0);
        AtomicBoolean trippedA = new AtomicBoolean(false);
        AtomicBoolean trippedB = new AtomicBoolean(false);

        VoltageWatchdog wdA = new VoltageWatchdog(vA::get, () -> 1.0).setNominalVoltage(50.0);
        wdA.setDestroys(destructible(() -> trippedA.set(true)));
        VoltageWatchdog wdB = new VoltageWatchdog(vB::get, () -> 1.0).setNominalVoltage(50.0);
        wdB.setDestroys(destructible(() -> trippedB.set(true)));

        // Alternating 1-tick 200V on A and B resets each watchdog's joker every other tick -> neither trips
        for (int tick = 0; tick < 6; tick++) {
            vA.set(tick % 2 == 0 ? 200.0 : 0.0);
            vB.set(tick % 2 == 1 ? 200.0 : 0.0);
            wdA.process(DT);
            wdB.process(DT);
        }
        assertFalse(trippedA.get(), "Independent watchdog A must not trip on alternating 1-tick spikes");
        assertFalse(trippedB.get(), "Independent watchdog B must not trip on alternating 1-tick spikes");

        // Sustained 200V on B only -> B trips independently (joker + 2 ticks), A remains intact
        vA.set(0.0);
        vB.set(200.0);
        for (int tick = 0; tick < 5; tick++) {
            wdA.process(DT);
            wdB.process(DT);
        }
        assertFalse(trippedA.get());
        assertTrue(trippedB.get());
    }

    @Test
    void scenario7ThermalOverloadCurveAndExplosionTick() {
        ThermalLoadInitializer.ThermalParams cableTh = ThermalLoadInitializer.lv50VCableThermal();
        AtomicReference<Double> temp = new AtomicReference<>(ThermalModel.AMBIENT_TEMP_C);
        AtomicBoolean exploded = new AtomicBoolean(false);

        ThermalWatchdog watchdog = new ThermalWatchdog(temp::get, () -> 1.0)
                .setMaximumTemperature(cableTh.maxTemperatureC()); // 150.0 C
        watchdog.setDestroys(destructible(() -> exploded.set(true)));

        // Severe overload: 150W in a single cable
        int explodeTick = -1;
        double prevTemp = temp.get();
        for (int tick = 1; tick <= 400; tick++) {
            double nextTemp = ThermalModel.stepWithConduction(
                    prevTemp, 150.0, cableTh.coolingFactor(), cableTh.thermalMass(),
                    0.0, 0.0, cableTh.maxSelfHeatingRateCPerSec(), DT
            );
            assertTrue(nextTemp >= prevTemp, "Temperature curve must rise monotonically under 150W overload");
            temp.set(nextTemp);
            prevTemp = nextTemp;
            if (watchdog.process(DT)) {
                explodeTick = tick;
                break;
            }
        }
        assertTrue(exploded.get(), "Cable must explode under sustained 150W thermal overload");
        assertTrue(explodeTick > 50 && explodeTick < 300, "Explosion tick should be deterministic: " + explodeTick);
    }

    @Test
    void scenario8CircuitRecalculationOnOpenSwitch() {
        // Closed switch: node 0 (50V) -> node 1 (switch) -> node 2 (25 Ohm lamp)
        CircuitNetwork closed = new CircuitNetwork(3);
        closed.addVoltageSource(0, 50.0, 0.0125);
        closed.addResistor(0, 1, CABLE_CONN_R);
        closed.addResistor(1, 2, CABLE_CONN_R);
        closed.addLoadToGround(2, 25.0);
        CircuitNetwork.NodeResult[] closedRes = closed.solve();
        assertTrue(closedRes[2].voltage() > 49.0);
        assertTrue(closedRes[2].current() > 1.9);

        // Open switch: node 2 is disconnected from node 0
        CircuitNetwork open = new CircuitNetwork(3);
        open.addVoltageSource(0, 50.0, 0.0125);
        open.addLoadToGround(2, 25.0);
        CircuitNetwork.NodeResult[] openRes = open.solve();
        assertEquals(50.0, openRes[0].voltage(), 1e-4);
        assertEquals(0.0, openRes[0].current(), 1e-4);
        assertEquals(0.0, openRes[2].voltage(), 1e-4);
        assertEquals(0.0, openRes[2].current(), 1e-4);
    }

    private static IDestructible destructible(Runnable onDestruct) {
        return new IDestructible() {
            @Override
            public void destruct() {
                onDestruct.run();
            }

            @Override
            public String describe() {
                return "test-node";
            }
        };
    }
}
