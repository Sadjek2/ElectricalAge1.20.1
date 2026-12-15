package mods.eln.mqtt;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Pure Java 17 simulation core for {@code mqtt_signal_controller} ({@code sixnode/mqttsignal} in 1.7.10).
 * Exposes 4 directional {@code 0..5 V} signal ports (0=Forward, 1=Right, 2=Back, 3=Left),
 * each independently configurable as {@link PortMode#INPUT} or {@link PortMode#OUTPUT}.
 */
public class MqttSignalControllerCore {
    public static final int PORT_COUNT = 4;
    public static final double SERIES_RESISTANCE = 0.01;
    public static final double INPUT_PULLDOWN_OHM = 1.0e7;
    public static final double MIN_VOLTAGE = 0.0;
    public static final double MAX_VOLTAGE = 5.0;

    public enum PortMode {
        INPUT,
        OUTPUT
    }

    private final ElectricalLoad[] loads = new ElectricalLoad[PORT_COUNT];
    private final Resistor[] pulldowns = new Resistor[PORT_COUNT];
    private final VoltageSource[] sources = new VoltageSource[PORT_COUNT];
    private final PortMode[] modes = new PortMode[PORT_COUNT];
    private final double[] outputTargets = new double[PORT_COUNT];
    private final double[] measuredVoltages = new double[PORT_COUNT];

    private String controllerName = "signal_1";
    private double publishAccumulator = 0.0;
    private @Nullable Simulator attachedSimulator;

    public MqttSignalControllerCore() {
        for (int i = 0; i < PORT_COUNT; i++) {
            loads[i] = new ElectricalLoad();
            loads[i].setSerialResistance(SERIES_RESISTANCE);
            pulldowns[i] = new Resistor(loads[i], null);
            pulldowns[i].setResistance(INPUT_PULLDOWN_OHM);
            sources[i] = new VoltageSource("mqtt_sig_" + i);
            sources[i].setVoltage(0.0);
            modes[i] = (i == 0) ? PortMode.OUTPUT : PortMode.INPUT;
            if (modes[i] == PortMode.OUTPUT) {
                sources[i].connectTo(loads[i], null);
            }
        }
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        for (int i = 0; i < PORT_COUNT; i++) {
            simulator.addElectricalLoad(loads[i]);
            simulator.addElectricalComponent(pulldowns[i]);
            if (modes[i] == PortMode.OUTPUT) {
                simulator.addElectricalComponent(sources[i]);
            }
        }
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        for (int i = 0; i < PORT_COUNT; i++) {
            target.removeElectricalComponent(sources[i]);
            target.removeElectricalComponent(pulldowns[i]);
            target.removeElectricalLoad(loads[i]);
        }
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public ElectricalLoad getPortLoad(int index) {
        return loads[index];
    }

    public PortMode getPortMode(int index) {
        return modes[index];
    }

    public void setPortMode(int index, PortMode mode) {
        if (index < 0 || index >= PORT_COUNT || mode == null || modes[index] == mode) {
            return;
        }
        if (attachedSimulator != null) {
            attachedSimulator.removeElectricalComponent(sources[index]);
        }
        if (mode == PortMode.OUTPUT) {
            sources[index].connectTo(loads[index], null);
            if (attachedSimulator != null) {
                attachedSimulator.addElectricalComponent(sources[index]);
            }
        } else {
            sources[index].breakConnection();
        }
        modes[index] = mode;
    }

    public double getOutputTarget(int index) {
        return outputTargets[index];
    }

    public void setOutputTarget(int index, double voltage) {
        if (index < 0 || index >= PORT_COUNT) {
            return;
        }
        double safe = Double.isFinite(voltage) ? voltage : 0.0;
        double clamped = Math.max(MIN_VOLTAGE, Math.min(MAX_VOLTAGE, safe));
        outputTargets[index] = clamped;
        sources[index].setVoltage(clamped);
    }

    public double getMeasuredVoltage(int index) {
        return measuredVoltages[index];
    }

    public String getControllerName() {
        return controllerName;
    }

    public void setControllerName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            this.controllerName = "signal_1";
        } else {
            this.controllerName = name.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
        }
    }

    public void step() {
        for (int i = 0; i < PORT_COUNT; i++) {
            measuredVoltages[i] = Math.abs(loads[i].getVoltage());
        }
    }

    public boolean shouldPublish(double dtSeconds, double intervalSeconds) {
        publishAccumulator += Math.max(0.0, dtSeconds);
        double interval = Math.max(0.1, intervalSeconds);
        if (publishAccumulator >= interval) {
            publishAccumulator -= interval;
            return true;
        }
        return false;
    }

    public String buildTelemetryJson() {
        return String.format(Locale.ROOT,
                "{\"controller\":\"%s\",\"p0\":%.2f,\"p1\":%.2f,\"p2\":%.2f,\"p3\":%.2f}",
                controllerName, measuredVoltages[0], measuredVoltages[1], measuredVoltages[2], measuredVoltages[3]);
    }

    public String getTelemetryTopic() {
        return "signals/" + controllerName + "/state";
    }

    public String getPortCommandTopicPrefix() {
        return "signals/" + controllerName + "/port/";
    }

    public void handlePortCommand(int portIndex, String payload) {
        if (portIndex < 0 || portIndex >= PORT_COUNT || payload == null) {
            return;
        }
        try {
            double v = Double.parseDouble(payload.trim());
            setOutputTarget(portIndex, v);
        } catch (NumberFormatException ignored) {
        }
    }
}
