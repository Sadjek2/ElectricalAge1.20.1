package mods.eln.entity;

/**
 * Pure-Java 17 core logic for {@link ReplicatorEntity} ({@code entity/ReplicatorEntity.kt} in 1.7.10).
 * <p>
 * Tracks hunger, starvation, regeneration, cannibalism threshold, and energy-driven duplication.
 */
public class ReplicatorCore {
    public static final double HUNGER_TIME_S = 10.0 * 60.0;
    public static final double HUNGER_TO_ENERGY = 10.0 * HUNGER_TIME_S;
    public static final double ENERGY_TO_DUPLICATE = 10_000.0;
    public static final double HUNGER_TO_DUPLICATE = -ENERGY_TO_DUPLICATE / HUNGER_TO_ENERGY;
    public static final double HUNGER_TO_CANNIBAL = 0.6;
    public static final double CANNIBAL_TRANSFER = 0.4;

    private double hunger;

    public ReplicatorCore() {
        this(0.0);
    }

    public ReplicatorCore(double initialHunger) {
        this.hunger = Double.isFinite(initialHunger) ? initialHunger : 0.0;
    }

    public double getHunger() {
        return hunger;
    }

    public void setHunger(double hunger) {
        if (Double.isFinite(hunger)) {
            this.hunger = hunger;
        }
    }

    /**
     * Advances hunger by {@code dtSeconds}.
     */
    public void tickHunger(double dtSeconds) {
        if (Double.isFinite(dtSeconds) && dtSeconds > 0.0) {
            hunger += dtSeconds / HUNGER_TIME_S;
        }
    }

    public boolean isStarving() {
        return hunger > 1.0;
    }

    public boolean canHeal() {
        return hunger < 0.5;
    }

    public boolean canCannibalize() {
        return hunger >= HUNGER_TO_CANNIBAL;
    }

    public boolean shouldDuplicate() {
        return hunger < HUNGER_TO_DUPLICATE;
    }

    public void consumeEnergy(double joules) {
        if (Double.isFinite(joules) && joules > 0.0) {
            hunger -= joules / HUNGER_TO_ENERGY;
        }
    }

    public void onDuplicateReset() {
        hunger += ENERGY_TO_DUPLICATE / HUNGER_TO_ENERGY;
    }

    public void onCannibalAttack(ReplicatorCore victim) {
        this.hunger -= CANNIBAL_TRANSFER;
        if (victim != null) {
            victim.hunger += CANNIBAL_TRANSFER;
        }
    }
}
