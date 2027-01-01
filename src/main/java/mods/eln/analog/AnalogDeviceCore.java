package mods.eln.analog;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;

/**
 * Pure-Java 17 simulation core for analog math, PID, lowpass filter, timer, and signal buttons (#29b).
 * All outputs operate in the standard ELN {@code 0.0–5.0 V} signal domain.
 */
public class AnalogDeviceCore {
    public static final double SIGNAL_MIN_V = 0.0;
    public static final double SIGNAL_MAX_V = 5.0;
    public static final double INPUT_RESISTANCE_OHM = 10_000.0;

    private final AnalogDeviceType type;
    private final ElectricalLoad inputALoad = new ElectricalLoad();
    private final ElectricalLoad inputBLoad = new ElectricalLoad();
    private final ElectricalLoad outputLoad = new ElectricalLoad();
    private final Resistor inputAResistor;
    private final Resistor inputBResistor;
    private final VoltageSource outputSource;

    private double gain = 2.0;
    private double setpointV = 2.5;
    private double kp = 1.2;
    private double ki = 0.25;
    private double kd = 0.05;
    private double integralError = 0.0;
    private double prevError = 0.0;
    private double filteredV = 0.0;
    private double lowpassTauS = 0.5;
    private double timerDurationS = 2.0;
    private double timerRemainingS = 0.0;
    private double buttonRemainingS = 0.0;
    private boolean toggledOn = false;
    private double outputVoltageV = 0.0;

    private Simulator attachedSimulator;

    public AnalogDeviceCore(AnalogDeviceType type) {
        this.type = type;
        this.inputALoad.setSerialResistance(0.01);
        this.inputBLoad.setSerialResistance(0.01);
        this.outputLoad.setSerialResistance(0.01);
        this.inputAResistor = new Resistor(inputALoad, null).setResistance(INPUT_RESISTANCE_OHM);
        this.inputBResistor = new Resistor(inputBLoad, null).setResistance(INPUT_RESISTANCE_OHM);
        this.outputSource = new VoltageSource("analogOut", outputLoad, null);
        this.outputSource.setVoltage(0.0);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(inputALoad);
        simulator.addElectricalComponent(inputAResistor);
        if (type.isTwoInput()) {
            simulator.addElectricalLoad(inputBLoad);
            simulator.addElectricalComponent(inputBResistor);
        }
        simulator.addElectricalLoad(outputLoad);
        simulator.addElectricalComponent(outputSource);
        attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeElectricalComponent(outputSource);
        target.removeElectricalLoad(outputLoad);
        if (type.isTwoInput()) {
            target.removeElectricalComponent(inputBResistor);
            target.removeElectricalLoad(inputBLoad);
        }
        target.removeElectricalComponent(inputAResistor);
        target.removeElectricalLoad(inputALoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    /**
     * Advances the device state for {@code dtSeconds} and updates its output voltage source.
     */
    public double step(double dtSeconds) {
        if (!Double.isFinite(dtSeconds) || dtSeconds <= 0.0) {
            return outputVoltageV;
        }
        double vA = safeVoltage(inputALoad);
        double vB = type.isTwoInput() ? safeVoltage(inputBLoad) : 0.0;

        outputVoltageV = switch (type) {
            case OP_AMP -> clampSignal((vA - vB) * gain);
            case SUMMING_AMP -> clampSignal(vA + vB);
            case LOWPASS_FILTER -> {
                double alpha = Math.min(1.0, dtSeconds / Math.max(0.01, lowpassTauS));
                filteredV += (vA - filteredV) * alpha;
                yield clampSignal(filteredV);
            }
            case PID_CONTROLLER -> {
                double error = setpointV - vA;
                integralError = Math.max(-20.0, Math.min(20.0, integralError + error * dtSeconds));
                double derivative = (error - prevError) / dtSeconds;
                prevError = error;
                double raw = kp * error + ki * integralError + kd * derivative;
                yield clampSignal(raw);
            }
            case SIGNAL_TIMER -> {
                if (vA >= 2.5) {
                    timerRemainingS = timerDurationS;
                } else if (timerRemainingS > 0.0) {
                    timerRemainingS = Math.max(0.0, timerRemainingS - dtSeconds);
                }
                yield timerRemainingS > 0.0 ? SIGNAL_MAX_V : SIGNAL_MIN_V;
            }
            case SIGNAL_BUTTON -> {
                if (buttonRemainingS > 0.0) {
                    buttonRemainingS = Math.max(0.0, buttonRemainingS - dtSeconds);
                }
                yield buttonRemainingS > 0.0 ? SIGNAL_MAX_V : SIGNAL_MIN_V;
            }
            case SIGNAL_TOGGLE -> toggledOn ? SIGNAL_MAX_V : SIGNAL_MIN_V;
        };

        outputSource.setVoltage(outputVoltageV);
        return outputVoltageV;
    }

    public void pressButton() {
        if (type == AnalogDeviceType.SIGNAL_BUTTON) {
            buttonRemainingS = 1.0;
        } else if (type == AnalogDeviceType.SIGNAL_TOGGLE) {
            toggledOn = !toggledOn;
        }
    }

    public void cycleParameter() {
        switch (type) {
            case OP_AMP -> gain = gain >= 10.0 ? 1.0 : gain + 1.0;
            case PID_CONTROLLER -> setpointV = setpointV >= 5.0 ? 0.5 : Math.min(5.0, setpointV + 0.5);
            case LOWPASS_FILTER -> lowpassTauS = lowpassTauS >= 4.0 ? 0.25 : lowpassTauS * 2.0;
            case SIGNAL_TIMER -> timerDurationS = timerDurationS >= 10.0 ? 1.0 : timerDurationS + 1.0;
            default -> {
            }
        }
    }

    private static double safeVoltage(ElectricalLoad load) {
        double v = load.getVoltage();
        return Double.isFinite(v) ? v : 0.0;
    }

    public static double clampSignal(double v) {
        if (!Double.isFinite(v)) {
            return SIGNAL_MIN_V;
        }
        return Math.max(SIGNAL_MIN_V, Math.min(SIGNAL_MAX_V, v));
    }

    public AnalogDeviceType getType() {
        return type;
    }

    public ElectricalLoad getInputALoad() {
        return inputALoad;
    }

    public ElectricalLoad getInputBLoad() {
        return inputBLoad;
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public double getOutputVoltageV() {
        return outputVoltageV;
    }

    public double getGain() {
        return gain;
    }

    public void setGain(double gain) {
        if (Double.isFinite(gain) && gain > 0.0) {
            this.gain = gain;
        }
    }

    public double getSetpointV() {
        return setpointV;
    }

    public void setSetpointV(double setpointV) {
        this.setpointV = clampSignal(setpointV);
    }

    public double getLowpassTauS() {
        return lowpassTauS;
    }

    public double getTimerDurationS() {
        return timerDurationS;
    }

    public boolean isToggledOn() {
        return toggledOn;
    }

    public void setToggledOn(boolean toggledOn) {
        this.toggledOn = toggledOn;
    }
}
