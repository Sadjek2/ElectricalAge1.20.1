package mods.eln.node;

/**
 * Electrical and thermal parameters for each supported node block type.
 */
public enum ElnNodeKind {
    CABLE(0.25, 0.0, 0.0, 0.0, 10.0, 1.5),
    GENERATOR(0.5, 50.0, 0.5, 0.0, 25.0, 3.0),
    SWITCH(0.1, 0.0, 0.0, 0.0, 12.0, 1.8),
    LAMP(0.5, 0.0, 0.0, 25.0, 12.0, 2.0);

    public final double seriesResistance;
    public final double sourceVoltage;
    public final double sourceInternalResistance;
    public final double loadResistance;
    public final double thermalMass;
    public final double coolingFactor;

    ElnNodeKind(
            double seriesResistance,
            double sourceVoltage,
            double sourceInternalResistance,
            double loadResistance,
            double thermalMass,
            double coolingFactor
    ) {
        this.seriesResistance = seriesResistance;
        this.sourceVoltage = sourceVoltage;
        this.sourceInternalResistance = sourceInternalResistance;
        this.loadResistance = loadResistance;
        this.thermalMass = thermalMass;
        this.coolingFactor = coolingFactor;
    }
}
