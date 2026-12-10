package mods.eln.relaydiode;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;

/**
 * Schmitt-trigger hysteresis gate input processor for {@link ElectricalRelayCore}.
 * <p>
 * Ported 1:1 from {@code NodeElectricalGateInputHysteresisProcess} and
 * {@code ElectricalRelayGateProcess} in ElectricalAge 1.7.10:
 * switches ON above {@code 0.7 * SVU} (3.5 V) and OFF below {@code 0.3 * SVU} (1.5 V),
 * XORed with {@code defaultOutput} (NO / NC mode).
 */
public class ElectricalRelayGateProcess implements IProcess {
    public static final double SVU = ElectricalRelayTier.SIGNAL_VOLTAGE;
    public static final double HIGH_THRESHOLD = SVU * 0.7;
    public static final double LOW_THRESHOLD = SVU * 0.3;

    private final ElectricalRelayCore core;
    private final ElectricalLoad gateLoad;
    private boolean gateState = false;

    public ElectricalRelayGateProcess(ElectricalRelayCore core, ElectricalLoad gateLoad) {
        this.core = core;
        this.gateLoad = gateLoad;
    }

    @Override
    public void process(double time) {
        double v = gateLoad.getVoltage();
        if (gateState) {
            if (v < LOW_THRESHOLD) {
                gateState = false;
            }
        } else {
            if (v > HIGH_THRESHOLD) {
                gateState = true;
            }
        }
        core.setSwitchState(gateState ^ core.isDefaultOutput());
    }

    public boolean isGateState() {
        return gateState;
    }

    public void setGateState(boolean gateState) {
        this.gateState = gateState;
    }
}
