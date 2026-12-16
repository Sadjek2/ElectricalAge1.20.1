package mods.eln.battery;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.MnaConst;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent JUnit 5 parity and edge-case tests for {@link BatteryChargerCore}
 * and {@link PortableBatteryItem} constants without Minecraft client bootstrap.
 */
class BatteryChargerParityTest {

    private static final double SLOW_DT = 0.05;

    private static Simulator createSimulator() {
        return new Simulator(SLOW_DT, 0.01, 5, 0.05);
    }

    private static IDestructible countingDestructible(AtomicInteger destroyCount) {
        return new IDestructible() {
            @Override
            public void destruct() {
                destroyCount.incrementAndGet();
            }

            @Override
            public String describe() {
                return "parity-test-charger";
            }
        };
    }

    private static VoltageSource attachVoltageSource(Simulator sim, BatteryChargerCore core, double voltage) {
        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.01);
        VoltageSource vs = new VoltageSource("src", sourceLoad, null).setVoltage(voltage);
        Resistor line = new Resistor(sourceLoad, core.getElectricalLoad());
        line.setResistance(0.01);
        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(vs);
        sim.addElectricalComponent(line);
        return vs;
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void energyConservationForOneToFourBatteries(int batteryCount) {
        Simulator sim = createSimulator();
        BatteryChargerCore core = new BatteryChargerCore(50.0, 800.0);
        AtomicInteger destroyCount = new AtomicInteger(0);

        // Register observer before core.attachToSimulator so it captures MNA U and I
        // right before BatteryChargerCore.slowStep() updates the resistor for the next tick.
        final double[] stepVoltage = new double[1];
        final double[] stepCurrent = new double[1];
        sim.addSlowProcess(dt -> {
            stepVoltage[0] = core.getVoltage();
            stepCurrent[0] = core.getCurrent();
        });

        core.attachToSimulator(sim, countingDestructible(destroyCount));
        attachVoltageSource(sim, core, 50.0);

        double maxEnergy = 100.0;
        double chargePower = 200.0;
        for (int i = 0; i < batteryCount; i++) {
            core.setSlot(i, true, 0.0, maxEnergy, chargePower);
        }

        // Run enough ticks to charge all batteries to full
        for (int step = 0; step < 30; step++) {
            double[] before = new double[BatteryChargerCore.SLOT_COUNT];
            for (int i = 0; i < BatteryChargerCore.SLOT_COUNT; i++) {
                before[i] = core.getSlotEnergy(i);
            }

            sim.step();

            double u = stepVoltage[0];
            double iCurrent = stepCurrent[0];
            double electricalEnergyBudget = Math.max(0.0, u * iCurrent * SLOW_DT);

            double totalDelivered = 0.0;
            for (int i = 0; i < BatteryChargerCore.SLOT_COUNT; i++) {
                double after = core.getSlotEnergy(i);
                double delta = after - before[i];
                assertTrue(delta >= -1e-12, "Battery energy must not decrease during charging");
                assertTrue(after <= maxEnergy + 1e-12, "Battery energy must not exceed maxEnergy");
                if (i < batteryCount) {
                    assertTrue(delta <= chargePower * SLOW_DT + 1e-9,
                            "Per-slot energy delivered must not exceed maxChargePower * dt");
                } else {
                    assertEquals(0.0, after, 1e-12, "Empty slot must remain at 0 energy");
                }
                totalDelivered += delta;
            }

            assertTrue(totalDelivered <= electricalEnergyBudget + 1e-6,
                    "Total delivered energy (" + totalDelivered + ") must not exceed U*I*dt (" + electricalEnergyBudget + ")");
        }

        for (int i = 0; i < batteryCount; i++) {
            assertEquals(maxEnergy, core.getSlotEnergy(i), 1e-9, "Battery " + i + " should stop at maxEnergy");
            assertTrue(core.isSlotFull(i));
        }
        assertFalse(core.hasNonFullBattery());
        assertEquals(0, destroyCount.get());
    }

