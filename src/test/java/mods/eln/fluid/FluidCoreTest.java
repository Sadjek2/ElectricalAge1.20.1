package mods.eln.fluid;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FluidCoreTest {

    @Test
    void fuelRegistryLooksUpNormalizedNamesAndCategories() {
        assertTrue(FuelRegistry.isKnownFuel("gasoline"));
        assertTrue(FuelRegistry.isKnownFuel("eln:gasoline"));
        assertTrue(FuelRegistry.isKnownFuel("eln:flowing_diesel"));
        assertFalse(FuelRegistry.isKnownFuel("minecraft:water"));

        double gasolineJ = FuelRegistry.heatEnergyPerMilliBucket("eln:gasoline");
        assertEquals(32_200_000.0 * FuelRegistry.DEFAULT_HEAT_VALUE_FACTOR, gasolineJ, 1e-6);

        double steamJ = FuelRegistry.heatEnergyPerMilliBucket("steam");
        assertEquals(2.257, steamJ, 1e-6);

        assertTrue(FuelRegistry.getFuelNames(FuelRegistry.FuelCategory.GASOLINE).contains("gasoline"));
        assertTrue(FuelRegistry.getFuelNames(FuelRegistry.FuelCategory.DIESEL).contains("diesel"));
        assertTrue(FuelRegistry.getFuelNames(FuelRegistry.FuelCategory.STEAM).contains("steam"));
    }

    @Test
    void preciseFluidTankConservesFractionalMbAndEnergy() {
        PreciseFluidTank tank = new PreciseFluidTank(1000, Set.of("eln:gasoline"));
        assertEquals(0, tank.fill("minecraft:lava", 500, false));
        assertEquals(10, tank.fill("eln:gasoline", 10, false));
        assertEquals(10, tank.getAmountMb());

        // Drain 0.25 mB four times -> exactly 1 mB drained from tank
        for (int i = 0; i < 4; i++) {
            assertEquals(0.25, tank.drainPrecise(0.25), 1e-9);
        }
        assertEquals(9, tank.getAmountMb());
        assertEquals(0.0, tank.getFixupMb(), 1e-9);

        double energyPerMb = FuelRegistry.heatEnergyPerMilliBucket("gasoline");
        double drainedEnergy = tank.drainEnergy(energyPerMb * 2.5);
        assertEquals(energyPerMb * 2.5, drainedEnergy, 1e-6);
        assertEquals(6, tank.getAmountMb()); // 9 - ceil(2.5) = 6, with 0.5 fixup remaining
        assertEquals(0.5, tank.getFixupMb(), 1e-9);
    }

    @Test
    void fluidPipeCoreEqualizesAndCapsTransfer() {
        FluidPipeCore pipe = new FluidPipeCore();
        pipe.getBuffer().fill("eln:cold_water", 500, false);

        // Pipe-to-pipe equalization: (500 - 100) / 2 = 200, capped at 100
        assertEquals(100, pipe.computeEqualizePushMb(100, 1000, true));
        // Pipe-to-pipe when nearly equal (diff <= 1) -> 0
        assertEquals(0, pipe.computeEqualizePushMb(499, 1000, true));
        // Pipe-to-tank: pushes up to MAX_TRANSFER_MB_PER_TICK
        assertEquals(100, pipe.computeEqualizePushMb(0, 16_000, false));
        // Full neighbor -> 0
        assertEquals(0, pipe.computeEqualizePushMb(16_000, 16_000, false));
    }
}
