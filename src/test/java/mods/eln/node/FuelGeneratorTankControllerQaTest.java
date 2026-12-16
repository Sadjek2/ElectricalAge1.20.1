package mods.eln.node;

import mods.eln.sim.FuelGeneratorLogic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent QA verification tests for Issue #20 (FuelGenerator fluid tank controller).
 */
class FuelGeneratorTankControllerQaTest {
    private static final double EPS = 1e-6;

    @Test
    void enforcesGasolineCategoryWhitelistAndRejectsAllOtherCategoriesAndInvalidIds() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);

        String[] accepted = {
                "eln:methanol",
                "eln:biofuel",
                "eln:bioethanol",
                "eln:lpg",
                "eln:naphtha",
                "eln:fuel",
                "eln:rocket_fuel",
                "mod:flowing_gasoline"
        };
        for (String id : accepted) {
            assertTrue(controller.isFluidValid(id), "Expected GASOLINE-category fluid to be valid: " + id);
        }

        String[] rejected = {
                null,
                "",
                "   ",
                "minecraft:lava",
                "minecraft:water",
                "minecraft:milk",
                "eln:diesel",
                "eln:biodiesel",
                "eln:oil",
                "eln:creosote",
                "eln:gas",
                "eln:hydrogen",
                "eln:naturalgas",
                "eln:syngas",
                "eln:steam",
                "eln:hotsteam",
                "eln:spentsteam"
        };
        for (String id : rejected) {
            assertFalse(controller.isFluidValid(id), "Expected non-GASOLINE/invalid fluid to be rejected: " + id);
            assertEquals(0, controller.fill(id, 1000, false), "Expected fill=0 for rejected fluid: " + id);
        }
    }

    @Test
    void simulateFillDoesNotMutateTankOrLogicState() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);

        assertEquals(1000, controller.fill("eln:gasoline", 1000, true));
        assertEquals(0, controller.getTank().getAmountMb());
        assertNull(controller.getTank().getFluidId());
        assertEquals(0.0, controller.getLogic().getTankLevel(), EPS);
        assertFalse(controller.toggle(), "Simulated fill must not allow starting generator");

        assertEquals(1200, controller.fill("eln:gasoline", 1200, false));
        assertEquals(800, controller.fill("eln:gasoline", 1500, true));
        assertEquals(1200, controller.getTank().getAmountMb());
        assertEquals(0.6, controller.getLogic().getTankLevel(), EPS);
    }

    @Test
    void conservesFractionalMillibucketsAcrossManySmallTicks() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        assertEquals(100, controller.fill("eln:gasoline", 100, false));
        assertTrue(controller.toggle());

        // At nominal 1200W, consumption is 2000 mB / 1200 s = 5/3 mB/s -> 1/12 mB per 0.05s tick.
        // 600 ticks = 30s -> exactly 50.0 mB consumed, leaving 50.0 mB.
        for (int i = 0; i < 600; i++) {
            controller.tick(0.05, 1200.0, 50.0);
        }

        assertTrue(controller.getLogic().isRunning());
        double remainingMb = controller.getTank().getAmountMb() + controller.getTank().getFixupMb();
        assertEquals(50.0, remainingMb, 1e-4);
        assertEquals(50.0 / 2000.0, controller.getLogic().getTankLevel(), 1e-6);

        // MV_200V tier at nominal 6000W, 200V has identical 1200s tank duration.
        FuelGeneratorTankController mv = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.MV_200V);
        assertEquals(100, mv.fill("eln:gasoline", 100, false));
        assertTrue(mv.toggle());
        for (int i = 0; i < 600; i++) {
            mv.tick(0.05, 6000.0, 200.0);
        }
        assertTrue(mv.getLogic().isRunning());
        assertEquals(50.0, mv.getTank().getAmountMb() + mv.getTank().getFixupMb(), 1e-4);
    }

    @Test
    void handlesZeroNegativeAndNanInputsSafely() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        assertEquals(0, controller.fill("eln:gasoline", 0, false));
        assertEquals(0, controller.fill("eln:gasoline", -500, false));
        assertEquals(0, controller.getTank().getAmountMb());

        controller.restoreFromNbtState("eln:gasoline", -10, Double.NaN, Double.NaN);
        assertEquals(0, controller.getTank().getAmountMb());
        assertEquals(0.0, controller.getTank().getFixupMb(), EPS);
        assertEquals(0.0, controller.getLogic().getTankLevel(), EPS);

        assertEquals(500, controller.fill("eln:gasoline", 500, false));
        assertTrue(controller.toggle());

        controller.tick(0.0, 1200.0, 50.0);
        assertEquals(500, controller.getTank().getAmountMb());
        assertEquals(0.25, controller.getLogic().getTankLevel(), EPS);

        controller.tick(-0.05, 1200.0, 50.0);
        assertEquals(500, controller.getTank().getAmountMb());
        assertEquals(0.25, controller.getLogic().getTankLevel(), EPS);

        controller.tick(Double.NaN, 1200.0, 50.0);
        assertTrue(Double.isFinite(controller.getLogic().getTankLevel()));
        assertEquals(500, controller.getTank().getAmountMb());
        assertEquals(0.25, controller.getLogic().getTankLevel(), EPS);
    }

    @Test
    void preservesRunningStateOnNbtRestoreOnlyWhenFuelIsPositive() {
        FuelGeneratorTankController empty = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        empty.restoreFromNbtState("eln:gasoline", 0, 0.5, 0.0);
        empty.getLogic().setRunning(true);
        assertFalse(empty.getLogic().isRunning());
        assertEquals(0.0, empty.getLogic().getTankLevel(), EPS);

        FuelGeneratorTankController withFuel = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        withFuel.restoreFromNbtState("eln:gasoline", 500, 0.25, 0.0);
        withFuel.getLogic().setRunning(true);
        assertTrue(withFuel.getLogic().isRunning());
        assertEquals(500.25 / 2000.0, withFuel.getLogic().getTankLevel(), EPS);

        FuelGeneratorTankController legacy = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.MV_200V);
        legacy.restoreFromNbtState(null, 0, 0.0, 0.25);
        legacy.getLogic().setRunning(true);
        assertTrue(legacy.getLogic().isRunning());
        assertEquals(500, legacy.getTank().getAmountMb());
        assertEquals(FuelGeneratorTankController.DEFAULT_MIGRATION_FLUID, legacy.getTank().getFluidId());

        FuelGeneratorTankController clamped = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        clamped.restoreFromNbtState("eln:gasoline", 5000, 0.0, 0.0);
        assertEquals(FuelGeneratorTankController.TANK_CAPACITY_MB, clamped.getTank().getAmountMb());
        assertEquals(1.0, clamped.getLogic().getTankLevel(), EPS);
    }

    @Test
    void allowsDifferentGasolineFuelAfterCompleteDepletion() {
        FuelGeneratorTankController controller = new FuelGeneratorTankController(FuelGeneratorLogic.Tier.LV_50V);
        assertEquals(5, controller.fill("eln:gasoline", 5, false));
        assertTrue(controller.toggle());

        for (int i = 0; i < 200 && controller.getLogic().isRunning(); i++) {
            controller.tick(0.05, 1200.0, 50.0);
        }

        assertFalse(controller.getLogic().isRunning());
        assertEquals(0, controller.getTank().getAmountMb());
        assertNull(controller.getTank().getFluidId());

        assertEquals(1000, controller.fill("eln:kerosene", 1000, false));
        assertEquals("eln:kerosene", controller.getTank().getFluidId());
        assertTrue(controller.toggle());
        assertTrue(controller.getLogic().isRunning());
    }
}
