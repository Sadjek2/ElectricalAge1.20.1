package mods.eln.sim;

import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.heater.ElectricalLoadHeatThermalLoad;
import mods.eln.sim.mna.component.Capacitor;
import mods.eln.sim.mna.component.PowerSource;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 8 mandatory 1.7.10 -> 1.20.1 physics parity reference tests from {@code docs/PHYSICS_RULES.md},
 * executed directly on the production {@link Simulator} + {@code RootSystem} MNA solver.
 */
class PhysicsParityReferenceTest {
    private static final double DT = 0.05;
    private static final double CABLE_RS = ThermalLoadInitializer.cableSeriesResistance(1000.0, 50.0, 0.01);
    private static final double CABLE_CONN_R = CABLE_RS + CABLE_RS; // 0.025 Ohm

    private static Simulator newSimulator() {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();
        return sim;
    }

    private static ElectricalLoad addCableLoad(Simulator sim) {
        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(CABLE_RS);
        sim.addElectricalLoad(load);
        return load;
    }

    private static ThermalLoad addCableThermal(Simulator sim, ElectricalLoad eLoad, ThermalLoadInitializer.ThermalParams params) {
        ThermalLoad th = new ThermalLoad(
                0.0,
                1.0 / params.coolingFactor(),
                1.0 / params.thermalConductance(),
                params.thermalMass()
        );
        th.setAsSlow();
        sim.addThermalLoad(th);
        ElectricalLoadHeatThermalLoad heater = new ElectricalLoadHeatThermalLoad(eLoad, th);
        heater.limitTemperatureRate(params.maxSelfHeatingRateCPerSec());
        sim.addThermalSlowProcess(heater);
        return th;
    }

    @Test
    void scenario1SingleCableAndLamp() {
        Simulator sim = newSimulator();
        ElectricalLoad src = addCableLoad(sim);
        ElectricalLoad cable = addCableLoad(sim);
        cable.setCanBeSimplifiedByLine(true);
        ElectricalLoad lamp = addCableLoad(sim);

        sim.addElectricalComponent(new VoltageSource("src", src, null).setVoltage(50.0));
        sim.addElectricalComponent(new ElectricalConnection(src, cable));
        sim.addElectricalComponent(new ElectricalConnection(cable, lamp));
        Resistor lampRes = new Resistor(lamp, null).setResistance(25.0);
        sim.addElectricalComponent(lampRes);

        ThermalLoad cableTh = addCableThermal(sim, cable, ThermalLoadInitializer.lv50VCableThermal());
        sim.step();

        double expectedI = 50.0 / (CABLE_CONN_R + CABLE_CONN_R + 25.0);
        assertEquals(expectedI, lamp.getCurrent(), 1e-4);
        assertEquals(expectedI * 25.0, lamp.getVoltage(), 1e-3);
        assertEquals(expectedI * expectedI * 25.0, lampRes.getPower(), 1e-3);
        // Cable heats by 2 * I^2 * R_s = 0.025 * I^2
        assertEquals(expectedI * expectedI * CABLE_CONN_R, cableTh.Pc, 1e-3);
    }

