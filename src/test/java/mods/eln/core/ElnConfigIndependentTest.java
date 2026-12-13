package mods.eln.core;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent QA tests for {@link ElnConfig} boundary values, {@link ForgeConfigSpec}
 * metadata/validation, and runtime {@link CommentedConfig} loading/fallback.
 */
class ElnConfigIndependentTest {

    @AfterEach
    void resetSpecConfig() {
        ElnConfig.SPEC.setConfig(null);
    }

    @Test
    void exactBoundaryValuesArePreservedWithoutRoundingOrClamping() {
        ElnConfig.SimulationSettings min = ElnConfig.SimulationSettings.of(
                ElnConfig.MIN_ELECTRICAL_FREQUENCY,
                ElnConfig.MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING,
                ElnConfig.MIN_THERMAL_FREQUENCY
        );
        assertEquals(1.0, min.electricalFrequency(), 1e-12);
        assertEquals(1.0, min.electricalPeriodSeconds(), 1e-12);
        assertEquals(1, min.electricalInterSystemOverSampling());
        assertEquals(1.0, min.thermalFrequency(), 1e-12);
        assertEquals(1.0, min.thermalPeriodSeconds(), 1e-12);

        ElnConfig.SimulationSettings max = ElnConfig.SimulationSettings.of(
                ElnConfig.MAX_ELECTRICAL_FREQUENCY,
                ElnConfig.MAX_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING,
                ElnConfig.MAX_THERMAL_FREQUENCY
        );
        assertEquals(400.0, max.electricalFrequency(), 1e-12);
        assertEquals(0.0025, max.electricalPeriodSeconds(), 1e-12);
        assertEquals(500, max.electricalInterSystemOverSampling());
        assertEquals(2000.0, max.thermalFrequency(), 1e-12);
        assertEquals(0.0005, max.thermalPeriodSeconds(), 1e-12);
    }

    @Test
    void extremeAndDegenerateInputsNeverProduceZeroNegativeOrNonFinitePeriods() {
        double[] badFrequencies = {
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY,
                0.0,
                -0.0,
                Double.MIN_VALUE,
                -Double.MIN_VALUE,
                -1.0,
                -1e9,
                0.999999,
                400.000001,
                2000.000001,
                Double.MAX_VALUE,
                -Double.MAX_VALUE
        };

        int[] badOverSampling = {
                Integer.MIN_VALUE,
                -1,
                0,
                501,
                Integer.MAX_VALUE
        };

        for (double f : badFrequencies) {
            for (int os : badOverSampling) {
                ElnConfig.SimulationSettings s = ElnConfig.SimulationSettings.of(f, os, f);
                assertTrue(Double.isFinite(s.electricalFrequency()));
                assertTrue(s.electricalFrequency() >= ElnConfig.MIN_ELECTRICAL_FREQUENCY);
                assertTrue(s.electricalFrequency() <= ElnConfig.MAX_ELECTRICAL_FREQUENCY);

                assertTrue(Double.isFinite(s.electricalPeriodSeconds()));
                assertTrue(s.electricalPeriodSeconds() > 0.0);

                assertTrue(Double.isFinite(s.thermalFrequency()));
                assertTrue(s.thermalFrequency() >= ElnConfig.MIN_THERMAL_FREQUENCY);
                assertTrue(s.thermalFrequency() <= ElnConfig.MAX_THERMAL_FREQUENCY);

                assertTrue(Double.isFinite(s.thermalPeriodSeconds()));
                assertTrue(s.thermalPeriodSeconds() > 0.0);

                assertTrue(s.electricalInterSystemOverSampling() >= ElnConfig.MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING);
                assertTrue(s.electricalInterSystemOverSampling() <= ElnConfig.MAX_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING);
            }
        }
    }

    @Test
    void negativeInfinityAndNegativeZeroFallBackOrClampSafely() {
        ElnConfig.SimulationSettings negInf = ElnConfig.SimulationSettings.of(
                Double.NEGATIVE_INFINITY, 0, Double.NEGATIVE_INFINITY
        );
        assertEquals(ElnConfig.DEFAULT_ELECTRICAL_FREQUENCY, negInf.electricalFrequency(), 1e-12);
        assertEquals(ElnConfig.MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING, negInf.electricalInterSystemOverSampling());
        assertEquals(ElnConfig.DEFAULT_THERMAL_FREQUENCY, negInf.thermalFrequency(), 1e-12);

        ElnConfig.SimulationSettings negZero = ElnConfig.SimulationSettings.of(-0.0, 1, -0.0);
        assertEquals(ElnConfig.MIN_ELECTRICAL_FREQUENCY, negZero.electricalFrequency(), 1e-12);
        assertEquals(ElnConfig.MIN_THERMAL_FREQUENCY, negZero.thermalFrequency(), 1e-12);
    }

