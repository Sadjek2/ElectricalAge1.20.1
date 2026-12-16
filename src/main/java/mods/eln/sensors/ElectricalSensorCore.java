package mods.eln.sensors;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

/**
 * Pure Java 17 simulation core for {@code voltage_sensor} ({@code voltageOnly = true})
 * and {@code electrical_sensor} ({@code voltageOnly = false}).
 * <p>
 * Ports 1.7.10 {@code ElectricalSensorElement} + {@code ElectricalSensorProcess}:
 * <ul>
 *   <li>{@code voltageOnly}: single input {@code aLoad} (back), measures voltage.</li>
 *   <li>Full sensor: pass-through shunt {@code aLoad} (left) <-> {@link Resistor} <-> {@code bLoad} (right),
 *       measures Voltage, Current, or Power with directional sign selection ({@code BOTH}, {@code A_TO_B}, {@code B_TO_A}).</li>
 *   <li>Analog 0..5 V signal output on {@code outputLoad} (forward) via {@link VoltageSource}.</li>
 * </ul>
 */
public class ElectricalSensorCore {
    public enum Mode {
        POWER,
        CURRENT,
        VOLTAGE
    }

    public enum DirectionMode {
        BOTH,
        A_TO_B,
        B_TO_A
    }

    private final boolean voltageOnly;
    private final ElectricalLoad aLoad;
    private final @Nullable ElectricalLoad bLoad;
    private final @Nullable Resistor shuntResistor;
    private final ElectricalLoad outputLoad;
    private final VoltageSource outputSource;

    private Mode mode = Mode.VOLTAGE;
    private DirectionMode directionMode = DirectionMode.BOTH;
    private double lowValue = 0.0;
    private double highValue = SensorScaling.SVU;

    private double measuredValue = 0.0;
    private double outputVoltage = 0.0;
    private double inputVoltage = 0.0;
    private double inputCurrent = 0.0;
    private @Nullable Simulator attachedSimulator;

    public ElectricalSensorCore(boolean voltageOnly) {
        this.voltageOnly = voltageOnly;
        this.aLoad = new ElectricalLoad();
        this.aLoad.setSerialResistance(SensorScaling.SHUNT_SERIES_RESISTANCE);

        if (!voltageOnly) {
            this.bLoad = new ElectricalLoad();
            this.bLoad.setSerialResistance(SensorScaling.SHUNT_SERIES_RESISTANCE);
            this.shuntResistor = new Resistor(aLoad, bLoad);
            this.shuntResistor.setResistance(SensorScaling.SHUNT_SERIES_RESISTANCE);
        } else {
            this.bLoad = null;
            this.shuntResistor = null;
        }

        this.outputLoad = new ElectricalLoad();
        this.outputLoad.setSerialResistance(SensorScaling.SIGNAL_SERIES_RESISTANCE);
        this.outputSource = new VoltageSource("electrical_sensor_out", outputLoad, null);
        this.outputSource.setVoltage(0.0);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(aLoad);
        if (bLoad != null) {
            simulator.addElectricalLoad(bLoad);
        }
        if (shuntResistor != null) {
            simulator.addElectricalComponent(shuntResistor);
        }
        simulator.addElectricalLoad(outputLoad);
        simulator.addElectricalComponent(outputSource);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeElectricalComponent(outputSource);
        target.removeElectricalLoad(outputLoad);
        if (shuntResistor != null) {
            target.removeElectricalComponent(shuntResistor);
        }
        if (bLoad != null) {
            target.removeElectricalLoad(bLoad);
        }
        target.removeElectricalLoad(aLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void preSimulatorStep(double dtSeconds) {
        double target = computeOutputVoltage();
        outputSource.setVoltage(target);
    }

    public void postSimulatorStep(double dtSeconds) {
        double ua = aLoad.getVoltage();
        this.inputVoltage = Double.isFinite(ua) ? ua : 0.0;
        if (shuntResistor != null) {
            double i = shuntResistor.getCurrent();
            this.inputCurrent = Double.isFinite(i) ? i : 0.0;
        } else {
            double i = aLoad.getCurrent();
            this.inputCurrent = Double.isFinite(i) ? i : 0.0;
        }
        this.measuredValue = computeMeasuredPhysicalValue();
        double uOut = outputLoad.getVoltage();
        this.outputVoltage = Double.isFinite(uOut) ? uOut : computeOutputVoltage();
        outputSource.setVoltage(SensorScaling.scaleToSignalVoltage(this.measuredValue, lowValue, highValue));
    }

    private double computeOutputVoltage() {
        return SensorScaling.scaleToSignalVoltage(computeMeasuredPhysicalValue(), lowValue, highValue);
    }

    private double computeMeasuredPhysicalValue() {
        double ua = Double.isFinite(aLoad.getVoltage()) ? aLoad.getVoltage() : 0.0;
        if (voltageOnly || mode == Mode.VOLTAGE || shuntResistor == null) {
            return ua;
        }
        double current = shuntResistor.getCurrent();
        if (!Double.isFinite(current)) {
            current = 0.0;
        }
        double raw = mode == Mode.CURRENT ? current : current * ua;
        return switch (directionMode) {
            case BOTH -> Math.abs(raw);
            case A_TO_B -> raw;
            case B_TO_A -> -raw;
        };
    }

    public boolean isVoltageOnly() {
        return voltageOnly;
    }

    public ElectricalLoad getALoad() {
        return aLoad;
    }

    public @Nullable ElectricalLoad getBLoad() {
        return bLoad;
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode requested) {
        if (voltageOnly || requested == null) {
            this.mode = Mode.VOLTAGE;
        } else {
            this.mode = requested;
        }
    }

    public DirectionMode getDirectionMode() {
        return directionMode;
    }

    public void setDirectionMode(DirectionMode requested) {
        if (!voltageOnly && requested != null) {
            this.directionMode = requested;
        }
    }

    public double getLowValue() {
        return lowValue;
    }

    public double getHighValue() {
        return highValue;
    }

    public void setRange(double low, double high) {
        if (!Double.isFinite(low) || !Double.isFinite(high)) {
            return;
        }
        this.lowValue = low;
        this.highValue = SensorScaling.sanitizeHigh(low, high);
    }

    public double getMeasuredValue() {
        return measuredValue;
    }

    public double getOutputVoltage() {
        return outputVoltage;
    }

    public double getInputVoltage() {
        return inputVoltage;
    }

    public double getInputCurrent() {
        return inputCurrent;
    }
}
