package mods.eln.wireless;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;

/**
 * Pure-Java 17 electrical core for Wireless TX, RX, and Repeater blocks (#29c).
 */
public class WirelessDeviceCore {
    private static final double INPUT_RESISTANCE_OHM = 10_000.0;

    private final WirelessDeviceType type;
    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor inputResistor;
    private final VoltageSource outputSource;

    private int channel = 0;
    private int antennaCount = 0;
    private double lastSignalV = 0.0;

    private Simulator attachedSimulator;

    public WirelessDeviceCore(WirelessDeviceType type) {
        this.type = type;
        this.portLoad.setSerialResistance(0.01);
        this.inputResistor = new Resistor(portLoad, null).setResistance(INPUT_RESISTANCE_OHM);
        this.outputSource = new VoltageSource("wirelessOut", portLoad, null);
        this.outputSource.setVoltage(0.0);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(portLoad);
        if (type == WirelessDeviceType.WIRELESS_TX) {
            simulator.addElectricalComponent(inputResistor);
        } else if (type == WirelessDeviceType.WIRELESS_RX) {
            simulator.addElectricalComponent(outputSource);
        }
        attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        if (type == WirelessDeviceType.WIRELESS_TX) {
            target.removeElectricalComponent(inputResistor);
        } else if (type == WirelessDeviceType.WIRELESS_RX) {
            target.removeElectricalComponent(outputSource);
        }
        target.removeElectricalLoad(portLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void stepWireless(WirelessNetwork.NodeKey key) {
        double range = WirelessNetwork.computeEffectiveRange(antennaCount);
        switch (type) {
            case WIRELESS_TX -> {
                double v = Double.isFinite(portLoad.getVoltage()) ? portLoad.getVoltage() : 0.0;
                lastSignalV = Math.max(0.0, Math.min(5.0, v));
                WirelessNetwork.updateTransmitter(key, channel, lastSignalV, range, false);
            }
            case WIRELESS_RX -> {
                lastSignalV = WirelessNetwork.sampleChannel(key, channel, range);
                outputSource.setVoltage(lastSignalV);
            }
            case WIRELESS_REPEATER -> {
                lastSignalV = WirelessNetwork.sampleChannel(key, channel, range);
                if (lastSignalV > 0.05) {
                    WirelessNetwork.updateTransmitter(key, channel, lastSignalV, range, true);
                } else {
                    WirelessNetwork.removeTransmitter(key);
                }
            }
            case WIRELESS_ANTENNA -> lastSignalV = 0.0;
        }
    }

    public void cycleChannel() {
        channel = (channel + 1) % (WirelessNetwork.MAX_CHANNEL + 1);
    }

    public WirelessDeviceType getDeviceType() {
        return type;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public int getChannel() {
        return channel;
    }

    public void setChannel(int channel) {
        this.channel = WirelessNetwork.clampChannel(channel);
    }

    public int getAntennaCount() {
        return antennaCount;
    }

    public void setAntennaCount(int antennaCount) {
        this.antennaCount = Math.max(0, antennaCount);
    }

    public double getLastSignalV() {
        return lastSignalV;
    }

    public double getEffectiveRange() {
        return WirelessNetwork.computeEffectiveRange(antennaCount);
    }
}
