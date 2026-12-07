package mods.eln.sim;

/**
 * Pure-Java 17 port of ElectricalAge 1.7.10 {@code ThermalLoadInitializer} and cable/device descriptor formulas.
 * <p>
 * Computes lumped thermal capacitance {@code C_th}, ambient cooling conductance {@code 1 / R_p},
 * and inter-node thermal conductance {@code 1 / R_s} from physical dissipation and time constants.
 */
public final class ThermalLoadInitializer {
    public static final double CABLE_DELTA_T_WARM_C = 130.0;
    public static final double CABLE_TAU_HEAT_S = 30.0;
    public static final double CABLE_TAU_COND_S = 0.5;
    public static final double LV_CABLE_MAX_DISSIPATION_W = 14.4;
    public static final double LV_CABLE_SELF_HEATING_LIMIT_C_PER_S = 86.67;

    public record ThermalParams(
            double thermalMass,
            double coolingFactor,
            double thermalConductance,
            double maxTemperatureC,
            double maxSelfHeatingRateCPerSec
    ) {}

    private ThermalLoadInitializer() {
    }

    /**
     * Computes thermal parameters using 1.7.10 {@code ThermalLoadInitializer} equations:
     * {@code C_th = P_max * tau_heat / dT_warm}, {@code k_cool = P_max / dT_warm},
     * {@code G_th = 2 * C_th / tau_cond}.
     */
    public static ThermalParams fromDissipation(
            double maxDissipationWatts,
            double deltaTWarmC,
            double tauHeatSeconds,
            double tauCondSeconds,
            double maxSelfHeatingRateCPerSec
    ) {
        double cTh = maxDissipationWatts * tauHeatSeconds / deltaTWarmC;
        double kCool = maxDissipationWatts / deltaTWarmC;
        double gTh = tauCondSeconds > 0.0 ? (2.0 * cTh / tauCondSeconds) : 0.0;
        double maxTempAbsC = PhysicalConstant.ambientTemperatureCelsius + deltaTWarmC;
        return new ThermalParams(cTh, kCool, gTh, maxTempAbsC, maxSelfHeatingRateCPerSec);
    }

    /**
     * Computes series port resistance {@code R_s} from nominal power, voltage, and drop factor:
     * {@code R_s = (P_nom * powerDropFactor) / (2 * I_nom^2)}.
     */
    public static double cableSeriesResistance(double nominalPowerWatts, double nominalVoltageVolts, double powerDropFactor) {
        double iNom = nominalPowerWatts / nominalVoltageVolts;
        return (nominalPowerWatts * powerDropFactor) / (2.0 * iNom * iNom);
    }

    public static ThermalParams lv50VCableThermal() {
        return fromDissipation(
                LV_CABLE_MAX_DISSIPATION_W,
                CABLE_DELTA_T_WARM_C,
                CABLE_TAU_HEAT_S,
                CABLE_TAU_COND_S,
                LV_CABLE_SELF_HEATING_LIMIT_C_PER_S
        );
    }
}
