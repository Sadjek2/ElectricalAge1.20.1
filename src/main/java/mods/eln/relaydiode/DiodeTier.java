package mods.eln.relaydiode;

import mods.eln.sim.ThermalLoadInitializer;

/**
 * Electrical and thermal ratings for ElectricalAge Diode variants, ported from 1.7.10 {@code SixNodeRegistration.kt}.
 */
public enum DiodeTier {
    DIODE_10A("diode", 1.0, 10.0, 50.0, 1000.0, 0.01),
    DIODE_25A("diode_25a", 1.0, 25.0, 50.0, 1000.0, 0.01),
    SIGNAL("diode_signal", 1.0, 0.1, 5.0, 0.5, 0.002);

    public static final double DELTA_T_WARM_C = 130.0;
    public static final double TAU_HEAT_S = 30.0;
    public static final double TAU_COND_S = 1000.0;
    public static final double SELF_HEATING_LIMIT_C_PER_S = 86.67;

    public final String id;
    public final double forwardVoltageDrop;
    public final double nominalCurrent;
    public final double onResistance;
    public final double cableNominalVoltage;
    public final double cableNominalPower;
    public final double cableDropFactor;
    public final double portSeriesResistance;
    public final double maxDissipationWatts;

    DiodeTier(
            String id,
            double forwardVoltageDrop,
            double nominalCurrent,
            double cableNominalVoltage,
            double cableNominalPower,
            double cableDropFactor
    ) {
        this.id = id;
        this.forwardVoltageDrop = forwardVoltageDrop;
        this.nominalCurrent = nominalCurrent;
        this.onResistance = forwardVoltageDrop / nominalCurrent;
        this.cableNominalVoltage = cableNominalVoltage;
        this.cableNominalPower = cableNominalPower;
        this.cableDropFactor = cableDropFactor;
        this.portSeriesResistance = ThermalLoadInitializer.cableSeriesResistance(
                cableNominalPower, cableNominalVoltage, cableDropFactor
        );
        this.maxDissipationWatts = forwardVoltageDrop * nominalCurrent * 1.2;
    }

    public ThermalLoadInitializer.ThermalParams thermalParams() {
        return ThermalLoadInitializer.fromDissipation(
                maxDissipationWatts,
                DELTA_T_WARM_C,
                TAU_HEAT_S,
                TAU_COND_S,
                SELF_HEATING_LIMIT_C_PER_S
        );
    }
}
