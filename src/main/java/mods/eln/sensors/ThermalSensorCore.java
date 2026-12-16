package mods.eln.sensors;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

/**
 * Pure Java 17 simulation core for {@code temperature_sensor} ({@code temperatureOnly = true})
 * and {@code thermal_sensor} ({@code temperatureOnly = false}).
 * <p>
 * Ports 1.7.10 {@code ThermalSensorElement} + {@code ThermalSensorProcess}:
 * <ul>
 *   <li>Uses a slow {@link ThermalLoad} compatible with all ELN 1.20.1 thermal devices
 *       ({@code Rs = 0.002 K/W}, {@code Rp = 50 K/W}, {@code C = 100 J/K}).</li>
 *   <li>Measures absolute temperature ({@code thermalLoad.getTemperature() + 20 °C}) or conducted thermal power (W).</li>
 *   <li>Outputs an analog 0..5 V signal on {@code outputLoad} (forward) via {@link VoltageSource}.</li>
 * </ul>
 */
public class ThermalSensorCore {
    public enum Mode {
        POWER,
        TEMPERATURE
    }

    public static final double THERMAL_RS_K_PER_W = 0.002;
    public static final double THERMAL_RP_K_PER_W = 50.0;
    public static final double THERMAL_CAPACITY_J_PER_K = 100.0;

    private final boolean temperatureOnly;
    private final ThermalLoad thermalLoad;
    private final ElectricalLoad outputLoad;
    private final VoltageSource outputSource;

    private Mode mode = Mode.TEMPERATURE;
    private double lowValue = 0.0;
    private double highValue = 100.0;

    private double measuredValue = PhysicalConstant.ambientTemperatureCelsius;
    private double outputVoltage = 0.0;
    private @Nullable Simulator attachedSimulator;

    public ThermalSensorCore(boolean temperatureOnly) {
        this.temperatureOnly = temperatureOnly;
        this.thermalLoad = new ThermalLoad();
        this.thermalLoad.set(THERMAL_RS_K_PER_W, THERMAL_RP_K_PER_W, THERMAL_CAPACITY_J_PER_K);
        this.thermalLoad.setAsSlow();

        this.outputLoad = new ElectricalLoad();
        this.outputLoad.setSerialResistance(SensorScaling.SIGNAL_SERIES_RESISTANCE);
        this.outputSource = new VoltageSource("thermal_sensor_out", outputLoad, null);
        this.outputSource.setVoltage(SensorScaling.scaleToSignalVoltage(measuredValue, lowValue, highValue));
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.checkThermalLoad(THERMAL_RS_K_PER_W, THERMAL_RP_K_PER_W, THERMAL_CAPACITY_J_PER_K);
        simulator.addThermalLoad(thermalLoad);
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
        target.removeThermalLoad(thermalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void preSimulatorStep(double dtSeconds) {
        outputSource.setVoltage(SensorScaling.scaleToSignalVoltage(computeMeasuredValue(), lowValue, highValue));
    }

    public void postSimulatorStep(double dtSeconds) {
        this.measuredValue = computeMeasuredValue();
        double uOut = outputLoad.getVoltage();
        this.outputVoltage = Double.isFinite(uOut)
                ? uOut
                : SensorScaling.scaleToSignalVoltage(this.measuredValue, lowValue, highValue);
        outputSource.setVoltage(SensorScaling.scaleToSignalVoltage(this.measuredValue, lowValue, highValue));
    }

    private double computeMeasuredValue() {
        if (temperatureOnly || mode == Mode.TEMPERATURE) {
            double relT = thermalLoad.getTemperature();
            return (Double.isFinite(relT) ? relT : 0.0) + PhysicalConstant.ambientTemperatureCelsius;
        }
        double power = thermalLoad.getPower();
        return Double.isFinite(power) ? power : 0.0;
    }

    public boolean isTemperatureOnly() {
        return temperatureOnly;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode requested) {
        if (temperatureOnly || requested == null) {
            this.mode = Mode.TEMPERATURE;
        } else {
            this.mode = requested;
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
}
