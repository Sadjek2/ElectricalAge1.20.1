package mods.eln.mechanical;

/**
 * Pure-Java 17 core logic for {@link RollingShaftMachineBlockEntity}
 * ({@code mechanical/RollingShaftMachine.kt} in 1.7.10).
 * <p>
 * Draws rotational energy directly from a {@link ShaftNetwork} (up to {@value #MAXIMUM_RATE_W} W)
 * to process plate-rolling recipes without requiring electrical power.
 */
public class RollingShaftMachineCore {
    public static final double MAXIMUM_RATE_W = 4000.0;

    private double progressJ = 0.0;
    private double targetEnergyJ = 0.0;
    private double lastPowerW = 0.0;
    private boolean active = false;

    /**
     * Advances processing by {@code dtSeconds}, drawing energy from {@code shaft}.
     *
     * @return {@code true} if the current item completed processing on this step.
     */
    public boolean step(double dtSeconds, ShaftNetwork shaft, boolean canProcess, double recipeEnergyJ) {
        if (!canProcess || recipeEnergyJ <= 0.0 || shaft == null || dtSeconds <= 0.0) {
            this.progressJ = 0.0;
            this.targetEnergyJ = 0.0;
            this.lastPowerW = 0.0;
            this.active = false;
            return false;
        }

        this.targetEnergyJ = recipeEnergyJ;
        double maxStepEnergy = MAXIMUM_RATE_W * dtSeconds;
        double availableEnergy = Math.max(0.0, shaft.getEnergy());
        double neededEnergy = Math.max(0.0, recipeEnergyJ - progressJ);
        double drawn = Math.min(maxStepEnergy, Math.min(availableEnergy, neededEnergy));

        if (drawn > 0.0) {
            shaft.setEnergy(Math.max(0.0, shaft.getEnergy() - drawn));
            this.progressJ += drawn;
            this.lastPowerW = drawn / dtSeconds;
            this.active = true;
        } else {
            this.lastPowerW = 0.0;
            this.active = false;
        }

        if (this.progressJ >= recipeEnergyJ - 1e-6) {
            this.progressJ = 0.0;
            return true;
        }
        return false;
    }

    public double getProgressJ() {
        return progressJ;
    }

    public void setProgressJ(double progressJ) {
        this.progressJ = Math.max(0.0, progressJ);
    }

    public double getTargetEnergyJ() {
        return targetEnergyJ;
    }

    public void setTargetEnergyJ(double targetEnergyJ) {
        this.targetEnergyJ = Math.max(0.0, targetEnergyJ);
    }

    public double getProgressNormalized() {
        if (targetEnergyJ <= 0.0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, progressJ / targetEnergyJ));
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public boolean isActive() {
        return active;
    }
}
