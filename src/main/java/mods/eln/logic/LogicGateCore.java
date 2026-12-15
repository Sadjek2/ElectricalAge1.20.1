package mods.eln.logic;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

/**
 * Pure Java 17 simulation core for all {@link LogicGateType} gates.
 * <p>
 * Signal convention matches ElectricalAge 1.7.10: {@code 0..5 V} analog/digital range
 * with {@code >= 2.5 V} treated as logical HIGH ({@code 5.0 V} output) and
 * {@code < 2.5 V} as logical LOW ({@code 0.0 V} output).
 */
public class LogicGateCore {
    public static final double SIGNAL_SERIES_RESISTANCE = 0.01;
    public static final double INPUT_PULLDOWN_OHM = 1.0e7;
    public static final double HIGH_VOLTAGE = 5.0;
    public static final double LOW_VOLTAGE = 0.0;
    public static final double LOGIC_THRESHOLD_V = 2.5;
    public static final double SCHMITT_HIGH_THRESHOLD_V = 3.0;
    public static final double SCHMITT_LOW_THRESHOLD_V = 2.0;
    public static final double DEFAULT_OSCILLATOR_HALF_PERIOD_S = 0.5;

    private final LogicGateType type;
    private final ElectricalLoad inputALoad;
    private final Resistor inputAPulldown;
    private final @Nullable ElectricalLoad inputBLoad;
    private final @Nullable Resistor inputBPulldown;
    private final ElectricalLoad outputLoad;
    private final VoltageSource outputSource;

    private boolean outputHigh = false;
    private boolean prevClockHigh = false;
    private double oscillatorTimer = 0.0;
    private @Nullable Simulator attachedSimulator;

    public LogicGateCore(LogicGateType type) {
        this.type = type;
        this.inputALoad = new ElectricalLoad();
        this.inputALoad.setSerialResistance(SIGNAL_SERIES_RESISTANCE);
        this.inputAPulldown = new Resistor(inputALoad, null);
        this.inputAPulldown.setResistance(INPUT_PULLDOWN_OHM);

        if (type.isTwoInput()) {
            this.inputBLoad = new ElectricalLoad();
            this.inputBLoad.setSerialResistance(SIGNAL_SERIES_RESISTANCE);
            this.inputBPulldown = new Resistor(inputBLoad, null);
            this.inputBPulldown.setResistance(INPUT_PULLDOWN_OHM);
        } else {
            this.inputBLoad = null;
            this.inputBPulldown = null;
        }

        this.outputLoad = new ElectricalLoad();
        this.outputLoad.setSerialResistance(SIGNAL_SERIES_RESISTANCE);
        this.outputSource = new VoltageSource("logic_" + type.getId() + "_out", outputLoad, null);
        this.outputSource.setVoltage(LOW_VOLTAGE);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(inputALoad);
        simulator.addElectricalComponent(inputAPulldown);
        if (inputBLoad != null && inputBPulldown != null) {
            simulator.addElectricalLoad(inputBLoad);
            simulator.addElectricalComponent(inputBPulldown);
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
        if (inputBLoad != null && inputBPulldown != null) {
            target.removeElectricalComponent(inputBPulldown);
            target.removeElectricalLoad(inputBLoad);
        }
        target.removeElectricalComponent(inputAPulldown);
        target.removeElectricalLoad(inputALoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public LogicGateType getType() {
        return type;
    }

    public ElectricalLoad getInputALoad() {
        return inputALoad;
    }

    public @Nullable ElectricalLoad getInputBLoad() {
        return inputBLoad;
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public boolean isOutputHigh() {
        return outputHigh;
    }

    public void setOutputHigh(boolean outputHigh) {
        this.outputHigh = outputHigh;
        this.outputSource.setVoltage(outputHigh ? HIGH_VOLTAGE : LOW_VOLTAGE);
    }

    public boolean isPrevClockHigh() {
        return prevClockHigh;
    }

    public void setPrevClockHigh(boolean prevClockHigh) {
        this.prevClockHigh = prevClockHigh;
    }

    public double getOscillatorTimer() {
        return oscillatorTimer;
    }

    public void setOscillatorTimer(double oscillatorTimer) {
        this.oscillatorTimer = Math.max(0.0, oscillatorTimer);
    }

    public double getOutputVoltage() {
        return outputHigh ? HIGH_VOLTAGE : LOW_VOLTAGE;
    }

    /**
     * Evaluates the gate logic for one simulation step and updates {@link #outputSource}.
     */
    public boolean step(double dtSeconds) {
        double vA = Math.abs(inputALoad.getVoltage());
        double vB = inputBLoad != null ? Math.abs(inputBLoad.getVoltage()) : 0.0;
        boolean a = vA >= LOGIC_THRESHOLD_V;
        boolean b = vB >= LOGIC_THRESHOLD_V;

        switch (type) {
            case NOT_GATE -> outputHigh = !a;
            case AND_GATE -> outputHigh = a && b;
            case NAND_GATE -> outputHigh = !(a && b);
            case OR_GATE -> outputHigh = a || b;
            case NOR_GATE -> outputHigh = !(a || b);
            case XOR_GATE -> outputHigh = a ^ b;
            case XNOR_GATE -> outputHigh = !(a ^ b);
            case SCHMITT_TRIGGER -> {
                if (vA >= SCHMITT_HIGH_THRESHOLD_V) {
                    outputHigh = true;
                } else if (vA <= SCHMITT_LOW_THRESHOLD_V) {
                    outputHigh = false;
                }
            }
            case D_FLIP_FLOP -> {
                if (b && !prevClockHigh) {
                    outputHigh = a;
                }
                prevClockHigh = b;
            }
            case OSCILLATOR -> {
                if (a) {
                    oscillatorTimer += Math.max(0.0, dtSeconds);
                    if (oscillatorTimer >= DEFAULT_OSCILLATOR_HALF_PERIOD_S) {
                        oscillatorTimer -= DEFAULT_OSCILLATOR_HALF_PERIOD_S;
                        outputHigh = !outputHigh;
                    }
                } else {
                    oscillatorTimer = 0.0;
                    outputHigh = false;
                }
            }
        }

        outputSource.setVoltage(outputHigh ? HIGH_VOLTAGE : LOW_VOLTAGE);
        return outputHigh;
    }
}
