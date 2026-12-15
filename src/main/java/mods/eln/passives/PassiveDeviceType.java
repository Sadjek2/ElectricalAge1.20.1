package mods.eln.passives;

/**
 * Passive, switching, relay, and creative source devices ported for Issue #26.
 */
public enum PassiveDeviceType {
    CABLE_HUB("cable_hub", Category.HUB, 800.0, 0.0),
    POWER_SOCKET("power_socket", Category.SOCKET, 240.0, 0.0),
    POWER_RESISTOR("power_resistor", Category.RESISTOR, 800.0, 10.0),
    RHEOSTAT("rheostat", Category.RHEOSTAT, 800.0, 100.0),
    THERMISTOR("thermistor", Category.THERMISTOR, 240.0, 100.0),
    SIGNAL_INDUCTOR("signal_inductor", Category.INDUCTOR, 50.0, 20.0),
    POWER_INDUCTOR("power_inductor", Category.INDUCTOR, 800.0, 0.5),
    RELAY_MV("electrical_relay_mv", Category.RELAY, 240.0, 0.0),
    RELAY_HV("electrical_relay_hv", Category.RELAY, 960.0, 0.0),
    RELAY_VHV("electrical_relay_vhv", Category.RELAY, 3840.0, 0.0),
    CURRENT_RELAY("current_relay", Category.CURRENT_RELAY, 800.0, 5.0),
    HV_SWITCH_200V("hv_switch_200v", Category.SWITCH, 240.0, 0.0),
    HV_SWITCH_800V("hv_switch_800v", Category.SWITCH, 960.0, 0.0),
    CREATIVE_VOLTAGE_SOURCE("creative_voltage_source", Category.CREATIVE_VOLTAGE, 10000.0, 50.0),
    CREATIVE_CURRENT_SOURCE("creative_current_source", Category.CREATIVE_CURRENT, 10000.0, 5.0);

    public enum Category {
        HUB,
        SOCKET,
        RESISTOR,
        RHEOSTAT,
        THERMISTOR,
        INDUCTOR,
        RELAY,
        CURRENT_RELAY,
        SWITCH,
        CREATIVE_VOLTAGE,
        CREATIVE_CURRENT
    }

    private final String id;
    private final Category category;
    private final double maxVoltageV;
    private final double defaultParam;

    PassiveDeviceType(String id, Category category, double maxVoltageV, double defaultParam) {
        this.id = id;
        this.category = category;
        this.maxVoltageV = maxVoltageV;
        this.defaultParam = defaultParam;
    }

    public String getId() {
        return id;
    }

    public Category getCategory() {
        return category;
    }

    public double getMaxVoltageV() {
        return maxVoltageV;
    }

    public double getDefaultParam() {
        return defaultParam;
    }
}