    @Test
    void energyConservationUnderPowerLimitedAndOverSubscribedRegimes() {
        Simulator sim = createSimulator();
        BatteryChargerCore core = new BatteryChargerCore(50.0, 800.0);
        core.attachToSimulator(sim, countingDestructible(new AtomicInteger(0)));
        // Under-voltage (25V): P_avail = 25^2 / 3.125 = 200 W < 4 * 200 W = 800 W
        VoltageSource vs = attachVoltageSource(sim, core, 25.0);

        for (int i = 0; i < BatteryChargerCore.SLOT_COUNT; i++) {
            core.setSlot(i, true, 0.0, 10_000.0, 200.0);
        }

        sim.step();
        double u = core.getVoltage();
        double iCurrent = core.getCurrent();
        double maxBudget = u * iCurrent * SLOW_DT;
        double sum = 0.0;
        for (int i = 0; i < BatteryChargerCore.SLOT_COUNT; i++) {
            double e = core.getSlotEnergy(i);
            assertTrue(e > 0.0 && e <= 200.0 * SLOW_DT + 1e-9);
            sum += e;
        }
        assertEquals(maxBudget, sum, 1e-3, "Under-powered 4-slot charging should match U*I*dt");

        // Over-subscribed at nominal 50V: 2 slots requesting 600 W each = 1200 W > 800 W
        vs.setVoltage(50.0);
        core.setSlot(0, true, 0.0, 10_000.0, 600.0);
        core.setSlot(1, true, 0.0, 10_000.0, 600.0);
        core.setSlot(2, false, 0.0, 0.0, 0.0);
        core.setSlot(3, false, 0.0, 0.0, 0.0);

        sim.step();
        double budget50 = core.getVoltage() * core.getCurrent() * SLOW_DT;
        double delivered50 = core.getSlotEnergy(0) + core.getSlotEnergy(1);
        assertTrue(delivered50 <= budget50 + 1e-5,
                "Over-subscribed charging must be capped by U*I*dt");
        assertEquals(core.getSlotEnergy(0), core.getSlotEnergy(1), 1e-6,
                "Equal chargePower slots should receive equal shares");
    }

    @Test
    void loadResistorSwitchesBetweenNominalAndHighImpedanceAndDrawsU2OverRp() {
        Simulator sim = createSimulator();
        BatteryChargerCore core = new BatteryChargerCore(50.0, 800.0);
        core.attachToSimulator(sim, countingDestructible(new AtomicInteger(0)));
        attachVoltageSource(sim, core, 50.0);

        double expectedRp = (50.0 * 50.0) / 800.0; // 3.125 Ohm
        assertEquals(expectedRp, core.getNominalResistance(), 1e-9);

        // No batteries present -> high impedance, 0 power
        assertEquals(MnaConst.highImpedance, core.getPowerResistor().getResistance(), 1e-3);
        sim.step();
        assertEquals(0.0, core.getPower(), 1e-9);
        assertTrue(core.getCurrent() < 1e-6, "High impedance should draw negligible current");

        // Insert non-full battery with powerOn=true -> R_p and P ~ U^2 / R_p
        core.setSlot(0, true, 0.0, 10_000.0, 200.0);
        assertEquals(expectedRp, core.getPowerResistor().getResistance(), 1e-9);
        sim.step();
        double u = core.getVoltage();
        double expectedPower = (u * u) / expectedRp;
        assertEquals(expectedPower, core.getPower(), 1e-3);
        assertEquals(expectedPower, u * core.getCurrent(), 1.0);

        // Toggle power off -> high impedance, 0 power, no charging
        core.togglePowerOn();
        assertFalse(core.isPowerOn());
        assertEquals(MnaConst.highImpedance, core.getPowerResistor().getResistance(), 1e-3);
        double energyBeforeOff = core.getSlotEnergy(0);
        sim.step();
        assertEquals(0.0, core.getPower(), 1e-9);
        assertEquals(energyBeforeOff, core.getSlotEnergy(0), 1e-12);

        // Toggle power back on -> resumes R_p
        core.togglePowerOn();
        assertTrue(core.isPowerOn());
        assertEquals(expectedRp, core.getPowerResistor().getResistance(), 1e-9);

        // Fill battery -> switches back to high impedance
        core.setSlot(0, true, 10_000.0, 10_000.0, 200.0);
        assertEquals(MnaConst.highImpedance, core.getPowerResistor().getResistance(), 1e-3);
        sim.step();
        assertEquals(0.0, core.getPower(), 1e-9);
    }

