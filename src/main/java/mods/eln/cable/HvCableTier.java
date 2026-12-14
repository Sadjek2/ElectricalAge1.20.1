package mods.eln.cable;

import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;

/**
 * Physical and visual tier specification for high-voltage cables
 * ({@code 200V}, {@code 800V}, {@code 3200V}).
 * <p>
 * Parameters are computed directly from ElectricalAge 1.7.10
 * {@code ElectricalCableDescriptor.setPhysicalConstantLikeNormalCable(...)}
 * formulas in SI units without any Minecraft/Forge dependencies.
 */
public enum HvCableTier {
    MV_200V(
            "hv_cable_200v",
            200.0,
            4000.0,
            0.10 / 20.0,
            30.0,
            0x2878E0
    ),
    HV_800V(
            "hv_cable_800v",
            800.0,
            16000.0,
            0.025 * 5.0 / 4.0 / 20.0,
            40.0,
            0xE5A020
    ),
    VHV_3200V(
            "hv_cable_3200v",
            3200.0,
            64000.0,
            0.025 * 5.0 / 4.0 / 20.0 / 8.0,
            40.0,
            0xD83030
    );

    public static final double OVER_VOLTAGE_FACTOR = 1.3;
    public static final double OVER_POWER_FACTOR = 1.2;
    public static final double THERMAL_WARM_LIMIT_REL_C = 130.0;
    public static final double THERMAL_COOL_LIMIT_REL_C = -100.0;
    public static final double THERMAL_HEATING_TIME_S = 30.0;
    public static final double THERMAL_CONDUCTIVITY_TAU_S = 0.5;
    public static final double THERMAL_SPIKE_LIMIT_FACTOR = 20.0;

    private final String registryName;
    private final double nominalVoltage;
    private final double nominalPower;
    private final double nominalPowerDropFactor;
    private final double maximalVoltage;
    private final double maximalPower;
    private final double maximalCurrent;
    private final double overVoltageStartPowerLost;
    private final double seriesResistanceOhm;
    private final double thermalCapacity;
    private final double thermalRp;
    private final double thermalRs;
    private final double thermalSelfHeatingRateLimit;
    private final double dielectricBreakOhm;
    private final int tintColorRgb;

    HvCableTier(
            String registryName,
            double nominalVoltage,
            double nominalPower,
            double nominalPowerDropFactor,
            double overVoltageStartPowerLost,
            int tintColorRgb
    ) {
        this.registryName = registryName;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.nominalPowerDropFactor = nominalPowerDropFactor;
        this.maximalVoltage = nominalVoltage * OVER_VOLTAGE_FACTOR;
        this.maximalPower = nominalPower * OVER_POWER_FACTOR;
        this.overVoltageStartPowerLost = overVoltageStartPowerLost;
        this.tintColorRgb = tintColorRgb;

        double nominalCurrent = nominalPower / nominalVoltage;
        this.seriesResistanceOhm =
                (nominalPower * nominalPowerDropFactor) / (nominalCurrent * nominalCurrent * 2.0);

        this.maximalCurrent = maximalPower / nominalVoltage;
        double maximalPowerDissipated = maximalCurrent * maximalCurrent * seriesResistanceOhm * 2.0;

        this.thermalCapacity = maximalPowerDissipated * THERMAL_HEATING_TIME_S / THERMAL_WARM_LIMIT_REL_C;
        this.thermalRp = THERMAL_WARM_LIMIT_REL_C / maximalPowerDissipated;
        this.thermalRs = THERMAL_CONDUCTIVITY_TAU_S / thermalCapacity / 2.0;
        this.thermalSelfHeatingRateLimit =
                (THERMAL_WARM_LIMIT_REL_C / THERMAL_HEATING_TIME_S) * THERMAL_SPIKE_LIMIT_FACTOR;
        this.dielectricBreakOhm =
                (maximalVoltage * maximalVoltage) / overVoltageStartPowerLost;
    }

    public String registryName() {
        return registryName;
    }

    public double nominalVoltage() {
        return nominalVoltage;
    }

    public double nominalPower() {
        return nominalPower;
    }

    public double nominalPowerDropFactor() {
        return nominalPowerDropFactor;
    }

    public double maximalVoltage() {
        return maximalVoltage;
    }

    public double maximalPower() {
        return maximalPower;
    }

    public double maximalCurrent() {
        return maximalCurrent;
    }

    public double overVoltageStartPowerLost() {
        return overVoltageStartPowerLost;
    }

    public double seriesResistanceOhm() {
        return seriesResistanceOhm;
    }

    public double thermalCapacity() {
        return thermalCapacity;
    }

    public double thermalRp() {
        return thermalRp;
    }

    public double thermalRs() {
        return thermalRs;
    }

    public double thermalWarmLimitRelC() {
        return THERMAL_WARM_LIMIT_REL_C;
    }

    public double thermalCoolLimitRelC() {
        return THERMAL_COOL_LIMIT_REL_C;
    }

    public double thermalWarmLimitAbsC() {
        return PhysicalConstant.ambientTemperatureCelsius + THERMAL_WARM_LIMIT_REL_C;
    }

    public double thermalCoolLimitAbsC() {
        return PhysicalConstant.ambientTemperatureCelsius + THERMAL_COOL_LIMIT_REL_C;
    }

    public double thermalSelfHeatingRateLimit() {
        return thermalSelfHeatingRateLimit;
    }

    public double dielectricBreakOhm() {
        return dielectricBreakOhm;
    }

    public int tintColorRgb() {
        return tintColorRgb;
    }

    /**
     * Verifies thermal numerical stability against the given {@link Simulator}.
     */
    public boolean checkThermalLoad(Simulator simulator) {
        return simulator.checkThermalLoad(thermalRs, thermalRp, thermalCapacity);
    }
}