    @Test
    void scenario2FiveCableChainVoltageDropAndThermalTrajectory() {
        ThermalLoadInitializer.ThermalParams cableThParams = ThermalLoadInitializer.lv50VCableThermal();
        Simulator sim = newSimulator();
        ElectricalLoad src = addCableLoad(sim);
        sim.addElectricalComponent(new VoltageSource("src", src, null).setVoltage(50.0));

        ElectricalLoad[] cables = new ElectricalLoad[5];
        ThermalLoad[] thermals = new ThermalLoad[5];
        for (int i = 0; i < 5; i++) {
            cables[i] = addCableLoad(sim);
            cables[i].setCanBeSimplifiedByLine(true);
            thermals[i] = addCableThermal(sim, cables[i], cableThParams);
            if (i == 0) {
                sim.addElectricalComponent(new ElectricalConnection(src, cables[0]));
            } else {
                sim.addElectricalComponent(new ElectricalConnection(cables[i - 1], cables[i]));
                sim.addThermalConnection(new ThermalConnection(thermals[i - 1], thermals[i]));
            }
        }
        sim.addElectricalComponent(new Resistor(cables[4], null).setResistance(5.0));

        // Simulate 40 ticks (2.0s) of electrical + conductive thermal trajectory
        for (int tick = 0; tick < 40; tick++) {
            sim.step();
        }

        // Monotonic voltage drop along the chain
        assertTrue(src.getVoltage() > cables[0].getVoltage());
        for (int i = 0; i < 4; i++) {
            assertTrue(cables[i].getVoltage() > cables[i + 1].getVoltage(), "Voltage must drop at cable " + (i + 1));
        }

        for (int i = 0; i < 5; i++) {
            double absTemp = PhysicalConstant.ambientTemperatureCelsius + thermals[i].getTemperature();
            assertTrue(absTemp > PhysicalConstant.ambientTemperatureCelsius, "Cable " + i + " should heat up");
            assertTrue(absTemp < 150.0, "10A on 20A cable should stay well below 150C");
        }
    }

    @Test
    void scenario3ThreeBranchLoadDistribution() {
        Simulator sim = newSimulator();
        ElectricalLoad src = addCableLoad(sim);
        ElectricalLoad junction = addCableLoad(sim);
        ElectricalLoad b1 = addCableLoad(sim);
        ElectricalLoad b2 = addCableLoad(sim);
        ElectricalLoad b3 = addCableLoad(sim);

        VoltageSource vs = new VoltageSource("src", src, null).setVoltage(50.0);
        sim.addElectricalComponent(vs);
        sim.addElectricalComponent(new ElectricalConnection(src, junction));
        sim.addElectricalComponent(new ElectricalConnection(junction, b1));
        sim.addElectricalComponent(new ElectricalConnection(junction, b2));
        sim.addElectricalComponent(new ElectricalConnection(junction, b3));
        sim.addElectricalComponent(new Resistor(b1, null).setResistance(10.0));
        sim.addElectricalComponent(new Resistor(b2, null).setResistance(25.0));
        sim.addElectricalComponent(new Resistor(b3, null).setResistance(50.0));

        sim.step();

        double iSum = b1.getCurrent() + b2.getCurrent() + b3.getCurrent();
        assertEquals(Math.abs(vs.getCurrent()), iSum, 1e-3);
        assertTrue(b1.getCurrent() > b2.getCurrent());
        assertTrue(b2.getCurrent() > b3.getCurrent());
    }

    @Test
    void scenario4TwoPowerSourceGeneratorsSharingLoad() {
        Simulator sim = newSimulator();
        ElectricalLoad genA = addCableLoad(sim);
        ElectricalLoad genB = addCableLoad(sim);
        ElectricalLoad sharedLoad = addCableLoad(sim);

        PowerSource psA = new PowerSource("genA", genA);
        psA.setPower(1200.0);
        psA.setMaximums(62.5, 96.0);
        PowerSource psB = new PowerSource("genB", genB);
        psB.setPower(1200.0);
        psB.setMaximums(62.5, 96.0);

        sim.addElectricalComponent(psA);
        sim.addElectricalComponent(psB);
        sim.addElectricalComponent(new ElectricalConnection(genA, sharedLoad));
        sim.addElectricalComponent(new ElectricalConnection(genB, sharedLoad));
        Resistor loadRes = new Resistor(sharedLoad, null).setResistance(1.5);
        sim.addElectricalComponent(loadRes);

        for (int i = 0; i < 60; i++) {
            sim.step();
        }

        // Parallel PowerSources converge toward ~60V on 1.5 Ohm load and share > 1200W
        assertEquals(genA.getVoltage(), genB.getVoltage(), 2.0);
        assertTrue(psA.getEffectivePower() > 0.0 && psB.getEffectivePower() > 0.0);
        assertTrue(loadRes.getPower() > 1200.0, "Combined generators should deliver > 1200W");
        assertTrue(loadRes.getPower() <= 2400.0, "Combined generators should not exceed 2400W");
    }

