package mods.eln.wireless;

/**
 * Wireless signal communication devices in {@code mods.eln.wireless} (#29c).
 */
public enum WirelessDeviceType {
    WIRELESS_TX("wireless_tx"),
    WIRELESS_RX("wireless_rx"),
    WIRELESS_REPEATER("wireless_repeater"),
    WIRELESS_ANTENNA("wireless_antenna");

    private final String id;

    WirelessDeviceType(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }
}
