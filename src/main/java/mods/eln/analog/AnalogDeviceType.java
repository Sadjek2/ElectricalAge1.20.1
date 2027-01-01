package mods.eln.analog;

/**
 * Analog signal processing, control, timing, and input devices in {@code mods.eln.analog} (#29b).
 */
public enum AnalogDeviceType {
    OP_AMP("op_amp", true),
    PID_CONTROLLER("pid_controller", false),
    SUMMING_AMP("summing_amp", true),
    LOWPASS_FILTER("lowpass_filter", false),
    SIGNAL_TIMER("signal_timer", false),
    SIGNAL_BUTTON("signal_button", false),
    SIGNAL_TOGGLE("signal_toggle", false);

    private final String id;
    private final boolean twoInput;

    AnalogDeviceType(String id, boolean twoInput) {
        this.id = id;
        this.twoInput = twoInput;
    }

    public String getId() {
        return id;
    }

    public boolean isTwoInput() {
        return twoInput;
    }
}