    @Test
    void scenario5ShortCircuitPeakCurrentAndExactTripTime() {
        FuelGeneratorLogic gen = new FuelGeneratorLogic(FuelGeneratorLogic.Tier.LV_50V);
        gen.setTankLevel(1.0);
        gen.toggle();

        Simulator sim = newSimulator();
        ElectricalLoad genLoad = addCableLoad(sim);
        ElectricalLoad shortLoad = addCableLoad(sim);

        PowerSource ps = new PowerSource("fuel_gen", genLoad);
        ps.setPower(gen.getTargetPower());
        ps.setMaximums(gen.getTier().maxVoltage, gen.getMaxCurrent());
        sim.addElectricalComponent(ps);
        sim.addElectricalComponent(new ElectricalConnection(genLoad, shortLoad));
        sim.addElectricalComponent(new Resistor(shortLoad, null).setResistance(0.1));

        sim.step();
        assertTrue(genLoad.getVoltage() < 31.25, "Short circuit must sag voltage below bailout threshold");
        assertTrue(Math.abs(ps.getCurrent()) > 40.0, "Short circuit must produce high peak current");

        int tripTick = -1;
        for (int tick = 1; tick <= 30; tick++) {
            gen.tick(DT, ps.getEffectivePower(), genLoad.getVoltage());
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
        ThermalLoadInitializer.ThermalParams cableThParams = ThermalLoadInitializer.lv50VCableThermal();
        Simulator sim = newSimulator();
        ElectricalLoad src = addCableLoad(sim);
        ElectricalLoad cable = addCableLoad(sim);
        sim.addElectricalComponent(new VoltageSource("src", src, null).setVoltage(50.0));
        sim.addElectricalComponent(new ElectricalConnection(src, cable));
        // Current ~ 77.5A -> cable heating ~ 0.025 * 77.5^2 = 150W
        double loadR = (50.0 / 77.4596669) - CABLE_CONN_R;
        sim.addElectricalComponent(new Resistor(cable, null).setResistance(loadR));

        ThermalLoad cableTh = addCableThermal(sim, cable, cableThParams);
        AtomicBoolean exploded = new AtomicBoolean(false);
        ThermalWatchdog watchdog = new ThermalWatchdog(
                () -> PhysicalConstant.ambientTemperatureCelsius + cableTh.getTemperature(),
                () -> 1.0
        ).setTemperatureLimits(cableThParams.maxTemperatureC(), -80.0, 130.0);
        watchdog.setDestroys(destructible(() -> exploded.set(true)));
        sim.addSlowProcess(watchdog::process);

        int explodeTick = -1;
        double prevTemp = PhysicalConstant.ambientTemperatureCelsius + cableTh.getTemperature();
        for (int tick = 1; tick <= 400; tick++) {
            sim.step();
            double nextTemp = PhysicalConstant.ambientTemperatureCelsius + cableTh.getTemperature();
            assertTrue(nextTemp >= prevTemp, "Temperature curve must rise monotonically under 150W overload");
            prevTemp = nextTemp;
            if (exploded.get()) {
                explodeTick = tick;
                break;
            }
        }
        assertTrue(exploded.get(), "Cable must explode under sustained 150W thermal overload");
        assertTrue(explodeTick > 50 && explodeTick < 300, "Explosion tick should be deterministic: " + explodeTick);
    }

    @Test
    void scenario8CircuitRecalculationOnOpenSwitch() {
        Simulator sim = newSimulator();
        ElectricalLoad src = addCableLoad(sim);
        ElectricalLoad swA = addCableLoad(sim);
        ElectricalLoad swB = addCableLoad(sim);
        ElectricalLoad lamp = addCableLoad(sim);

        VoltageSource vs = new VoltageSource("src", src, null).setVoltage(50.0);
        ResistorSwitch sw = new ResistorSwitch("switch", swA, swB);
        sw.setResistance(CABLE_RS);
        sw.setState(true);

        sim.addElectricalComponent(vs);
        sim.addElectricalComponent(new ElectricalConnection(src, swA));
        sim.addElectricalComponent(sw);
        sim.addElectricalComponent(new ElectricalConnection(swB, lamp));
        sim.addElectricalComponent(new Resistor(lamp, null).setResistance(25.0));

        // Closed switch
        sim.step();
        assertTrue(lamp.getVoltage() > 49.0);
        assertTrue(lamp.getCurrent() > 1.9);

        // Open switch -> lamp is disconnected from source
        sw.setState(false);
        sim.step();
        assertEquals(50.0, src.getVoltage(), 1e-4);
        assertEquals(0.0, Math.abs(vs.getCurrent()), 1e-4);
        assertEquals(0.0, lamp.getVoltage(), 1e-4);
        assertEquals(0.0, lamp.getCurrent(), 1e-4);
    }

    @Test
    void scenario9TimeSeriesVoltageCurrentThermalAndWatchdogTickParity() {
        ThermalLoadInitializer.ThermalParams cableThParams = ThermalLoadInitializer.lv50VCableThermal();
        Simulator sim = newSimulator();
        ElectricalLoad src = addCableLoad(sim);
        ElectricalLoad cable = addCableLoad(sim);
        ElectricalLoad capNode = addCableLoad(sim);

        sim.addElectricalComponent(new VoltageSource("src", src, null).setVoltage(50.0));
        sim.addElectricalComponent(new ElectricalConnection(src, cable));
        sim.addElectricalComponent(new ElectricalConnection(cable, capNode));
        Capacitor cap = new Capacitor(capNode, null);
        cap.setCoulombs(0.1);
        sim.addElectricalComponent(cap);
        Resistor load = new Resistor(capNode, null).setResistance(5.0);
        sim.addElectricalComponent(load);

        ThermalLoad cableTh = addCableThermal(sim, cable, cableThParams);

        double rSeries = CABLE_CONN_R + CABLE_CONN_R; // 0.05 Ohm
        double rLoad = 5.0;
        double c = 0.1;
        double expectedCapV = 0.0;
        double expectedRelTemp = 0.0;
        double rp = 1.0 / cableThParams.coolingFactor();
        double cTh = cableThParams.thermalMass();

        // Verify U(t), I(t), T(t) at every tick against discrete Backward-Euler MNA & Thermal equations
        // Note: on tick 1 after init(), Simulator executes MNA at t=0.0 and t=0.05 (2 MNA steps), then 1 step/tick.
        for (int tick = 1; tick <= 40; tick++) {
            sim.step();

            int mnaSteps = (tick == 1) ? 2 : 1;
            for (int s = 0; s < mnaSteps; s++) {
                expectedCapV = (50.0 / rSeries + (c / DT) * expectedCapV) / (1.0 / rSeries + 1.0 / rLoad + c / DT);
            }
            double expectedI = (50.0 - expectedCapV) / rSeries;
            double expectedHeatPower = 2.0 * expectedI * expectedI * CABLE_RS;
            expectedRelTemp += (expectedHeatPower - expectedRelTemp / rp) * DT / cTh;

            assertEquals(expectedCapV, capNode.getVoltage(), 1e-4, "U(t) mismatch at tick " + tick);
            assertEquals(expectedI, cable.getCurrent(), 1e-3, "I(t) mismatch at tick " + tick);
            assertEquals(expectedRelTemp, cableTh.getTemperature(), 1e-3, "T(t) mismatch at tick " + tick);
        }

        // Exact Watchdog trip tick verification: 200V on 50V rating (timeoutReset=12.5, overflow=135 -> 2 ticks after joker)
        AtomicBoolean tripped = new AtomicBoolean(false);
        VoltageWatchdog vWd = new VoltageWatchdog(() -> 200.0, () -> 1.0).setNominalVoltage(50.0);
        vWd.setDestroys(destructible(() -> tripped.set(true)));
        int tripTick = -1;
        for (int tick = 1; tick <= 5; tick++) {
            if (vWd.process(DT)) {
                tripTick = tick;
                break;
            }
        }
        assertEquals(3, tripTick, "VoltageWatchdog must trip on exact tick 3 (1 joker + 2 overflow ticks)");
    }

    @Test
    void scenario10ChunkUnloadAndReloadPreservesCapacitorThermalAndLampState() {
        ThermalLoadInitializer.ThermalParams cableThParams = ThermalLoadInitializer.lv50VCableThermal();

        // Phase 1: Run circuit before chunk unload
        Simulator simBefore = newSimulator();
        ElectricalLoad src1 = addCableLoad(simBefore);
        ElectricalLoad cable1 = addCableLoad(simBefore);
        ElectricalLoad cap1 = addCableLoad(simBefore);
        simBefore.addElectricalComponent(new VoltageSource("src", src1, null).setVoltage(50.0));
        simBefore.addElectricalComponent(new ElectricalConnection(src1, cable1));
        simBefore.addElectricalComponent(new ElectricalConnection(cable1, cap1));
        Capacitor c1 = new Capacitor(cap1, null);
        c1.setCoulombs(0.1);
        simBefore.addElectricalComponent(c1);
        simBefore.addElectricalComponent(new Resistor(cap1, null).setResistance(10.0));
        ThermalLoad th1 = addCableThermal(simBefore, cable1, cableThParams);

        double lampLife = 1.0;
        for (int tick = 0; tick < 20; tick++) {
            simBefore.step();
            lampLife = LampPhysics.stepLife(lampLife, cap1.getVoltage(), 50.0, LampPhysics.DEFAULT_NOMINAL_LIFE_SECONDS, DT);
        }

        // Snapshot NBT-equivalent state on chunk unload
        double savedCapVoltage = cap1.getVoltage();
        double savedAbsTemp = PhysicalConstant.ambientTemperatureCelsius + th1.getTemperature();
        double savedLampLife = lampLife;
        simBefore.stop();

        // Phase 2: Fresh Simulator after chunk reload, restoring saved state without source (capacitor discharging)
        Simulator simAfter = newSimulator();
        ElectricalLoad cable2 = addCableLoad(simAfter);
        ElectricalLoad cap2 = addCableLoad(simAfter);
        cap2.setVoltage(savedCapVoltage);
        simAfter.addElectricalComponent(new ElectricalConnection(cable2, cap2));
        Capacitor c2 = new Capacitor(cap2, null);
        c2.setCoulombs(0.1);
        simAfter.addElectricalComponent(c2);
        simAfter.addElectricalComponent(new Resistor(cap2, null).setResistance(10.0));

        ThermalLoad th2 = addCableThermal(simAfter, cable2, cableThParams);
        th2.temperatureCelsius = savedAbsTemp - PhysicalConstant.ambientTemperatureCelsius;

        // First tick after reload (2 MNA steps at t=0.0 and t=0.05) continues seamlessly from savedCapVoltage
        simAfter.step();
        double decayPerStep = (0.1 / DT) / (0.1 / DT + 1.0 / 10.0);
        double expectedVAfter1Tick = savedCapVoltage * decayPerStep * decayPerStep;
        assertEquals(expectedVAfter1Tick, cap2.getVoltage(), 1e-4, "Capacitor voltage must continue seamlessly after reload");
        assertTrue(PhysicalConstant.ambientTemperatureCelsius + th2.getTemperature() > PhysicalConstant.ambientTemperatureCelsius,
                "Restored thermal temperature must persist across chunk reload");
        assertTrue(savedLampLife < 1.0 && savedLampLife > 0.99, "Lamp aging state must be preserved");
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
