package mods.eln.meters;

/**
 * Supported metering and indication devices in {@code mods.eln.meters} (#29a).
 */
public enum MeterDeviceType {
    ENERGY_METER("energy_meter", 0.01),
    DIGITAL_DISPLAY("digital_display", 10_000.0),
    DATA_LOGGER("data_logger", 10_000.0),
    ALARM("alarm", 10_000.0);

    private final String id;
    private final double inputResistanceOhm;

    MeterDeviceType(String id, double inputResistanceOhm) {
        this.id = id;
        this.inputResistanceOhm = inputResistanceOhm;
    }

    public String getId() {
        return id;
    }

    public double getInputResistanceOhm() {
        return inputResistanceOhm;
    }
}
