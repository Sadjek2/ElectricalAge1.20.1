package mods.eln.sensors;

import mods.eln.sim.ThermalLoadInitializer;

/**
 * Shared signal-scaling and electrical constants for ELN 1.20.1 sensors,
 * matching 1.7.10 {@code Eln.SVU = 5.0 V} and signal cable series resistance.
 */
public final class SensorScaling {
    public static final double SVU = 5.0;
    public static final double SIGNAL_POWER_W = 0.5;
    public static final double SIGNAL_DROP_FACTOR = 0.002;
    public static final double SIGNAL_SERIES_RESISTANCE =
            ThermalLoadInitializer.cableSeriesResistance(SIGNAL_POWER_W, SVU, SIGNAL_DROP_FACTOR);

    public static final double SHUNT_SERIES_RESISTANCE = 0.002;
    public static final double MIN_SPAN = 1e-4;

    private SensorScaling() {
    }

    /**
     * Ensures {@code high} is distinct from {@code low} to prevent division by zero.
     */
    public static double sanitizeHigh(double low, double high) {
        if (!Double.isFinite(low) || !Double.isFinite(high)) {
            return SVU;
        }
        if (Math.abs(high - low) < 1e-6) {
            return low + MIN_SPAN;
        }
        return high;
    }

    /**
     * Maps {@code physicalValue} linearly from {@code [low, high]} to {@code [0, SVU]} (0..5 V),
     * clamped to {@code [0.0, SVU]}. Supports inverted ranges ({@code high < low}).
     */
    public static double scaleToSignalVoltage(double physicalValue, double low, double high) {
        if (!Double.isFinite(physicalValue) || !Double.isFinite(low) || !Double.isFinite(high)) {
            return 0.0;
        }
        double safeHigh = sanitizeHigh(low, high);
        double u = (physicalValue - low) / (safeHigh - low) * SVU;
        if (!Double.isFinite(u)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(SVU, u));
    }
}
