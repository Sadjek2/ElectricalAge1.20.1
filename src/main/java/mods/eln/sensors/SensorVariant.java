package mods.eln.sensors;

/**
 * All 6 sensor block variants ported from ElectricalAge 1.7.10 ({@code sixnode/electricalsensor},
 * {@code sixnode/thermalsensor}, {@code sixnode/electricallightsensor}).
 */
public enum SensorVariant {
    VOLTAGE_SENSOR("voltage_sensor", Kind.ELECTRICAL, true, false),
    ELECTRICAL_SENSOR("electrical_sensor", Kind.ELECTRICAL, false, false),
    TEMPERATURE_SENSOR("temperature_sensor", Kind.THERMAL, true, false),
    THERMAL_SENSOR("thermal_sensor", Kind.THERMAL, false, false),
    LIGHT_SENSOR("light_sensor", Kind.LIGHT, false, false),
    DAYLIGHT_SENSOR("daylight_sensor", Kind.LIGHT, false, true);

    public enum Kind {
        ELECTRICAL,
        THERMAL,
        LIGHT
    }

    private final String registryName;
    private final Kind kind;
    private final boolean singlePortOnly;
    private final boolean dayLightOnly;

    SensorVariant(String registryName, Kind kind, boolean singlePortOnly, boolean dayLightOnly) {
        this.registryName = registryName;
        this.kind = kind;
        this.singlePortOnly = singlePortOnly;
        this.dayLightOnly = dayLightOnly;
    }

    public String registryName() {
        return registryName;
    }

    public Kind kind() {
        return kind;
    }

    /**
     * For electrical sensors: {@code true} = voltage-only (back port).
     * For thermal sensors: {@code true} = temperature-only (back port).
     */
    public boolean isSinglePortOnly() {
        return singlePortOnly;
    }

    public boolean isDayLightOnly() {
        return dayLightOnly;
    }

    public boolean hasGui() {
        return kind != Kind.LIGHT;
    }
}
