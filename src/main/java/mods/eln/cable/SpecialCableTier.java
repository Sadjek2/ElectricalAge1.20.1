package mods.eln.cable;

/**
 * Specialized cable variants complementing {@link HvCableTier} and 50V copper cable:
 * signal, ground, RS-485 bus, and current-limiting cables.
 */
public enum SpecialCableTier {
    SIGNAL("signal_cable", Kind.SIGNAL, 12.0, 0.005, 5.0, 0x45C4B0),
    GROUND("ground_cable", Kind.GROUND, 800.0, 0.001, 100.0, 0x78C832),
    RS485("rs485_cable", Kind.SIGNAL, 24.0, 0.005, 5.0, 0xE0C830),
    CURRENT_LOW("current_cable_low", Kind.CURRENT_LIMIT, 50.0, 0.02, 10.0, 0xA855F7),
    CURRENT_MEDIUM("current_cable_medium", Kind.CURRENT_LIMIT, 200.0, 0.02, 25.0, 0x7E22CE),
    CURRENT_HIGH("current_cable_high", Kind.CURRENT_LIMIT, 800.0, 0.02, 50.0, 0x581C87);

    public enum Kind {
        SIGNAL,
        GROUND,
        CURRENT_LIMIT
    }

    private final String id;
    private final Kind kind;
    private final double maxVoltageV;
    private final double serialResistanceOhm;
    private final double maxCurrentA;
    private final int tintColor;

    SpecialCableTier(String id, Kind kind, double maxVoltageV, double serialResistanceOhm,
                     double maxCurrentA, int tintColor) {
        this.id = id;
        this.kind = kind;
        this.maxVoltageV = maxVoltageV;
        this.serialResistanceOhm = serialResistanceOhm;
        this.maxCurrentA = maxCurrentA;
        this.tintColor = tintColor;
    }

    public String getId() {
        return id;
    }

    public Kind getKind() {
        return kind;
    }

    public double getMaxVoltageV() {
        return maxVoltageV;
    }

    public double getSerialResistanceOhm() {
        return serialResistanceOhm;
    }

    public double getMaxCurrentA() {
        return maxCurrentA;
    }

    public int getTintColor() {
        return tintColor;
    }
}