    @Test
    void forgeSpecValueRangesAndDefaultsMatchConstants() {
        ForgeConfigSpec.ValueSpec elecSpec = ElnConfig.SPEC.getSpec().get("simulation.electricalFrequency");
        ForgeConfigSpec.ValueSpec overSpec = ElnConfig.SPEC.getSpec().get("simulation.electricalInterSystemOverSampling");
        ForgeConfigSpec.ValueSpec thermSpec = ElnConfig.SPEC.getSpec().get("simulation.thermalFrequency");

        assertNotNull(elecSpec);
        assertNotNull(overSpec);
        assertNotNull(thermSpec);

        assertEquals(20.0, (Double) elecSpec.getDefault(), 1e-12);
        assertEquals(50, overSpec.getDefault());
        assertEquals(400.0, (Double) thermSpec.getDefault(), 1e-12);

        assertTrue(elecSpec.test(1.0));
        assertTrue(elecSpec.test(400.0));
        assertFalse(elecSpec.test(0.99));
        assertFalse(elecSpec.test(400.01));
        assertFalse(elecSpec.test(Double.NaN));

        assertTrue(overSpec.test(1));
        assertTrue(overSpec.test(500));
        assertFalse(overSpec.test(0));
        assertFalse(overSpec.test(501));

        assertTrue(thermSpec.test(1.0));
        assertTrue(thermSpec.test(2000.0));
        assertFalse(thermSpec.test(0.99));
        assertFalse(thermSpec.test(2000.01));
        assertFalse(thermSpec.test(Double.NaN));
    }

    @Test
    void readsBoundCommentedConfigValuesAndHandlesCorrectionAndBadTypes() {
        CommentedConfig validConfig = CommentedConfig.inMemory();
        validConfig.set("simulation.electricalFrequency", 40.0);
        validConfig.set("simulation.electricalInterSystemOverSampling", 120);
        validConfig.set("simulation.thermalFrequency", 800.0);

        ElnConfig.SPEC.setConfig(validConfig);
        assertTrue(ElnConfig.SPEC.isLoaded());

        ElnConfig.SimulationSettings loaded = ElnConfig.getSimulationSettings();
        assertEquals(40.0, loaded.electricalFrequency(), 1e-12);
        assertEquals(0.025, loaded.electricalPeriodSeconds(), 1e-12);
        assertEquals(120, loaded.electricalInterSystemOverSampling());
        assertEquals(800.0, loaded.thermalFrequency(), 1e-12);
        assertEquals(0.00125, loaded.thermalPeriodSeconds(), 1e-12);

        // ForgeConfigSpec.correct clamps numeric out-of-range values to [min, max] and resets NaN to default.
        CommentedConfig invalidConfig = CommentedConfig.inMemory();
        invalidConfig.set("simulation.electricalFrequency", 9999.0);
        invalidConfig.set("simulation.electricalInterSystemOverSampling", -5);
        invalidConfig.set("simulation.thermalFrequency", Double.NaN);
        ElnConfig.SPEC.correct(invalidConfig);
        ElnConfig.SPEC.setConfig(invalidConfig);

        ElnConfig.SimulationSettings corrected = ElnConfig.getSimulationSettings();
        assertEquals(ElnConfig.MAX_ELECTRICAL_FREQUENCY, corrected.electricalFrequency(), 1e-12);
        assertEquals(ElnConfig.MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING, corrected.electricalInterSystemOverSampling());
        assertEquals(ElnConfig.DEFAULT_THERMAL_FREQUENCY, corrected.thermalFrequency(), 1e-12);

        // Wrong value type (String) in CommentedConfig is handled safely without throwing.
        CommentedConfig wrongType = CommentedConfig.inMemory();
        wrongType.set("simulation.electricalFrequency", "not-a-number");
        ElnConfig.SPEC.setConfig(wrongType);
        assertEquals(ElnConfig.SimulationSettings.defaults(), ElnConfig.getSimulationSettings());

        // Unloading config restores fallback to defaults.
        ElnConfig.SPEC.setConfig(null);
        assertFalse(ElnConfig.SPEC.isLoaded());
        assertEquals(ElnConfig.SimulationSettings.defaults(), ElnConfig.getSimulationSettings());
    }
}
