package mods.eln.storagebattery;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA unit tests for {@link StorageBatteryCore} and {@link StorageBatteryTier},
 * covering edge cases, non-finite inputs, energy conservation, oversampling thermal invariance,
 * aging, watchdogs, simulator lifecycle, and server/client bytecode isolation.
 */
class StorageBatteryIndependentTest {

    @Test
    void constructorRejectsNullTier() {
        assertThrows(IllegalArgumentException.class, () -> new StorageBatteryCore(null));
        assertThrows(IllegalArgumentException.class, () -> new StorageBatteryCore(null, () -> 1.0));
    }

    @Test
    void boundaryAndNonFiniteInputsAreClampedSafely() {
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);

        battery.setCharge(Double.NaN);
        assertEquals(0.0, battery.getCharge(), 1e-12);

        battery.setCharge(Double.POSITIVE_INFINITY);
        assertEquals(0.0, battery.getCharge(), 1e-12);

        battery.setCharge(Double.NEGATIVE_INFINITY);
        assertEquals(0.0, battery.getCharge(), 1e-12);

        battery.setCharge(-0.5);
        assertEquals(0.0, battery.getCharge(), 1e-12);

        battery.setCharge(1.5);
        assertEquals(1.0, battery.getCharge(), 1e-12);

        battery.setLife(Double.NaN);
        assertEquals(StorageBatteryCore.MIN_LIFE, battery.getLife(), 1e-12);

        battery.setLife(0.0);
        assertEquals(StorageBatteryCore.MIN_LIFE, battery.getLife(), 1e-12);

        battery.setLife(2.5);
        assertEquals(1.0, battery.getLife(), 1e-12);

        battery.restoreState(0.5, 0.8, 12.5);
        battery.restoreState(Double.NaN, Double.POSITIVE_INFINITY, Double.NaN);
        assertEquals(0.0, battery.getCharge(), 1e-12);
        assertEquals(StorageBatteryCore.MIN_LIFE, battery.getLife(), 1e-12);
        assertEquals(12.5, battery.getRelativeTemperatureCelsius(), 1e-12);

