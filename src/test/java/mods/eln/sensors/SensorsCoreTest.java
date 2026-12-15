package mods.eln.sensors;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SensorsCoreTest {
    @Test
    void scalingClampsAndHandlesInvertedOrDegenerateRanges() {
        assertEquals(0.0, SensorScaling.scaleToSignalVoltage(0.0, 0.0, 50.0), 1e-6);
        assertEquals(2.5, SensorScaling.scaleToSignalVoltage(25.0, 0.0, 50.0), 1e-6);
        assertEquals(5.0, SensorScaling.scaleToSignalVoltage(100.0, 0.0, 50.0), 1e-6);
        assertEquals(0.0, SensorScaling.scaleToSignalVoltage(-10.0, 0.0, 50.0), 1e-6);

        // Inverted range: 50 -> 0V, 0 -> 5V
        assertEquals(0.0, SensorScaling.scaleToSignalVoltage(50.0, 50.0, 0.0), 1e-6);
        assertEquals(5.0, SensorScaling.scaleToSignalVoltage(0.0, 50.0, 0.0), 1e-6);

        // Degenerate range (low == high) must not produce NaN/Infinity
        double deg = SensorScaling.scaleToSignalVoltage(10.0, 10.0, 10.0);
        assertTrue(Double.isFinite(deg));
        assertEquals(0.0, deg, 1e-6);
    }

    @Test
    void voltageSensorMeasuresAppliedVoltage() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ElectricalSensorCore core = new ElectricalSensorCore(true);
        core.setRange(0.0, 50.0);

        VoltageSource src = new VoltageSource("src", core.getALoad(), null);
        src.setVoltage(25.0);

        core.attachToSimulator(sim);
        sim.addElectricalComponent(src);

        for (int i = 0; i < 2; i++) {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }

        assertEquals(25.0, core.getMeasuredValue(), 1e-2);
        assertEquals(2.5, core.getOutputVoltage(), 1e-2);

        // Mode & direction cannot be changed from VOLTAGE on voltageOnly sensor
        core.setMode(ElectricalSensorCore.Mode.CURRENT);
        assertEquals(ElectricalSensorCore.Mode.VOLTAGE, core.getMode());
    }

    @Test
    void fullElectricalSensorMeasuresCurrentAndPowerWithDirection() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ElectricalSensorCore core = new ElectricalSensorCore(false);
        core.setMode(ElectricalSensorCore.Mode.CURRENT);
        core.setDirectionMode(ElectricalSensorCore.DirectionMode.A_TO_B);
        core.setRange(0.0, 10.0); // 0..10 A -> 0..5 V

        // Source on aLoad (50 V), load resistor on bLoad (10 Ohm -> ~5 A A->B)
        VoltageSource src = new VoltageSource("src", core.getALoad(), null);
        src.setVoltage(50.0);
        Resistor load = new Resistor(core.getBLoad(), null);
        load.setResistance(10.0);

        core.attachToSimulator(sim);
        sim.addElectricalComponent(src);
        sim.addElectricalComponent(load);

        for (int i = 0; i < 3; i++) {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }

        // Current ~ 5.0 A => ~2.5 V
        assertEquals(5.0, core.getMeasuredValue(), 0.05);
        assertEquals(2.5, core.getOutputVoltage(), 0.05);

        // B_TO_A should read negative (-5 A) -> clamped to 0 V
        core.setDirectionMode(ElectricalSensorCore.DirectionMode.B_TO_A);
        for (int i = 0; i < 2; i++) {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertTrue(core.getMeasuredValue() < 0.0);
        assertEquals(0.0, core.getOutputVoltage(), 1e-6);

        // Power mode: ~250 W on 0..500 W -> ~2.5 V
        core.setMode(ElectricalSensorCore.Mode.POWER);
        core.setDirectionMode(ElectricalSensorCore.DirectionMode.BOTH);
        core.setRange(0.0, 500.0);
        for (int i = 0; i < 2; i++) {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertEquals(250.0, core.getMeasuredValue(), 2.0);
        assertEquals(2.5, core.getOutputVoltage(), 0.05);
    }

    @Test
    void thermalSensorTracksTemperatureAndPower() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ThermalSensorCore core = new ThermalSensorCore(false);
        core.setMode(ThermalSensorCore.Mode.TEMPERATURE);
        core.setRange(20.0, 120.0); // 20°C..120°C -> 0..5V

        ThermalLoad heater = new ThermalLoad();
        heater.set(ThermalSensorCore.THERMAL_RS_K_PER_W, ThermalSensorCore.THERMAL_RP_K_PER_W, ThermalSensorCore.THERMAL_CAPACITY_J_PER_K);
        heater.setAsSlow();
        ThermalConnection conn = new ThermalConnection(heater, core.getThermalLoad());

        core.attachToSimulator(sim);
        sim.addThermalLoad(heater);
        sim.addThermalConnection(conn);

        for (int i = 0; i < 60; i++) {
            heater.movePowerTo(500.0);
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }

        assertTrue(core.getMeasuredValue() > PhysicalConstant.ambientTemperatureCelsius + 5.0);
        assertTrue(core.getOutputVoltage() > 0.25);
        assertTrue(core.getOutputVoltage() <= 5.0);
    }

    @Test
    void lightSensorOutputsProportionalSignalAndComputesDaylight() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        LightSensorCore core = new LightSensorCore(false);
        core.attachToSimulator(sim);

        core.setLightLevel(15);
        for (int i = 0; i < 2; i++) {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertEquals(5.0, core.getOutputVoltage(), 1e-4);

        core.setLightLevel(0);
        for (int i = 0; i < 2; i++) {
            core.preSimulatorStep(0.05);
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertEquals(0.0, core.getOutputVoltage(), 1e-4);

        // Noon (celestial angle 0) preserves sky light 15; midnight (pi) yields 0
        assertEquals(15, LightSensorCore.computeDaylightLevel(15, 0.0f));
        assertEquals(0, LightSensorCore.computeDaylightLevel(15, (float) Math.PI));
    }
}
