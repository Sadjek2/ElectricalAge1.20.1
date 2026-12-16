package mods.eln.breaker;

import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElectricalBreakerCoreTest {

    @Test
    void closedBreakerConductsAndOpenBreakerBlocksCurrent() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.attachToSimulator(sim);

        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(10.0);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        // Initially open -> B voltage near 0
        sim.step();
        core.postSimulatorStep(0.05);
        assertFalse(core.isSwitchState());
        assertTrue(core.getBVoltage() < 0.01, "Open breaker should block voltage");

        // Close breaker -> B voltage near 50V (minus small voltage drop across R_closed = 0.025)
        core.setSwitchState(true);
        sim.step();
        core.postSimulatorStep(0.05);
        assertTrue(core.isSwitchState());
        assertEquals(50.0 * (10.0 / 10.025), core.getBVoltage(), 0.5);
        assertEquals(50.0 / 10.025, core.getCurrent(), 0.2);

        // Toggle back open -> B voltage drops to ~0
        core.toggleSwitch();
        sim.step();
        core.postSimulatorStep(0.05);
        assertFalse(core.isSwitchState());
        assertTrue(core.getBVoltage() < 0.01);
    }

    @Test
    void tripsOnOvervoltageAndUndervoltage() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.attachToSimulator(sim);

        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(100.0);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        // Within [0, 65] -> stays closed
        core.setSwitchState(true);
        sim.step();
        assertTrue(core.isSwitchState());

        // Overvoltage: >= 65V -> trips open
        source.setVoltage(65.0);
        sim.step();
        assertFalse(core.isSwitchState(), "Breaker must trip at U >= voltageMax");

        // Reset at 50V, set voltageMin = 20V, then drop to 15V -> trips open
        source.setVoltage(50.0);
        core.setVoltageMin(20.0);
        core.setSwitchState(true);
        sim.step();
        assertTrue(core.isSwitchState());

        source.setVoltage(15.0);
        sim.step();
        assertFalse(core.isSwitchState(), "Breaker must trip at U < voltageMin");
    }

    @Test
    void tripsOnThermalOvercurrent() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        sim.init();
        ElectricalBreakerCore core = new ElectricalBreakerCore();
        core.setVoltageMax(500.0);
        core.attachToSimulator(sim);

        VoltageSource source = new VoltageSource("src", core.getALoad(), null).setVoltage(50.0);
        // R_total = 0.025 + 0.475 = 0.5 Ohm -> ~100 A
        Resistor load = new Resistor(core.getBLoad(), null).setResistance(0.475);
        sim.addElectricalComponent(source);
        sim.addElectricalComponent(load);

        core.setSwitchState(true);
        for (int i = 0; i < 100 && core.isSwitchState(); i++) {
            sim.step();
        }
        assertFalse(core.isSwitchState(), "Breaker must trip on sustained overcurrent");
        assertTrue(core.getThermalAccumulator() > core.getThermalTripThreshold());
    }

    @Test
    void nbtSaveAndLoadPreservesState() {
        ElectricalBreakerCore original = new ElectricalBreakerCore();
        original.setVoltageMin(12.5);
        original.setVoltageMax(58.0);
        original.setSwitchState(true);
        original.setThermalAccumulator(42.5);
        original.setAVoltage(49.5);
        original.setBVoltage(49.2);

        CompoundTag tag = new CompoundTag();
        original.saveNbt(tag);

        ElectricalBreakerCore restored = new ElectricalBreakerCore();
        restored.loadNbt(tag);

        assertTrue(restored.isSwitchState());
        assertEquals(12.5, restored.getVoltageMin(), 1e-6);
        assertEquals(58.0, restored.getVoltageMax(), 1e-6);
        assertEquals(42.5, restored.getThermalAccumulator(), 1e-6);
        assertEquals(49.5, restored.getAVoltage(), 1e-6);
        assertEquals(49.2, restored.getBVoltage(), 1e-6);
    }
}
