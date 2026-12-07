package mods.eln.sim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FuelGeneratorLogicTest {
    private static final double EPS = 1e-6;

    @Test
    void efficiencyCurveMatchesOriginalLookupTable() {
        assertEquals(1.375, FuelGeneratorLogic.efficiencyFactorVsLoadFactor(0.05), EPS);
        assertEquals(1.125, FuelGeneratorLogic.efficiencyFactorVsLoadFactor(0.15), EPS);
        assertEquals(1.000, FuelGeneratorLogic.efficiencyFactorVsLoadFactor(0.80), EPS);
        assertEquals(1.050, FuelGeneratorLogic.efficiencyFactorVsLoadFactor(1.15), EPS);
        assertEquals(1.500, FuelGeneratorLogic.efficiencyFactorVsLoadFactor(1.45), EPS);
    }

    @Test
    void cannotStartWithoutFuelAndRefuelsWithTwoBuckets() {
        FuelGeneratorLogic gen = new FuelGeneratorLogic(FuelGeneratorLogic.Tier.LV_50V);
        assertFalse(gen.toggle());
        assertFalse(gen.isRunning());

        assertTrue(gen.tryAddFuelBucket());
        assertEquals(0.5, gen.getTankLevel(), EPS);
        assertTrue(gen.tryAddFuelBucket());
        assertEquals(1.0, gen.getTankLevel(), EPS);
        assertFalse(gen.tryAddFuelBucket());

        assertTrue(gen.toggle());
        assertTrue(gen.isRunning());
        assertEquals(50.0, gen.getOutputVoltage(), EPS);
    }

    @Test
    void consumesIdleFuelAndStopsWhenEmpty() {
        FuelGeneratorLogic gen = new FuelGeneratorLogic(FuelGeneratorLogic.Tier.LV_50V);
        gen.setTankLevel(0.01);
        gen.toggle();

        for (int i = 0; i < 2000 && gen.isRunning(); i++) {
            gen.tick(0.05, 0.0, 50.0);
        }

        assertFalse(gen.isRunning());
        assertEquals(0.0, gen.getTankLevel(), EPS);
        assertFalse(gen.wasTrippedByOverload());
    }

    @Test
    void tripsOnVoltageSagAfterGracePeriod() {
        FuelGeneratorLogic gen = new FuelGeneratorLogic(FuelGeneratorLogic.Tier.LV_50V);
        gen.setTankLevel(1.0);
        gen.toggle();

        // During 1.0s grace period, low voltage should NOT trip the generator
        for (int i = 0; i < 15; i++) {
            gen.tick(0.05, 1200.0, 10.0);
            assertTrue(gen.isRunning());
        }

        // After grace period expires, voltage below 0.5 * 62.5 = 31.25V trips the generator
        for (int i = 0; i < 10; i++) {
            gen.tick(0.05, 1200.0, 10.0);
        }
        assertFalse(gen.isRunning());
        assertTrue(gen.wasTrippedByOverload());
    }
}