    @Test
    void voltageWatchdogAllowsBelowThresholdAndTripsOnSustainedOvervoltage() {
        // Below 1.3 * 50V = 65V (e.g. 64V): must NOT trip
        Simulator safeSim = createSimulator();
        BatteryChargerCore safeCore = new BatteryChargerCore(50.0, 800.0);
        AtomicInteger safeDestroy = new AtomicInteger(0);
        safeCore.attachToSimulator(safeSim, countingDestructible(safeDestroy));
        attachVoltageSource(safeSim, safeCore, 64.0);

        for (int i = 0; i < 500; i++) {
            safeSim.step();
        }
        assertEquals(0, safeDestroy.get(), "64V (< 65V threshold) must not trip VoltageWatchdog");

        // Sustained positive overvoltage (> 65V): must trip
        Simulator overSim = createSimulator();
        BatteryChargerCore overCore = new BatteryChargerCore(50.0, 800.0);
        AtomicInteger overDestroy = new AtomicInteger(0);
        overCore.attachToSimulator(overSim, countingDestructible(overDestroy));
        attachVoltageSource(overSim, overCore, 80.0);

        for (int i = 0; i < 400 && overDestroy.get() == 0; i++) {
            overSim.step();
        }
        assertTrue(overDestroy.get() >= 1, "Sustained 80V (> 65V) must trigger IDestructible");

        // Sustained negative overvoltage (< -65V): must also trip
        Simulator negSim = createSimulator();
        BatteryChargerCore negCore = new BatteryChargerCore(50.0, 800.0);
        AtomicInteger negDestroy = new AtomicInteger(0);
        negCore.attachToSimulator(negSim, countingDestructible(negDestroy));
        attachVoltageSource(negSim, negCore, -80.0);

        for (int i = 0; i < 400 && negDestroy.get() == 0; i++) {
            negSim.step();
        }
        assertTrue(negDestroy.get() >= 1, "Sustained -80V (< -65V) must trigger IDestructible");
    }

    @Test
    void portableBatteryConstantsAndCoreSlotClamping() {
        // PortableBatteryItem constants accessible without Minecraft Item bootstrap
        assertEquals(50_000.0, PortableBatteryItem.DEFAULT_MAX_ENERGY, 1e-9);
        assertEquals(200.0, PortableBatteryItem.DEFAULT_MAX_CHARGE_POWER, 1e-9);
        assertEquals(200.0, PortableBatteryItem.DEFAULT_MAX_DISCHARGE_POWER, 1e-9);
        assertEquals("energy", PortableBatteryItem.TAG_ENERGY);
        assertEquals("maxEnergy", PortableBatteryItem.TAG_MAX_ENERGY);
        assertEquals("maxChargePower", PortableBatteryItem.TAG_MAX_CHARGE_POWER);

        BatteryChargerCore core = new BatteryChargerCore();
        assertEquals(4, BatteryChargerCore.SLOT_COUNT);
        assertEquals(50.0, core.getNominalVoltage(), 1e-9);
        assertEquals(800.0, core.getNominalPower(), 1e-9);

        // Clamp negative energy to 0 and over-max energy to maxEnergy
        core.setSlot(0, true, -250.0, 1000.0, 200.0);
        assertEquals(0.0, core.getSlotEnergy(0), 1e-12);
        assertEquals(1000.0, core.getSlotMaxEnergy(0), 1e-12);

        core.setSlot(1, true, 2500.0, 1000.0, 200.0);
        assertEquals(1000.0, core.getSlotEnergy(1), 1e-12);
        assertTrue(core.isSlotFull(1));

        // Negative maxEnergy and negative chargePower clamp to 0
        core.setSlot(2, true, 100.0, -50.0, -100.0);
        assertEquals(0.0, core.getSlotMaxEnergy(2), 1e-12);
        assertEquals(0.0, core.getSlotEnergy(2), 1e-12);

        // Absent slot resets values to 0
        core.setSlot(0, false, 500.0, 1000.0, 200.0);
        assertFalse(core.isSlotPresent(0));
        assertEquals(0.0, core.getSlotEnergy(0), 1e-12);
        assertEquals(0.0, core.getSlotMaxEnergy(0), 1e-12);

        // Out-of-bounds slot indices are safely ignored
        core.setSlot(-1, true, 100.0, 1000.0, 200.0);
        core.setSlot(4, true, 100.0, 1000.0, 200.0);
        assertFalse(core.isSlotPresent(-1));
        assertFalse(core.isSlotPresent(4));
        assertEquals(0.0, core.getSlotEnergy(-1), 1e-12);
        assertEquals(0.0, core.getSlotMaxEnergy(4), 1e-12);

        // Non-finite storedVoltage sanitizes to 0.0
        core.setStoredVoltage(Double.NaN);
        assertEquals(0.0, core.getStoredVoltage(), 1e-12);
        core.setStoredVoltage(Double.POSITIVE_INFINITY);
        assertEquals(0.0, core.getStoredVoltage(), 1e-12);
    }
}
