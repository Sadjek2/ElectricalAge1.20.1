package mods.eln.relaydiode;

import mods.eln.sim.ThermalLoadInitializer;

/**
 * Electrical ratings for ElectricalAge Relay variants, ported from 1.7.10 {@code SixNodeRegistration.kt}.
 */
public enum ElectricalRelayTier {
    LV_50V("electrical_relay", 50.0, 1000.0, 0.01),
    SIGNAL("electrical_relay_signal", 5.0, 0.5, 0.002);

    public static final double SIGNAL_VOLTAGE = 5.0;
    public static final double SIGNAL_POWER = 0.5;
    public static final double SIGNAL_DROP_FACTOR = 0.002;
    public static final double SIGNAL_SERIES_RESISTANCE =
            ThermalLoadInitializer.cableSeriesResistance(SIGNAL_POWER, SIGNAL_VOLTAGE, SIGNAL_DROP_FACTOR);

    public final String id;
    public final double nominalVoltage;
    public final double nominalPower;
    public final double dropFactor;
    public final double seriesResistance;

    ElectricalRelayTier(String id, double nominalVoltage, double nominalPower, double dropFactor) {
        this.id = id;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.dropFactor = dropFactor;
        this.seriesResistance = ThermalLoadInitializer.cableSeriesResistance(
                nominalPower, nominalVoltage, dropFactor
        );
    }
}
