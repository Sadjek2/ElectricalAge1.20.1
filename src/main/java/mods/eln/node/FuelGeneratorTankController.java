package mods.eln.node;

import mods.eln.fluid.FuelRegistry;
import mods.eln.fluid.PreciseFluidTank;
import mods.eln.sim.FuelGeneratorLogic;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;

/**
 * Pure-Java 17 bridge between {@link FuelGeneratorLogic} and {@link PreciseFluidTank}.
 * <p>
 * Restricts fuel to {@link FuelRegistry.FuelCategory#GASOLINE} (2,000 mB = 2 buckets capacity)
 * and synchronizes fractional mB consumption without modifying {@code mods.eln.sim}.
 */
public final class FuelGeneratorTankController {
    public static final int TANK_CAPACITY_MB = FuelGeneratorLogic.TANK_CAPACITY_IN_BUCKETS * 1000;
    public static final String DEFAULT_MIGRATION_FLUID = "eln:gasoline";

    private final FuelGeneratorLogic logic;
    private final PreciseFluidTank tank;

    public FuelGeneratorTankController(FuelGeneratorLogic.Tier tier) {
        this.logic = new FuelGeneratorLogic(tier);
        this.tank = new PreciseFluidTank(
                TANK_CAPACITY_MB,
                new LinkedHashSet<>(FuelRegistry.getFuelNames(FuelRegistry.FuelCategory.GASOLINE))
        );
    }

    public FuelGeneratorLogic getLogic() {
        return logic;
    }

    public PreciseFluidTank getTank() {
        return tank;
    }

    public boolean isFluidValid(@Nullable String fluidId) {
        return tank.isFluidValid(fluidId);
    }

    public int fill(@Nullable String fluidId, int maxFillMb, boolean simulate) {
        int filled = tank.fill(fluidId, maxFillMb, simulate);
        if (!simulate && filled > 0) {
            syncLogicFromTank();
        }
        return filled;
    }

    public void syncLogicFromTank() {
        double level = (tank.getAmountMb() + tank.getFixupMb()) / (double) tank.getCapacityMb();
        logic.setTankLevel(level);
    }

    public void tick(double dtSeconds, double effectivePowerWatts, double measuredVoltageVolts) {
        syncLogicFromTank();
        double prevLevel = logic.getTankLevel();
        logic.tick(dtSeconds, effectivePowerWatts, measuredVoltageVolts);
        double consumedFraction = Math.max(0.0, prevLevel - logic.getTankLevel());
        if (consumedFraction > 0.0) {
            tank.drainPrecise(consumedFraction * tank.getCapacityMb());
        }
        syncLogicFromTank();
        if (tank.getAmountMb() <= 0 && tank.getFixupMb() <= 1e-9) {
            logic.setTankLevel(0.0);
            logic.setRunning(false);
        }
    }

    public boolean toggle() {
        syncLogicFromTank();
        return logic.toggle();
    }

    public void restoreFromNbtState(
            @Nullable String fluidId,
            int amountMb,
            double fixupMb,
            double legacyTankLevel
    ) {
        if (fluidId != null && !fluidId.isBlank() && amountMb > 0) {
            tank.setState(fluidId, amountMb, fixupMb);
        } else if (legacyTankLevel > 0.0) {
            int migratedMb = (int) Math.round(Math.max(0.0, Math.min(1.0, legacyTankLevel)) * tank.getCapacityMb());
            if (migratedMb > 0) {
                tank.setState(DEFAULT_MIGRATION_FLUID, migratedMb, 0.0);
            } else {
                tank.setState(null, 0, 0.0);
            }
        } else {
            tank.setState(null, 0, 0.0);
        }
        syncLogicFromTank();
    }
}
