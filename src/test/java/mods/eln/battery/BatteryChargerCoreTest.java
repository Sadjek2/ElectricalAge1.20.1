package mods.eln.battery;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.MnaConst;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BatteryChargerCoreTest {

    private static Simulator createSimulator() {
        return new Simulator(0.05, 0.01, 5, 0.05);
    }

    private static IDestructible destructible(AtomicBoolean destroyed) {
        return new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "test-charger";
            }
        };
    }

    @Test
    void chargesNonFullBatteriesProportionallyAndGoesHighImpedanceWhenFull() {
        Simulator sim = createSimulator();
        BatteryChargerCore core = new BatteryChargerCore(50.0, 800.0);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        core.attachToSimulator(sim, destructible(destroyed));

        ElectricalLoad sourceLoad = new ElectricalLoad();
        sourceLoad.setSerialResistance(0.01);
        VoltageSource vs = new VoltageSource("src", sourceLoad, null).setVoltage(50.0);
        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(vs);

        Resistor line = new Resistor(sourceLoad, core.getElectricalLoad());
        line.setResistance(0.01);
        sim.addElectricalComponent(line);

        // Slot 0: 200W battery, Slot 1: 100W battery, both empty
        core.setSlot(0, true, 0.0, 1000.0, 200.0);
        core.setSlot(1, true, 0.0, 1000.0, 100.0);

        // Step simulator to establish voltage (also runs one 0.05s slowStep)
        sim.step();
        assertTrue(core.getVoltage() > 45.0, "Charger port should be near 50V");
        assertTrue(core.getPowerResistor().getResistance() < 10.0, "Load resistor should be active");

        // Reset slot energies and advance slowStep by exactly 1.0s
        core.setSlot(0, true, 0.0, 1000.0, 200.0);
        core.setSlot(1, true, 0.0, 1000.0, 100.0);
        core.consumeDirty();
        core.slowStep(1.0);
        assertEquals(200.0, core.getSlotEnergy(0), 5.0, "Slot 0 should charge at ~200 W");
        assertEquals(100.0, core.getSlotEnergy(1), 5.0, "Slot 1 should charge at ~100 W");
        assertTrue(core.consumeDirty());

        // Fill both batteries and verify high impedance
        core.setSlot(0, true, 1000.0, 1000.0, 200.0);
        core.setSlot(1, true, 1000.0, 1000.0, 100.0);
        core.slowStep(1.0);
        assertEquals(MnaConst.highImpedance, core.getPowerResistor().getResistance(), 1e-3);
        assertFalse(destroyed.get());
    }

    @Test
    void powerToggleDisablesChargingAndSetsHighImpedance() {
        Simulator sim = createSimulator();
        BatteryChargerCore core = new BatteryChargerCore(50.0, 800.0);
        core.attachToSimulator(sim, destructible(new AtomicBoolean(false)));
        core.setSlot(0, true, 0.0, 1000.0, 200.0);
        core.setStoredVoltage(50.0);

        core.setPowerOn(false);
        assertEquals(MnaConst.highImpedance, core.getPowerResistor().getResistance(), 1e-3);

        core.slowStep(1.0);
        assertEquals(0.0, core.getSlotEnergy(0), 1e-9);
    }

    @Test
    void voltageWatchdogTriggersOnSustainedOvervoltage() {
        Simulator sim = createSimulator();
        BatteryChargerCore core = new BatteryChargerCore(50.0, 800.0);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        core.attachToSimulator(sim, destructible(destroyed));

        // 100V > 1.3 * 50V = 65V
        ElectricalLoad sourceLoad = new ElectricalLoad();
        VoltageSource vs = new VoltageSource("src", sourceLoad, null).setVoltage(100.0);
        Resistor line = new Resistor(sourceLoad, core.getElectricalLoad());
        line.setResistance(0.01);
        sim.addElectricalLoad(sourceLoad);
        sim.addElectricalComponent(vs);
        sim.addElectricalComponent(line);

        for (int i = 0; i < 400; i++) {
            sim.step();
            if (destroyed.get()) {
                break;
            }
        }
        assertTrue(destroyed.get(), "Sustained overvoltage should trigger VoltageWatchdog destruction");
    }
}
