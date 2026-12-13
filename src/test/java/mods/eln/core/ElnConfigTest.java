package mods.eln.core;

import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoadInitializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ElnConfig} and {@link ElnConfig.SimulationSettings}.
 */
class ElnConfigTest {

    @Test
    void defaultsMatch1710ParityAndTpsContract() {
        ElnConfig.SimulationSettings defaults = ElnConfig.SimulationSettings.defaults();

        assertEquals(20.0, defaults.electricalFrequency(), 1e-9);
        assertEquals(0.05, defaults.electricalPeriodSeconds(), 1e-9);
        assertEquals(50, defaults.electricalInterSystemOverSampling());
        assertEquals(400.0, defaults.thermalFrequency(), 1e-9);
        assertEquals(0.0025, defaults.thermalPeriodSeconds(), 1e-9);
    }

    @Test
    void fallsBackToDefaultsWhenForgeConfigIsNotLoaded() {
        assertFalse(ElnConfig.SPEC.isLoaded(), "ForgeConfigSpec should not be loaded in standalone JUnit tests");

        ElnConfig.SimulationSettings settings = assertDoesNotThrow(ElnConfig::getSimulationSettings);
        assertEquals(ElnConfig.SimulationSettings.defaults(), settings);
    }

    @Test
    void forgeSpecDefinesSimulationKeys() {
        assertTrue(ElnConfig.SPEC.getValues().contains("simulation.electricalFrequency"));
        assertTrue(ElnConfig.SPEC.getValues().contains("simulation.electricalInterSystemOverSampling"));
        assertTrue(ElnConfig.SPEC.getValues().contains("simulation.thermalFrequency"));
    }

    @Test
    void computesPeriodsAsInverseOfFrequencies() {
        ElnConfig.SimulationSettings settings = ElnConfig.SimulationSettings.of(10.0, 25, 200.0);

        assertEquals(10.0, settings.electricalFrequency(), 1e-9);
        assertEquals(0.1, settings.electricalPeriodSeconds(), 1e-9);
        assertEquals(25, settings.electricalInterSystemOverSampling());
        assertEquals(200.0, settings.thermalFrequency(), 1e-9);
        assertEquals(0.005, settings.thermalPeriodSeconds(), 1e-9);
    }

    @Test
    void clampsOutOfRangeAndNonFiniteValuesSafely() {
        ElnConfig.SimulationSettings tooLow = ElnConfig.SimulationSettings.of(0.0, 0, -5.0);
        assertEquals(ElnConfig.MIN_ELECTRICAL_FREQUENCY, tooLow.electricalFrequency(), 1e-9);
        assertEquals(1.0 / ElnConfig.MIN_ELECTRICAL_FREQUENCY, tooLow.electricalPeriodSeconds(), 1e-9);
        assertEquals(ElnConfig.MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING, tooLow.electricalInterSystemOverSampling());
        assertEquals(ElnConfig.MIN_THERMAL_FREQUENCY, tooLow.thermalFrequency(), 1e-9);
        assertEquals(1.0 / ElnConfig.MIN_THERMAL_FREQUENCY, tooLow.thermalPeriodSeconds(), 1e-9);

        ElnConfig.SimulationSettings tooHigh = ElnConfig.SimulationSettings.of(10_000.0, 99_999, 50_000.0);
        assertEquals(ElnConfig.MAX_ELECTRICAL_FREQUENCY, tooHigh.electricalFrequency(), 1e-9);
        assertEquals(1.0 / ElnConfig.MAX_ELECTRICAL_FREQUENCY, tooHigh.electricalPeriodSeconds(), 1e-9);
        assertEquals(ElnConfig.MAX_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING, tooHigh.electricalInterSystemOverSampling());
        assertEquals(ElnConfig.MAX_THERMAL_FREQUENCY, tooHigh.thermalFrequency(), 1e-9);
        assertEquals(1.0 / ElnConfig.MAX_THERMAL_FREQUENCY, tooHigh.thermalPeriodSeconds(), 1e-9);

        ElnConfig.SimulationSettings nonFinite = ElnConfig.SimulationSettings.of(Double.NaN, -10, Double.POSITIVE_INFINITY);
        assertEquals(ElnConfig.DEFAULT_ELECTRICAL_FREQUENCY, nonFinite.electricalFrequency(), 1e-9);
        assertEquals(ElnConfig.MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING, nonFinite.electricalInterSystemOverSampling());
        assertEquals(ElnConfig.DEFAULT_THERMAL_FREQUENCY, nonFinite.thermalFrequency(), 1e-9);
    }

    @Test
    void worldCircuitManagerCreateSimulatorUsesConfiguredPeriodsAndThermalStability() {
        Simulator defaultSim = WorldCircuitManager.createSimulator(null);
        assertTrue(defaultSim.isRunning());
        assertEquals(WorldCircuitManager.TICK_DT_SECONDS, defaultSim.callPeriod, 1e-9);
        assertEquals(0.05, defaultSim.electricalPeriod, 1e-9);
        assertEquals(0.0025, defaultSim.thermalPeriod, 1e-9);

        ThermalLoadInitializer.ThermalParams cableParams = ThermalLoadInitializer.lv50VCableThermal();
        assertTrue(defaultSim.checkThermalLoad(
                1.0 / cableParams.thermalConductance(),
                1.0 / cableParams.coolingFactor(),
                cableParams.thermalMass()
        ));

        ElnConfig.SimulationSettings custom = ElnConfig.SimulationSettings.of(40.0, 80, 500.0);
        Simulator customSim = WorldCircuitManager.createSimulator(custom);
        assertTrue(customSim.isRunning());
        assertEquals(WorldCircuitManager.TICK_DT_SECONDS, customSim.callPeriod, 1e-9);
        assertEquals(0.025, customSim.electricalPeriod, 1e-9);
        assertEquals(0.002, customSim.thermalPeriod, 1e-9);
    }
}