        assertEquals(0.0, StorageBatteryTier.evaluateNormalizedVoltage(-1.0), 1e-12);
        assertEquals(1.05, StorageBatteryTier.evaluateNormalizedVoltage(2.0), 1e-12);
        assertEquals(0.0, StorageBatteryTier.evaluateNormalizedEnergy(-1.0), 1e-12);
        assertEquals(0.898, StorageBatteryTier.evaluateNormalizedEnergy(2.0), 1e-9);
    }

    @Test
    void chargeClampsAtZeroAndOneDuringSimulation() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();

        StorageBatteryCore fullBat = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        fullBat.setCharge(0.9999);
        fullBat.setAgingEnabled(false);
        fullBat.attachToSimulator(sim);

        ElectricalLoad chargerLoad = new ElectricalLoad();
        chargerLoad.setSerialResistance(0.0125);
        VoltageSource charger = new VoltageSource("chg", chargerLoad, null).setVoltage(55.0);
        ElectricalConnection chgConn = new ElectricalConnection(chargerLoad, fullBat.getPortLoad());
        sim.addElectricalLoad(chargerLoad);
        sim.addElectricalComponent(charger);
        sim.addElectricalComponent(chgConn);

        for (int i = 0; i < 40; i++) {
            sim.step();
            assertTrue(fullBat.getCharge() >= 0.0 && fullBat.getCharge() <= 1.0);
        }
        assertEquals(1.0, fullBat.getCharge(), 1e-6);

        // Empty battery discharging into a resistor must not go negative
        Simulator sim2 = new Simulator(0.05, 0.05, 50, 0.0025);
        sim2.init();
        StorageBatteryCore emptyBat = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        emptyBat.setCharge(0.00001);
        emptyBat.setAgingEnabled(false);
        emptyBat.attachToSimulator(sim2);

        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(0.0125);
        Resistor r = new Resistor(load, null).setResistance(1.0);
        ElectricalConnection loadConn = new ElectricalConnection(emptyBat.getPortLoad(), load);
        sim2.addElectricalLoad(load);
        sim2.addElectricalComponent(r);
        sim2.addElectricalComponent(loadConn);

        for (int i = 0; i < 40; i++) {
            sim2.step();
            assertTrue(emptyBat.getCharge() >= 0.0 && emptyBat.getCharge() <= 1.0);
        }
        assertTrue(emptyBat.getCharge() < 0.00001);
        emptyBat.setCharge(0.0);
        sim2.step();
        assertEquals(0.0, emptyBat.getCharge(), 1e-12);
        assertEquals(0.0, emptyBat.computeOpenCircuitVoltage(), 1e-12);
    }

    @Test
    void selfDischargeSlowlyDrainsIdleBattery() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.5);
        battery.setAgingEnabled(false);
        battery.attachToSimulator(sim);

        double initialCharge = battery.getCharge();
        double initialEnergy = battery.getStoredEnergyJ();
        for (int i = 0; i < 200; i++) { // 10 seconds idle
            sim.step();
        }
        assertTrue(battery.getCharge() < initialCharge, "Self-discharge should reduce charge on idle");
        assertTrue(battery.getStoredEnergyJ() < initialEnergy, "Self-discharge should reduce energy on idle");
    }

    @Test
    void thermalHeatingIsInvariantAcrossOversamplingAndElectricalPeriod() {
        double temp1x = runConstantLoadHeatingTicks(0.05, 1, 20);
        double temp50x = runConstantLoadHeatingTicks(0.05, 50, 20);
        double tempFinePeriod = runConstantLoadHeatingTicks(0.001, 50, 20);

        assertTrue(temp1x > 0.5, "Battery should noticeably heat under load: " + temp1x);
        assertEquals(temp1x, temp50x, temp1x * 0.02,
                "Heating with overSampling=50 must match overSampling=1");
        assertEquals(temp1x, tempFinePeriod, temp1x * 0.06,
                "Heating with electricalPeriod=0.001, overSampling=50 must not scale by 50x");
    }

    private static double runConstantLoadHeatingTicks(double electricalPeriod, int overSampling, int ticks) {
        Simulator sim = new Simulator(0.05, electricalPeriod, overSampling, 0.0025);
        sim.init();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.8);
        battery.setAgingEnabled(false);
        battery.attachToSimulator(sim);

        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(0.0125);
        Resistor resistor = new Resistor(load, null).setResistance(1.5);
        ElectricalConnection conn = new ElectricalConnection(battery.getPortLoad(), load);
        sim.addElectricalLoad(load);
        sim.addElectricalComponent(resistor);
        sim.addElectricalComponent(conn);

        for (int i = 0; i < ticks; i++) {
            sim.step();
        }
        return battery.getRelativeTemperatureCelsius();
    }

    @Test
    void chargingConservesEnergyBetweenSourceBatteryAndLosses() {
        Simulator sim = new Simulator(0.05, 0.001, 50, 0.0025);
        sim.init();

        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.MV_200V, () -> 1.0);
        battery.setCharge(0.3); // U_ocv = 190 V
        battery.setAgingEnabled(false);
        battery.attachToSimulator(sim);

        ElectricalLoad chargerLoad = new ElectricalLoad();
        chargerLoad.setSerialResistance(0.0125);
        VoltageSource chargerSrc = new VoltageSource("mvCharger", chargerLoad, null).setVoltage(215.0);
        ElectricalConnection conn = new ElectricalConnection(chargerLoad, battery.getPortLoad());

        sim.addElectricalLoad(chargerLoad);
        sim.addElectricalComponent(chargerSrc);
        sim.addElectricalComponent(conn);

        double initialEnergyJ = battery.getStoredEnergyJ();
        double sourceDeliveredJ = 0.0;
        double internalLossJ = 0.0;
        double connLossJ = 0.0;
        double selfDischargeLossJ = 0.0;

        for (int i = 0; i < 100; i++) { // 5 s
            sim.step();
            double dt = 0.05;
            double iBat = battery.getCurrent(); // negative while charging
            sourceDeliveredJ += (-chargerSrc.getCurrent()) * 215.0 * dt;
            internalLossJ += iBat * iBat * battery.getTier().getInternalResistanceOhm() * dt;
            connLossJ += iBat * iBat * conn.getResistance() * dt;
            double uOcv = battery.computeOpenCircuitVoltage();
            selfDischargeLossJ += (uOcv * uOcv / battery.getTier().getSelfDischargeResistanceOhm()) * dt;
        }

        double storedGainJ = battery.getStoredEnergyJ() - initialEnergyJ;
        double totalAccountedJ = storedGainJ + internalLossJ + connLossJ + selfDischargeLossJ;
        double relError = Math.abs(sourceDeliveredJ - totalAccountedJ) / sourceDeliveredJ;
        assertTrue(storedGainJ > 0.0);
        assertTrue(relError < 0.02,
                "Charging energy balance error too high: source=" + sourceDeliveredJ + ", accounted=" + totalAccountedJ);
    }

    @Test
    void agingReducesLifeAndCapacityAndClampsAtMinLife() {
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.6);
        double energyBefore = battery.getStoredEnergyJ();

        battery.changeLife(0.5);
        assertEquals(0.5, battery.getLife(), 1e-9);
        assertEquals(0.6, battery.getCharge(), 1e-9, "Relative charge should be preserved when life decreases");
        assertEquals(energyBefore * 0.5, battery.getStoredEnergyJ(), 1e-3);
        assertEquals(StorageBatteryTier.LV_50V.getEnergyCapacityJ() * 0.5, battery.getMaxEnergyJ(), 1e-3);

        // Simulate heavy load with aging enabled
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        battery.setLife(0.105);
        battery.setCharge(0.8);
        battery.setAgingEnabled(true);
        battery.attachToSimulator(sim);

        ElectricalLoad load = new ElectricalLoad();
        load.setSerialResistance(0.0125);
        Resistor resistor = new Resistor(load, null).setResistance(0.8);
        ElectricalConnection conn = new ElectricalConnection(battery.getPortLoad(), load);
        sim.addElectricalLoad(load);
        sim.addElectricalComponent(resistor);
        sim.addElectricalComponent(conn);

        for (int i = 0; i < 400; i++) {
            sim.step();
        }
        assertTrue(battery.getLife() >= StorageBatteryCore.MIN_LIFE - 1e-12);
        assertTrue(battery.getLife() < 0.105);
    }

    @Test
    void coldLimitTripsThermalWatchdogAndDestroysOnlyOnce() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.restoreState(0.5, 1.0, -300.0);

        AtomicInteger destructCalls = new AtomicInteger(0);
        battery.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destructCalls.incrementAndGet();
            }

            @Override
            public String describe() {
                return "ColdTestBattery";
            }
        });
        battery.attachToSimulator(sim);

        for (int i = 0; i < 50; i++) {
            sim.step();
        }

        assertTrue(battery.isDestroyed());
        assertEquals(1, destructCalls.get(), "destruct() must be invoked exactly once");

        double chargeAtDestruction = battery.getCharge();
        for (int i = 0; i < 10; i++) {
            sim.step();
        }
        assertEquals(chargeAtDestruction, battery.getCharge(), 1e-12,
                "Destroyed battery should not continue stepping charge");
    }

    @Test
    void reattachAndDetachCleanlyRemovesAllLoadsAndProcesses() {
        Simulator sim1 = new Simulator(0.05, 0.05, 50, 0.0025);
        sim1.init();
        Simulator sim2 = new Simulator(0.05, 0.05, 50, 0.0025);
        sim2.init();

        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.attachToSimulator(sim1);
        assertTrue(sim1.isRegistered(battery.getPortLoad()));
        assertTrue(sim1.isRegistered(battery.getInternalLoad()));

        // Attaching to sim2 must auto-detach from sim1
        battery.attachToSimulator(sim2);
        assertFalse(sim1.isRegistered(battery.getPortLoad()));
        assertFalse(sim1.isRegistered(battery.getInternalLoad()));
        assertTrue(sim1.getElectricalProcessList().isEmpty());
        assertDoesNotThrow(sim1::step);

        assertTrue(sim2.isRegistered(battery.getPortLoad()));
        assertTrue(sim2.isRegistered(battery.getInternalLoad()));
        assertFalse(sim2.getElectricalProcessList().isEmpty());

        battery.detachFromSimulator(sim2);
        assertFalse(sim2.isRegistered(battery.getPortLoad()));
        assertFalse(sim2.isRegistered(battery.getInternalLoad()));
        assertTrue(sim2.getElectricalProcessList().isEmpty());
        assertDoesNotThrow(sim2::step);
    }

    @Test
    void serverAndPureClassesContainNoClientBytecodeReferences() throws IOException {
        Class<?>[] serverClasses = {
                StorageBatteryCore.class,
                StorageBatteryTier.class,
                StorageBatteryBlock.class,
                StorageBatteryBlockEntity.class,
                StorageBatteryMenu.class
        };

        for (Class<?> clazz : serverClasses) {
            String resourcePath = clazz.getName().replace('.', '/') + ".class";
            try (InputStream in = clazz.getClassLoader().getResourceAsStream(resourcePath)) {
                assertNotNull(in, "Missing class bytecode for " + clazz.getName());
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                in.transferTo(out);
                String latin1 = out.toString(StandardCharsets.ISO_8859_1);
                assertFalse(latin1.contains("net/minecraft/client"),
                        clazz.getSimpleName() + " must not reference net.minecraft.client");
                assertFalse(latin1.contains("StorageBatteryScreen"),
                        clazz.getSimpleName() + " must not reference StorageBatteryScreen");
            }
        }
    }
}
