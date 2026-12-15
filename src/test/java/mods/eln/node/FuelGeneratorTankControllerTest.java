package mods.eln.node;

import mods.eln.sim.FuelGeneratorLogic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FuelGeneratorTankControllerTest {
    private static final double EPS = 1e-6;

    @Test
    void acceptsGasolineCategoryFluidsAndRejectsOthers() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);

        assertFalse(controller.isFluidValid("minecraft:lava"));
        assertFalse(controller.isFluidValid("minecraft:water"));
        assertFalse(controller.isFluidValid("eln:diesel"));
        assertFalse(controller.isFluidValid("eln:steam"));
        assertEquals(0, controller.fill("minecraft:lava", 1000, false));
        assertEquals(0, controller.fill("eln:diesel", 1000, false));

        assertTrue(controller.isFluidValid("eln:gasoline"));
        assertTrue(controller.isFluidValid("mod:ethanol"));
        assertTrue(controller.isFluidValid("mod:kerosene"));

        assertEquals(1000, controller.fill("eln:gasoline", 1000, false));
        assertEquals(0.5, controller.getLogic().getTankLevel(), EPS);

        // Cannot mix different gasoline-category fluids while tank is non-empty
        assertEquals(0, controller.fill("mod:ethanol", 500, false));

        // Second bucket fills to 2000 mB max
        assertEquals(1000, controller.fill("eln:gasoline", 1500, false));
        assertEquals(2000, controller.getTank().getAmountMb());
        assertEquals(1.0, controller.getLogic().getTankLevel(), EPS);
    }

    @Test
    void tickConsumesFluidPreciselyAndStopsWhenEmpty() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        controller.fill("eln:gasoline", 10, false);
        assertTrue(controller.toggle());
        assertTrue(controller.getLogic().isRunning());

        // Nominal load consumes 1200W / (1200s * 1200W) = 1/1200 of tank per second -> 2000/1200 = 1.6667 mB/s
        for (int i = 0; i < 200 && controller.getLogic().isRunning(); i++) {
            controller.tick(0.05, 1200.0, 50.0);
        }

        assertFalse(controller.getLogic().isRunning());
        assertEquals(0, controller.getTank().getAmountMb());
        assertEquals(0.0, controller.getLogic().getTankLevel(), EPS);
        assertNull(controller.getTank().getFluidId());
    }

    @Test
    void restoresModernAndLegacyNbtStates() {
        FuelGeneratorTankController modern = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.MV_200V);
        modern.restoreFromNbtState("eln:gasoline", 1500, 0.25, 0.75);
        assertEquals("eln:gasoline", modern.getTank().getFluidId());
        assertEquals(1500, modern.getTank().getAmountMb());
        assertEquals(0.25, modern.getTank().getFixupMb(), EPS);
        assertEquals(1500.25 / 2000.0, modern.getLogic().getTankLevel(), EPS);

        FuelGeneratorTankController legacy = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        legacy.restoreFromNbtState(null, 0, 0.0, 0.5);
        assertEquals(FuelGeneratorTankController.DEFAULT_MIGRATION_FLUID, legacy.getTank().getFluidId());
        assertEquals(1000, legacy.getTank().getAmountMb());
        assertEquals(0.5, legacy.getLogic().getTankLevel(), EPS);
    }
}
