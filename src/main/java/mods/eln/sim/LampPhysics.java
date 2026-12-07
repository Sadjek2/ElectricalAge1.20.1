package mods.eln.sim;

/**
 * Pure-Java 17 port of ElectricalAge 1.7.10 incandescent lamp brightness and aging physics
 * ({@code LampDescriptor.kt} and {@code LampSocketProcess.kt}).
 */
public final class LampPhysics {
    public static final double DEFAULT_NOMINAL_VOLTAGE = 50.0;
    public static final double DEFAULT_NOMINAL_POWER = 100.0;
    /** 16 real hours nominal life at rated voltage (in seconds). */
    public static final double DEFAULT_NOMINAL_LIFE_SECONDS = 16.0 * 3600.0;

    private LampPhysics() {
    }

    /**
     * Computes Minecraft light level (0..15) for an incandescent lamp from applied voltage.
     * Matches 1.7.10 {@code LampSocketProcess}: {@code minimalU = 0.5 * nominalU},
     * linear ramp from {@code minimalU} to {@code nominalU}.
     */
    public static int computeLightLevel(double voltage, double nominalVoltage) {
        double absV = Math.abs(voltage);
        double minimalU = nominalVoltage * 0.5;
        if (absV < minimalU || nominalVoltage <= minimalU) {
            return 0;
        }
        double lightDouble = 15.0 * ((absV - minimalU) / (nominalVoltage - minimalU));
        int level = (int) lightDouble;
        return Math.max(0, Math.min(15, level));
    }

    /**
     * Exact port of 1.7.10 {@code lampAgeFactor(voltage)} polynomial from {@code LampSocketProcess.kt}.
     * At 50V nominal, factor is ~9.44; above nominal voltage, cubic term accelerates aging rapidly.
     */
    public static double ageFactor(double voltage) {
        double v = Math.abs(voltage);
        double factor = 0.000008 * v * v * v - 0.003225 * v * v + 0.33 * v;
        return Math.max(0.0, factor);
    }

    /**
     * Advances remaining normalized lamp life in {@code [0.0, 1.0]}.
     * At severe overvoltage ({@code > 1.35 * nominalVoltage}), filament degrades rapidly and burns out.
     */
    public static double stepLife(
            double currentLife,
            double voltage,
            double nominalVoltage,
            double nominalLifeSeconds,
            double dtSeconds
    ) {
        if (currentLife <= 0.0 || dtSeconds <= 0.0) {
            return 0.0;
        }
        double absV = Math.abs(voltage);
        if (absV < nominalVoltage * 0.1) {
            return currentLife;
        }

        double nominalFactor = Math.max(1e-6, ageFactor(nominalVoltage));
        double currentFactor = ageFactor(absV);
        double relativeRate = currentFactor / nominalFactor;

        // Overvoltage filament burnout acceleration (matches rapid bulb failure when overvolted)
        if (absV > nominalVoltage * 1.35) {
            double excessRatio = absV / nominalVoltage;
            relativeRate *= Math.pow(excessRatio, 12.0);
        }

        double next = currentLife - (relativeRate * dtSeconds / Math.max(1.0, nominalLifeSeconds));
        return Math.max(0.0, next);
    }
}
