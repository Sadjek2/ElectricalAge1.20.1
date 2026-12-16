package mods.eln.storagebattery;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class StorageBatteryCoreTest {
    private static Simulator newOversampledSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    @Test
    void voltageCurveAndEnergyCapacityMatchTierSpecs() {
        assertEquals(0.0, StorageBatteryTier.evaluateNormalizedVoltage(0.0), 1e-9);
        assertEquals(0.9, StorageBatteryTier.evaluateNormalizedVoltage(0.2), 1e-9);
        assertEquals(1.0, StorageBatteryTier.evaluateNormalizedVoltage(0.4), 1e-9);
        assertEquals(1.025, StorageBatteryTier.evaluateNormalizedVoltage(0.6), 1e-9);
        assertEquals(1.04, StorageBatteryTier.evaluateNormalizedVoltage(0.8), 1e-9);
        assertEquals(1.05, StorageBatteryTier.evaluateNormalizedVoltage(1.0), 1e-9);

        StorageBatteryCore lv = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        lv.setCharge(0.4);
        assertEquals(50.0, lv.computeOpenCircuitVoltage(), 1e-6);
        lv.setCharge(1.0);
        assertEquals(1_500_000.0, lv.getStoredEnergyJ(), 1e-3);

        StorageBatteryCore mv = new StorageBatteryCore(StorageBatteryTier.MV_200V, () -> 1.0);
        mv.setCharge(0.4);
        assertEquals(200.0, mv.computeOpenCircuitVoltage(), 1e-6);
        mv.setCharge(1.0);
        assertEquals(6_000_000.0, mv.getStoredEnergyJ(), 1e-3);
    }

    @Test
    void chargingFromVoltageSourceIncreasesCharge() {
        Simulator sim = newOversampledSimulator();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.2); // U_ocv = 45 V
        battery.setAgingEnabled(false);
        battery.attachToSimulator(sim);

        ElectricalLoad chargerLoad = new ElectricalLoad();
        chargerLoad.setSerialResistance(0.0125);
        VoltageSource chargerSrc = new VoltageSource("charger", chargerLoad, null).setVoltage(54.0);
        ElectricalConnection conn = new ElectricalConnection(chargerLoad, battery.getPortLoad());

        sim.addElectricalLoad(chargerLoad);
        sim.addElectricalComponent(chargerSrc);
        sim.addElectricalComponent(conn);

        double initialCharge = battery.getCharge();
        for (int i = 0; i < 40; i++) {
            sim.step();
        }

        assertTrue(battery.getCurrent() < 0.0, "Charging current should be negative");
        assertTrue(battery.getCharge() > initialCharge, "Charge should increase when charging");
        assertTrue(battery.getTerminalVoltage() > battery.computeOpenCircuitVoltage(),
                "Terminal voltage should exceed OCV while charging");
    }

    @Test
    void dischargingIntoLoadDecreasesChargeAndConservesEnergy() {
        Simulator sim = newOversampledSimulator();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.6); // U_ocv = 51.25 V
        battery.setAgingEnabled(false);
        battery.attachToSimulator(sim);

        ElectricalLoad loadNode = new ElectricalLoad();
        loadNode.setSerialResistance(0.0125);
        Resistor loadResistor = new Resistor(loadNode, null).setResistance(5.0); // ~10 A, ~500 W
        ElectricalConnection conn = new ElectricalConnection(battery.getPortLoad(), loadNode);

        sim.addElectricalLoad(loadNode);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(conn);

        double initialEnergyJ = battery.getStoredEnergyJ();
        double initialCharge = battery.getCharge();
        double deliveredLoadEnergyJ = 0.0;
        double connEnergyJ = 0.0;
        double internalRsEnergyJ = 0.0;

        for (int i = 0; i < 200; i++) { // 10 seconds
            sim.step();
            double dt = 0.05;
            double iLoad = battery.getCurrent();
            deliveredLoadEnergyJ += loadResistor.getPower() * dt;
            connEnergyJ += iLoad * iLoad * conn.getResistance() * dt;
            internalRsEnergyJ += iLoad * iLoad * battery.getTier().getInternalResistanceOhm() * dt;
        }

        assertTrue(battery.getCurrent() > 0.0, "Discharging current should be positive");
        assertTrue(battery.getCharge() < initialCharge, "Charge should decrease when discharging");
        assertTrue(battery.getTerminalVoltage() < battery.computeOpenCircuitVoltage(),
                "Terminal voltage should drop below OCV under load");

        double batteryEnergyDeltaJ = initialEnergyJ - battery.getStoredEnergyJ();
        double accountedEnergyJ = deliveredLoadEnergyJ + connEnergyJ + internalRsEnergyJ;
        double relativeError = Math.abs(batteryEnergyDeltaJ - accountedEnergyJ) / batteryEnergyDeltaJ;
        assertTrue(relativeError < 0.02,
                "Energy should be conserved within 2%, delta=" + batteryEnergyDeltaJ + ", accounted=" + accountedEnergyJ);
    }

    @Test
    void thermalLossesHeatBatteryCorrectlyWithOversamplingAndTripWatchdog() {
        Simulator sim = newOversampledSimulator();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.8);
        battery.setAgingEnabled(false);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        battery.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "TestBattery";
            }
        });
        battery.attachToSimulator(sim);

        // Heavy overload: 0.4 Ohm load -> ~100 A -> P_loss = 100^2 * 0.1 = 1000 W
        ElectricalLoad heavyLoad = new ElectricalLoad();
        heavyLoad.setSerialResistance(0.0125);
        Resistor heavyResistor = new Resistor(heavyLoad, null).setResistance(0.4);
        ElectricalConnection conn = new ElectricalConnection(battery.getPortLoad(), heavyLoad);

        sim.addElectricalLoad(heavyLoad);
        sim.addElectricalComponent(heavyResistor);
        sim.addElectricalComponent(conn);

        // After 1 tick (0.05 s), verify temperature rise is NOT multiplied by overSampling=50:
        // Expected dT ~ (P_loss * 0.05) / C_th ~ (1000 * 0.05) / 28.8 ~ 1.7 C (definitely < 10 C).
        sim.step();
        double tempAfterOneTickRel = battery.getRelativeTemperatureCelsius();
        assertTrue(tempAfterOneTickRel > 0.1 && tempAfterOneTickRel < 10.0,
                "Single-tick temperature rise should match 1x dt (not 50x oversampling): " + tempAfterOneTickRel);

        // Continue overload until ThermalWatchdog trips (> 60 C relative = 80 C absolute)
        for (int i = 0; i < 400 && !destroyed.get(); i++) {
            sim.step();
        }

        assertTrue(destroyed.get(), "ThermalWatchdog should trigger destruction on sustained thermal overload");
        assertTrue(battery.isDestroyed());
        assertTrue(battery.getTemperatureCelsius() > PhysicalConstant.ambientTemperatureCelsius + 60.0);
    }

    @Test
    void overvoltageTripsVoltageWatchdog() {
        Simulator sim = newOversampledSimulator();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.setCharge(0.5);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        battery.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "OvervoltageTestBattery";
            }
        });
        battery.attachToSimulator(sim);

        ElectricalLoad hvLoad = new ElectricalLoad();
        hvLoad.setSerialResistance(0.0125);
        VoltageSource hvSource = new VoltageSource("hvSrc", hvLoad, null).setVoltage(200.0);
        ElectricalConnection conn = new ElectricalConnection(hvLoad, battery.getPortLoad());

        sim.addElectricalLoad(hvLoad);
        sim.addElectricalComponent(hvSource);
        sim.addElectricalComponent(conn);

        for (int i = 0; i < 100 && !destroyed.get(); i++) {
            sim.step();
        }

        assertTrue(destroyed.get(), "VoltageWatchdog should destroy 50V battery connected to 200V");
        assertTrue(battery.isDestroyed());
    }

    @Test
    void detachFromSimulatorRemovesAllOwnedEntities() {
        Simulator sim = newOversampledSimulator();
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.MV_200V, () -> 1.0);

        battery.attachToSimulator(sim);
        assertTrue(sim.isRegistered(battery.getPortLoad()));
        assertTrue(sim.isRegistered(battery.getInternalLoad()));
        assertFalse(sim.getElectricalProcessList().isEmpty());

        battery.detachFromSimulator(sim);
        assertFalse(sim.isRegistered(battery.getPortLoad()));
        assertFalse(sim.isRegistered(battery.getInternalLoad()));
        assertTrue(sim.getElectricalProcessList().isEmpty());

        // Simulator should step cleanly after detachment
        assertDoesNotThrow(sim::step);
    }

    @Test
    void restoreStateRestoresChargeLifeAndTemperature() {
        StorageBatteryCore battery = new StorageBatteryCore(StorageBatteryTier.LV_50V, () -> 1.0);
        battery.restoreState(0.75, 0.85, 25.0);

        assertEquals(0.75, battery.getCharge(), 1e-9);
        assertEquals(0.85, battery.getLife(), 1e-9);
        assertEquals(25.0, battery.getRelativeTemperatureCelsius(), 1e-9);
        assertEquals(45.0, battery.getTemperatureCelsius(), 1e-9);
    }
}
