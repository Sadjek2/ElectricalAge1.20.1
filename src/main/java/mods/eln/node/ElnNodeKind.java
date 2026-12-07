package mods.eln.node;

import mods.eln.sim.ThermalLoadInitializer;

/**
 * Electrical, thermal, and watchdog protection parameters for each supported node block type,
 * aligned with ElectricalAge 1.7.10 descriptors ({@code ElectricalCableDescriptor},
 * {@code ElectricalSwitchDescriptor}, {@code LampDescriptor}, {@code FuelGeneratorDescriptor}).
 */
public enum ElnNodeKind {
    CABLE(
            ThermalLoadInitializer.cableSeriesResistance(1000.0, 50.0, 0.01),
            0.0, 0.0, 0.0,
            ThermalLoadInitializer.lv50VCableThermal().thermalMass(),
            ThermalLoadInitializer.lv50VCableThermal().coolingFactor(),
            50.0,
            ThermalLoadInitializer.lv50VCableThermal().maxTemperatureC(),
            ThermalLoadInitializer.lv50VCableThermal().thermalConductance(),
            ThermalLoadInitializer.lv50VCableThermal().maxSelfHeatingRateCPerSec(),
            true, true
    ),
    GENERATOR(
            ThermalLoadInitializer.cableSeriesResistance(1000.0, 50.0, 0.01),
            50.0, 0.5, 0.0, 25.0, 3.0, 0.0, 0.0, 0.0, Double.POSITIVE_INFINITY, false, false
    ),
    SWITCH(0.0125, 0.0, 0.0, 0.0, 12.0, 1.8, 50.0, 0.0, 0.0, Double.POSITIVE_INFINITY, false, true),
    LAMP(
            ThermalLoadInitializer.cableSeriesResistance(1000.0, 50.0, 0.01),
            0.0, 0.0, 25.0, 12.0, 2.0, 50.0, 0.0, 0.0, Double.POSITIVE_INFINITY, false, false
    ),
    TEST_TRANSFORMER(0.0125, 0.0, 0.0, 0.0, 20.0, 2.0, 250.0, 0.0, 0.0, Double.POSITIVE_INFINITY, false, false),
    TEST_CAPACITOR(0.0125, 0.0, 0.0, 0.0, 15.0, 2.0, 250.0, 0.0, 0.0, Double.POSITIVE_INFINITY, false, false);

    public final double seriesResistance;
    public final double sourceVoltage;
    public final double sourceInternalResistance;
    public final double loadResistance;
    public final double thermalMass;
    public final double coolingFactor;
    public final double nominalVoltage;
    public final double maxTemperatureC;
    public final double thermalConductance;
    public final double maxSelfHeatingRateCPerSec;
    public final boolean hasThermalLoad;
    public final boolean hasVoltageWatchdog;

    ElnNodeKind(
            double seriesResistance,
            double sourceVoltage,
            double sourceInternalResistance,
            double loadResistance,
            double thermalMass,
            double coolingFactor,
            double nominalVoltage,
            double maxTemperatureC,
            double thermalConductance,
            double maxSelfHeatingRateCPerSec,
            boolean hasThermalLoad,
            boolean hasVoltageWatchdog
    ) {
        this.seriesResistance = seriesResistance;
        this.sourceVoltage = sourceVoltage;
        this.sourceInternalResistance = sourceInternalResistance;
        this.loadResistance = loadResistance;
        this.thermalMass = thermalMass;
        this.coolingFactor = coolingFactor;
        this.nominalVoltage = nominalVoltage;
        this.maxTemperatureC = maxTemperatureC;
        this.thermalConductance = thermalConductance;
        this.maxSelfHeatingRateCPerSec = maxSelfHeatingRateCPerSec;
        this.hasThermalLoad = hasThermalLoad;
        this.hasVoltageWatchdog = hasVoltageWatchdog;
    }
}
