package mods.eln.redstoneio;

import mods.eln.sim.ThermalLoadInitializer;

/**
 * Shared electrical and conversion constants for Redstone-to-Voltage and Voltage-to-Redstone converters,
 * ported 1:1 from ElectricalAge 1.7.10 ({@code Eln.SVU}, {@code signalCableDescriptor}).
 */
public final class RedstoneIoConstants {
    public static final double SVU = 5.0;
    public static final double SIGNAL_POWER = 0.5;
    public static final double SIGNAL_DROP_FACTOR = 0.002;
    public static final double SIGNAL_SERIES_RESISTANCE =
            ThermalLoadInitializer.cableSeriesResistance(SIGNAL_POWER, SVU, SIGNAL_DROP_FACTOR);

    public static final int REDSTONE_MIN = 0;
    public static final int REDSTONE_MAX = 15;
    public static final double OUTPUT_REFRESH_INTERVAL_SECONDS = 0.2;

    private RedstoneIoConstants() {
    }

    public static int clampRedstone(int level) {
        return Math.max(REDSTONE_MIN, Math.min(REDSTONE_MAX, level));
    }

    public static double redstoneToVoltage(int level) {
        return (clampRedstone(level) / (double) REDSTONE_MAX) * SVU;
    }

    public static int voltageToRedstone(double voltage) {
        if (!Double.isFinite(voltage)) {
            return REDSTONE_MIN;
        }
        int level = (int) Math.floor((voltage * REDSTONE_MAX) / SVU + 0.5);
        return clampRedstone(level);
    }
}
