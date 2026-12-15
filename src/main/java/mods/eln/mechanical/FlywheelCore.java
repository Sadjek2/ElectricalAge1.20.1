package mods.eln.mechanical;

/**
 * Pure-Java 17 core logic for {@link FlywheelBlockEntity} ({@code mechanical/Flywheel.kt} in 1.7.10).
 * <p>
 * Provides high rotational inertia ({@value #DEFAULT_FLYWHEEL_MASS}) and computes
 * entity knockback velocity and contact damage when spinning above {@value #MIN_FLING_RADS} rad/s.
 */
public final class FlywheelCore {
    public static final double DEFAULT_FLYWHEEL_MASS = 50.0;
    public static final double MIN_FLING_RADS = 5.0;
    public static final double FLING_INTERVAL_SECONDS = 0.05;
    public static final double MAX_DAMAGE = 20.0;
    public static final int MAX_DAMAGE_CLAMP = 1000;

    private double massScale = 1.0;
    private double timerSeconds = 0.0;

    public FlywheelCore() {
        this(1.0);
    }

    public FlywheelCore(double massScale) {
        this.massScale = Double.isFinite(massScale) ? Math.max(0.1, massScale) : 1.0;
    }

    public double getShaftMass() {
        return DEFAULT_FLYWHEEL_MASS * massScale;
    }

    public double getMassScale() {
        return massScale;
    }

    public double getYTolerance() {
        return massScale > 1.0 ? 2.0 : 1.0;
    }

    public double getXzTolerance() {
        return massScale > 1.0 ? 1.5 : 0.5;
    }

    /**
     * Advances the fling check timer and returns {@code true} when a check should run.
     */
    public boolean tickTimer(double dtSeconds) {
        if (!Double.isFinite(dtSeconds) || dtSeconds <= 0.0) {
            return false;
        }
        timerSeconds += dtSeconds;
        if (timerSeconds >= FLING_INTERVAL_SECONDS) {
            timerSeconds = 0.0;
            return true;
        }
        return false;
    }

    public boolean shouldFling(double rads) {
        return rads >= MIN_FLING_RADS;
    }

    /**
     * Computes horizontal knockback magnitude in blocks/tick, linearly scaled from 0 to 1
     * over {@code [0, ShaftNetwork.ABSOLUTE_MAX_RADS]}.
     */
    public double computeFlingMagnitude(double rads) {
        if (!Double.isFinite(rads) || rads < MIN_FLING_RADS) {
            return 0.0;
        }
        double normalized = rads / ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED;
        return Math.max(0.0, Math.min(1.0, normalized));
    }

    /**
     * Computes integer contact damage from rotational speed, matching 1.7.10 {@code LinearFunction(5, 1, 250, 20)}.
     */
    public int computeFlingDamage(double rads) {
        if (!Double.isFinite(rads) || rads < MIN_FLING_RADS) {
            return 0;
        }
        double t = (rads - MIN_FLING_RADS) / (ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED - MIN_FLING_RADS);
        double raw = 1.0 + t * (MAX_DAMAGE - 1.0);
        return Math.max(0, Math.min(MAX_DAMAGE_CLAMP, (int) raw));
    }
}
