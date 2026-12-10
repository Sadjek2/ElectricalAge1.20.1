package mods.eln.furnace;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.MnaConst;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ElectricalFurnaceLogicTest {

    private static final double DT = 0.05;

    private static mods.eln.sim.destruct.IDestructible destructible(Runnable action) {
        return new mods.eln.sim.destruct.IDestructible() {
            @Override
            public void destruct() {
                action.run();
            }

            @Override
            public String describe() {
                return "TestDestructible";
            }
        };
    }

    private static Simulator createTestSimulator(ElectricalFurnaceLogic furnace, double supplyVoltage) {
        Simulator sim = new Simulator(DT, DT, 1, DT);
        sim.init();

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.0125);
        sim.addElectricalLoad(sourceLoad);

        VoltageSource source = new VoltageSource("test_src", sourceLoad, null).setVoltage(supplyVoltage);
        sim.addElectricalComponent(source);

        furnace.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(sourceLoad, furnace.getElectricalLoad()));
        return sim;
    }

    @Test
    void functionTablesAndHeatingSpecsMatch1710Reference() {
        assertEquals(0.0, ElectricalFurnaceLogic.PF_T.getValue(0.0), 1e-6);
        assertEquals(20.0, ElectricalFurnaceLogic.PF_T.getValue(80.0), 1e-6);
        assertEquals(240.0, ElectricalFurnaceLogic.PF_T.getValue(400.0), 1e-6);
        assertEquals(1481.76, ElectricalFurnaceLogic.PF_T.getValue(800.0), 1e-6);

        assertEquals(0.001, ElectricalFurnaceLogic.THERMAL_PLOST_F_T.getValue(0.0), 1e-6);
        assertEquals(10.0, HeatingElementSpec.COPPER_50V.resistance, 1e-6);
        assertEquals(5.0, HeatingElementSpec.TUNGSTEN_50V.resistance, 1e-6);
    }

    @Test
    void heatsUpSmeltsItemsAndAutoShutsDown() {
        ElectricalFurnaceLogic furnace = new ElectricalFurnaceLogic();
        furnace.setHeatingElement(HeatingElementSpec.COPPER_50V); // 50V, 250W -> R=10 ohm
        furnace.setAutoShutDown(true);

        Simulator sim = createTestSimulator(furnace, 50.0);
        AtomicInteger itemsRemaining = new AtomicInteger(2);

        for (int tick = 0; tick < 1200; tick++) {
            boolean canSmelt = itemsRemaining.get() > 0;
            furnace.preSimulatorStep();
            sim.step();
            furnace.tickSlow(DT, canSmelt, false, () -> itemsRemaining.decrementAndGet() > 0);
            if (itemsRemaining.get() == 0) {
                break;
            }
        }

        assertEquals(0, itemsRemaining.get(), "Both items should have finished smelting within 60s");
        assertTrue(furnace.getTemperatureRel() > 100.0, "Furnace should have heated up significantly");
        assertFalse(furnace.isPowerOn(), "Auto-shutdown should turn power off after smelting completes");
    }

    @Test
    void analogRegulatorHoldsSteadyStateTemperature() {
        ElectricalFurnaceLogic furnace = new ElectricalFurnaceLogic();
        furnace.setHeatingElement(HeatingElementSpec.TUNGSTEN_50V); // 50V, 500W
        furnace.setRegulator(RegulatorSpec.ANALOG);
        furnace.setAutoShutDown(false);
        furnace.setPowerOn(true);
        furnace.setTargetTemperatureRel(300.0);

        Simulator sim = createTestSimulator(furnace, 50.0);

        for (int tick = 0; tick < 2400; tick++) {
            furnace.preSimulatorStep();
            sim.step();
            furnace.tickSlow(DT, false, false, null);
        }

        assertEquals(300.0, furnace.getTemperatureRel(), 15.0,
                "PID analog regulator should hold temperature near 300 C relative");
    }

    @Test
    void operatesSafelyAt500To800CelsiusWithoutExplosion() {
        ElectricalFurnaceLogic furnace = new ElectricalFurnaceLogic();
        furnace.setHeatingElement(HeatingElementSpec.TUNGSTEN_800V); // 800V, 4812W
        furnace.setRegulator(RegulatorSpec.ANALOG);
        furnace.setAutoShutDown(false);
        furnace.setPowerOn(true);
        furnace.setTargetTemperatureRel(750.0);

        AtomicBoolean destroyed = new AtomicBoolean(false);
        furnace.setDestructionTarget(destructible(() -> destroyed.set(true)));

        Simulator sim = createTestSimulator(furnace, 800.0);

        for (int tick = 0; tick < 2400; tick++) {
            furnace.preSimulatorStep();
            sim.step();
            furnace.tickSlow(DT, false, false, null);
        }

        assertFalse(destroyed.get(), "Furnace must not explode during normal high-temperature operation (500-800 C rel)");
        assertTrue(furnace.getTemperatureRel() >= 500.0 && furnace.getTemperatureRel() <= 800.0,
                "Expected operating temperature in 500-800 C rel, got: " + furnace.getTemperatureRel());
    }

    @Test
    void idleBehaviorAutoAndManualShutdown() {
        // Auto-shutdown with empty input keeps power off and current ~0
        ElectricalFurnaceLogic autoFurnace = new ElectricalFurnaceLogic();
        autoFurnace.setHeatingElement(HeatingElementSpec.COPPER_50V);
        autoFurnace.setAutoShutDown(true);
        Simulator autoSim = createTestSimulator(autoFurnace, 50.0);

        for (int tick = 0; tick < 40; tick++) {
            autoFurnace.preSimulatorStep();
            autoSim.step();
            autoFurnace.tickSlow(DT, false, false, null);
        }

        assertFalse(autoFurnace.isPowerOn());
        assertEquals(0.0, Math.abs(autoFurnace.getCurrent()), 1e-4);
        assertEquals(0.0, autoFurnace.getTemperatureRel(), 1e-3);

        // Manual shutdown with powerOn=true and empty input heats up to equilibrium
        ElectricalFurnaceLogic manualFurnace = new ElectricalFurnaceLogic();
        manualFurnace.setHeatingElement(HeatingElementSpec.COPPER_50V);
        manualFurnace.setAutoShutDown(false);
        manualFurnace.setPowerOn(true);
        Simulator manualSim = createTestSimulator(manualFurnace, 50.0);

        for (int tick = 0; tick < 400; tick++) {
            manualFurnace.preSimulatorStep();
            manualSim.step();
            manualFurnace.tickSlow(DT, false, false, null);
        }

        assertTrue(manualFurnace.isPowerOn());
        assertTrue(manualFurnace.getTemperatureRel() > 100.0, "Manual mode should heat even with empty input");
    }

    @Test
    void inputChangeResetsSmeltProgress() {
        ElectricalFurnaceLogic furnace = new ElectricalFurnaceLogic();
        furnace.setHeatingElement(HeatingElementSpec.TUNGSTEN_50V);
        furnace.setAutoShutDown(false);
        furnace.setPowerOn(true);
        furnace.setTemperatureRel(500.0);

        Simulator sim = createTestSimulator(furnace, 50.0);

        // Advance until progress is ~50%
        for (int tick = 0; tick < 200; tick++) {
            furnace.preSimulatorStep();
            sim.step();
            furnace.tickSlow(DT, true, false, null);
            if (furnace.getSmeltProgress() >= 0.45) {
                break;
            }
        }
        assertTrue(furnace.getSmeltProgress() >= 0.45, "Expected smelt progress to reach ~50%");

        // Changing input resets energyCounter to 0.0
        furnace.preSimulatorStep();
        sim.step();
        furnace.tickSlow(DT, true, true, null);
        assertTrue(furnace.getSmeltProgress() < 0.1,
                "Input change should reset energyCounter before accumulating only the new tick");
        assertTrue(furnace.getEnergyCounter() < ElectricalFurnaceLogic.ENERGY_NEEDED_PER_SMELT * 0.1);
    }

    @Test
    void onOffRegulatorsMaintainHysteresisBand() {
        // ON_OFF_1: hysteresis = 0.01 * 500 / 2 = +/- 2.5 C
        ElectricalFurnaceLogic reg1 = new ElectricalFurnaceLogic();
        reg1.setHeatingElement(HeatingElementSpec.TUNGSTEN_50V);
        reg1.setRegulator(RegulatorSpec.ON_OFF_1);
        reg1.setAutoShutDown(false);
        reg1.setPowerOn(true);
        reg1.setTargetTemperatureRel(300.0);

        Simulator sim1 = createTestSimulator(reg1, 50.0);
        for (int tick = 0; tick < 2400; tick++) {
            reg1.preSimulatorStep();
            sim1.step();
            reg1.tickSlow(DT, false, false, null);
        }
        assertEquals(300.0, reg1.getTemperatureRel(), 10.0);

        // ON_OFF_10: hysteresis = 0.1 * 500 / 2 = +/- 25.0 C
        ElectricalFurnaceLogic reg10 = new ElectricalFurnaceLogic();
        reg10.setHeatingElement(HeatingElementSpec.TUNGSTEN_50V);
        reg10.setRegulator(RegulatorSpec.ON_OFF_10);
        reg10.setAutoShutDown(false);
        reg10.setPowerOn(true);
        reg10.setTargetTemperatureRel(300.0);

        Simulator sim10 = createTestSimulator(reg10, 50.0);
        for (int tick = 0; tick < 2400; tick++) {
            reg10.preSimulatorStep();
            sim10.step();
            reg10.tickSlow(DT, false, false, null);
        }
        assertEquals(300.0, reg10.getTemperatureRel(), 30.0);
    }

    @Test
    void noHeatingElementHasHighImpedanceAndNoExplosion() {
        ElectricalFurnaceLogic furnace = new ElectricalFurnaceLogic();
        furnace.setHeatingElement(null);
        furnace.setAutoShutDown(false);
        furnace.setPowerOn(true);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        furnace.setDestructionTarget(destructible(() -> destroyed.set(true)));

        Simulator sim = createTestSimulator(furnace, 3200.0);

        for (int tick = 0; tick < 200; tick++) {
            furnace.preSimulatorStep();
            sim.step();
            furnace.tickSlow(DT, false, false, null);
        }

        assertEquals(MnaConst.highImpedance, furnace.getHeatingCorpResistor().getBaseResistance(), 1e-3);
        assertEquals(0.0, Math.abs(furnace.getCurrent()), 1e-4);
        assertFalse(destroyed.get(), "Furnace without heating element should not explode even at 3200V");
    }

    @Test
    void thermalInsulationHalvesHeatLoss() {
        ElectricalFurnaceLogic uninsulated = new ElectricalFurnaceLogic();
        uninsulated.setTemperatureRel(400.0);
        uninsulated.setThermalConductionFactor(1.0);
        uninsulated.refreshThermalRp();

        ElectricalFurnaceLogic insulated = new ElectricalFurnaceLogic();
        insulated.setTemperatureRel(400.0);
        insulated.setThermalConductionFactor(0.5);
        insulated.refreshThermalRp();

        assertEquals(uninsulated.getThermalLoad().Rp * 2.0, insulated.getThermalLoad().Rp, 1e-6);
    }

    @Test
    void overvoltageWatchdogTriggersDestruction() {
        ElectricalFurnaceLogic furnace = new ElectricalFurnaceLogic();
        furnace.setHeatingElement(HeatingElementSpec.COPPER_50V); // nominal 50V, max 65V
        AtomicBoolean destroyed = new AtomicBoolean(false);
        furnace.setDestructionTarget(destructible(() -> destroyed.set(true)));

        Simulator sim = createTestSimulator(furnace, 90.0);

        for (int tick = 0; tick < 400 && !destroyed.get(); tick++) {
            furnace.preSimulatorStep();
            sim.step();
            furnace.tickSlow(DT, false, false, null);
        }

        assertTrue(destroyed.get(), "Overvoltage (90V on 50V element) should trigger VoltageWatchdog destruction");
    }

    @Test
    void stateSaveAndRestorePreservesProgressAndTemperature() {
        ElectricalFurnaceLogic original = new ElectricalFurnaceLogic();
        original.setPowerOn(true);
        original.setAutoShutDown(false);
        original.setTargetTemperatureRel(450.0);
        original.setTemperatureRel(312.5);
        original.setEnergyCounter(625.0);
        original.setSmeltInProcess(true);
        original.setErrorIntegrated(0.42);

        ElectricalFurnaceLogic restored = new ElectricalFurnaceLogic();
        restored.setPowerOn(original.isPowerOn());
        restored.setAutoShutDown(original.isAutoShutDown());
        restored.setTargetTemperatureRel(original.getTargetTemperatureRel());
        restored.setTemperatureRel(original.getTemperatureRel());
        restored.setEnergyCounter(original.getEnergyCounter());
        restored.setSmeltInProcess(original.isSmeltInProcess());
        restored.setErrorIntegrated(original.getErrorIntegrated());

        assertTrue(restored.isPowerOn());
        assertFalse(restored.isAutoShutDown());
        assertEquals(450.0, restored.getTargetTemperatureRel(), 1e-6);
        assertEquals(312.5, restored.getTemperatureRel(), 1e-6);
        assertEquals(0.625, restored.getSmeltProgress(), 1e-6);
        assertTrue(restored.isSmeltInProcess());
        assertEquals(0.42, restored.getErrorIntegrated(), 1e-6);
    }
}
