package mods.eln.sim;

import mods.eln.sim.destruct.DestructionQueue;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WatchdogAndPhysicsTest {

    @Test
    void thermalWatchdogAbsorbsSingleSpikeAndTripsOnSustainedOverheat() {
        AtomicReference<Double> temp = new AtomicReference<>(150.0);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        ThermalWatchdog watchdog = new ThermalWatchdog(temp::get, () -> 1.0)
                .setMaximumTemperature(100.0);
        watchdog.setDestroys(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "test-cable";
            }
        });

        // First tick overflow is absorbed by joker hysteresis
        assertFalse(watchdog.process(0.05));
        assertFalse(destroyed.get());
        assertEquals(100.0, watchdog.getTimeout(), 1e-6);

        // Sustained 150°C (overflow = 50°C) drains timeoutReset=100 in 2.0s (40 ticks)
        boolean tripped = false;
        for (int tick = 0; tick < 45; tick++) {
            if (watchdog.process(0.05)) {
                tripped = true;
                break;
            }
        }
        assertTrue(tripped, "Thermal watchdog should trip under sustained 150°C");
        assertTrue(destroyed.get(), "Destructible callback must be invoked");
        assertTrue(watchdog.isTripped());
    }

    @Test
    void voltageWatchdogAllowsNominalAndTripsOn200VOvervoltage() {
        AtomicReference<Double> voltage = new AtomicReference<>(60.0);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        VoltageWatchdog watchdog = new VoltageWatchdog(voltage::get, () -> 1.0)
                .setNominalVoltage(50.0);
        watchdog.setDestroys(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "50v-switch";
            }
        });

        assertEquals(65.0, watchdog.getMax(), 1e-6);
        assertEquals(-65.0, watchdog.getMin(), 1e-6);
        assertEquals(12.5, watchdog.getTimeoutReset(), 1e-6);

        // 60V is below 1.3 * 50V = 65V -> never trips
        for (int i = 0; i < 40; i++) {
            assertFalse(watchdog.process(0.05));
        }
        assertFalse(destroyed.get());

        // Apply 200V -> overflow = 135V -> trips quickly after joker tick
        voltage.set(200.0);
        boolean tripped = false;
        for (int i = 0; i < 10; i++) {
            if (watchdog.process(0.05)) {
                tripped = true;
                break;
            }
        }
        assertTrue(tripped, "50V component must trip when exposed to 200V");
        assertTrue(destroyed.get());
    }

    @Test
    void thermalModelConductsHeatFromHotNeighborAndCapsSelfHeatingSpike() {
        double coolerNext = ThermalModel.stepWithConduction(
                20.0,
                0.0,
                1.5,
                10.0,
                0.75,
                0.75 * 90.0,
                Double.POSITIVE_INFINITY,
                0.05
        );
        assertTrue(coolerNext > 20.0, "Heat must conduct from 90°C neighbor to 20°C node");

        double cappedNext = ThermalModel.stepWithConduction(
                20.0,
                50000.0,
                0.0,
                10.0,
                0.0,
                0.0,
                40.0,
                0.05
        );
        // Max dT = 40°C/s * 0.05s = 2.0°C
        assertEquals(22.0, cappedNext, 1e-6);
    }

    @Test
    void lampPhysicsProportionalLightAndOvervoltageBurnout() {
        assertEquals(0, LampPhysics.computeLightLevel(24.9, 50.0));
        assertEquals(7, LampPhysics.computeLightLevel(37.5, 50.0));
        assertEquals(15, LampPhysics.computeLightLevel(50.0, 50.0));
        assertEquals(15, LampPhysics.computeLightLevel(120.0, 50.0));

        // At 50V nominal, ageFactor(50)=9.4375 -> 16h nominal bulb burns out in ~1.70 real hours (6103s)
        double lifeAfterNominal = LampPhysics.stepLife(
                1.0, 50.0, 50.0, LampPhysics.DEFAULT_NOMINAL_LIFE_SECONDS, 1.0
        );
        assertEquals(1.0 - (9.4375 / 3600.0) / 16.0, lifeAfterNominal, 1e-9);

        // At 1000V severe overvoltage, ageFactor(1000)=5105 -> lamp burns out rapidly
        double life = 1.0;
        for (int i = 0; i < 250; i++) {
            life = LampPhysics.stepLife(life, 1000.0, 50.0, LampPhysics.DEFAULT_NOMINAL_LIFE_SECONDS, 0.05);
        }
        assertEquals(0.0, life, 1e-9, "50V lamp must burn out quickly under severe overvoltage");
    }

    @Test
    void fuelGeneratorMaxCurrentClampsShortCircuitInCircuitNetwork() {
        FuelGeneratorLogic gen = new FuelGeneratorLogic(FuelGeneratorLogic.Tier.LV_50V);
        double maxI = gen.getMaxCurrent();
        assertEquals(1200.0 * 5.0 / 62.5, maxI, 1e-6);

        CircuitNetwork net = new CircuitNetwork(1);
        net.addVoltageSource(0, 62.5, 0.25, maxI);
        net.addLoadToGround(0, 0.1); // Heavy near-short-circuit load

        CircuitNetwork.NodeResult[] results = net.solve();
        assertEquals(maxI, results[0].current(), 1e-3, "Source current must be clamped to maxCurrent");
        assertEquals(maxI * 0.1, results[0].voltage(), 1e-3, "Node voltage should sag to I_max * R_load");
    }

    @Test
    void destructionQueueBatchesAllTrippedCablesUntilEndOfTick() {
        DestructionQueue queue = new DestructionQueue();
        List<String> destroyedOrder = new ArrayList<>();
        List<VoltageWatchdog> watchdogs = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            IDestructible target = new IDestructible() {
                @Override
                public void destruct() {
                    destroyedOrder.add("cable-" + idx);
                }

                @Override
                public String describe() {
                    return "cable-" + idx;
                }
            };
            VoltageWatchdog wd = new VoltageWatchdog(() -> 200.0, () -> 1.0)
                    .setNominalVoltage(50.0);
            wd.setDestroys(new IDestructible() {
                @Override
                public void destruct() {
                    queue.enqueue(target);
                }

                @Override
                public String describe() {
                    return target.describe();
                }
            });
            watchdogs.add(wd);
        }

        // Tick 1: joker absorbs spike; Tick 2: timeout drops; Tick 3: all 4 trip simultaneously
        for (int tick = 0; tick < 3; tick++) {
            for (VoltageWatchdog wd : watchdogs) {
                wd.process(0.05);
            }
        }

        // Before flush, none of the cables have been destroyed yet
        assertTrue(destroyedOrder.isEmpty(), "Destruction must be deferred until tick end");
        assertEquals(4, queue.size(), "All 4 tripped cables must be queued in the same tick");

        queue.flush();
        assertEquals(List.of("cable-0", "cable-1", "cable-2", "cable-3"), destroyedOrder);
        assertTrue(queue.isEmpty());
    }
}
