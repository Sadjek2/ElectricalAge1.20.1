package mods.eln.logic;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

/**
 * Pure Java 17 simulation core for {@code signal_trimmer} ({@code sixnode/electricalgatesource} trimmer).
 * Drives a configurable {@code 0.0 .. 5.0 V} analog/signal voltage on its output port.
 */
public class SignalTrimmerCore {
    public static final double MIN_VOLTAGE = 0.0;
    public static final double MAX_VOLTAGE = 5.0;

    private final ElectricalLoad outputLoad;
    private final VoltageSource outputSource;
    private double targetVoltage = 0.0;
    private @Nullable Simulator attachedSimulator;

    public SignalTrimmerCore() {
        this.outputLoad = new ElectricalLoad();
        this.outputLoad.setSerialResistance(LogicGateCore.SIGNAL_SERIES_RESISTANCE);
        this.outputSource = new VoltageSource("signal_trimmer_out", outputLoad, null);
        this.outputSource.setVoltage(0.0);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(outputLoad);
        simulator.addElectricalComponent(outputSource);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeElectricalComponent(outputSource);
        target.removeElectricalLoad(outputLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public double getTargetVoltage() {
        return targetVoltage;
    }

    public void setTargetVoltage(double voltage) {
        double safe = Double.isFinite(voltage) ? voltage : 0.0;
        this.targetVoltage = Math.max(MIN_VOLTAGE, Math.min(MAX_VOLTAGE, safe));
        this.outputSource.setVoltage(this.targetVoltage);
    }
}
