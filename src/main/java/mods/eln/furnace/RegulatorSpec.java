package mods.eln.furnace;

/**
 * Pure-Java specification of ElectricalAge Regulators ({@code IRegulatorDescriptor} in 1.7.10).
 */
public enum RegulatorSpec {
    NONE(Type.NONE, 0.0),
    ON_OFF_1(Type.ON_OFF, 0.01),
    ON_OFF_10(Type.ON_OFF, 0.1),
    ANALOG(Type.ANALOG, 0.0);

    public enum Type {
        NONE,
        ON_OFF,
        ANALOG
    }

    public final Type type;
    public final double hysteresis;

    RegulatorSpec(Type type, double hysteresis) {
        this.type = type;
        this.hysteresis = hysteresis;
    }
}
