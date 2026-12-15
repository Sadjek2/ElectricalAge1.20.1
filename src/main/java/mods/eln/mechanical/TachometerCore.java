package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;

/**
 * Pure-Java 17 core logic for the Shaft Tachometer ({@code mechanical/Tachometer.kt} in 1.7.10).
 * <p>
 * Measures a {@link ShaftNetwork}'s angular velocity ({@code rad/s}) and outputs a proportional
 * {@code 0–5 V} analog signal scaled between {@link #minRads} and {@link #maxRads}.
 */
public class TachometerCore {
    public static final double DEFAULT_SHAFT_MASS = 0.5;
    public static final double DEFAULT_MIN_RADS = 0.0;
    public static final double DEFAULT_MAX_RADS = ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED;
    public static final double SIGNAL_MAX_VOLTAGE = 5.0;
    public static final double SIGNAL_SERIES_RESISTANCE_OHM = 0.0125;

    private final ElectricalLoad outputLoad = new ElectricalLoad();
    private final VoltageSource outputSource;
    private final Resistor outputPullDown;
    private final IProcess slowProcess;

    private ShaftNetwork shaft;
    private double minRads = DEFAULT_MIN_RADS;
    private double maxRads = DEFAULT_MAX_RADS;
    private double lastOutputVoltage = 0.0;

    public TachometerCore() {
        this.outputLoad.setSerialResistance(SIGNAL_SERIES_RESISTANCE_OHM);
        this.outputSource = new VoltageSource("TachometerOutput", outputLoad, null);
        this.outputPullDown = new Resistor(outputLoad, null).pullDown();
        this.slowProcess = dt -> updateOutput();
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.addElectricalLoad(outputLoad);
        simulator.addElectricalComponent(outputSource);
        simulator.addElectricalComponent(outputPullDown);
        simulator.addSlowPreProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeElectricalLoad(outputLoad);
        simulator.removeElectricalComponent(outputSource);
        simulator.removeElectricalComponent(outputPullDown);
        simulator.removeSlowPreProcess(slowProcess);
    }

    public void updateOutput() {
        double rads = shaft != null ? shaft.getRads() : 0.0;
        this.lastOutputVoltage = computeOutputVoltage(rads);
        this.outputSource.setVoltage(this.lastOutputVoltage);
    }

    public double computeOutputVoltage(double rads) {
        if (!Double.isFinite(rads)) {
            return 0.0;
        }
        double span = maxRads - minRads;
        if (span <= 1e-9) {
            return 0.0;
        }
        double normalized = (rads - minRads) / span;
        double clamped = Math.max(0.0, Math.min(1.0, normalized));
        return clamped * SIGNAL_MAX_VOLTAGE;
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public void setShaft(ShaftNetwork shaft) {
        this.shaft = shaft;
    }

    public ShaftNetwork getShaft() {
        return shaft;
    }

    public double getMinRads() {
        return minRads;
    }

    public double getMaxRads() {
        return maxRads;
    }

    public void setRange(double minRads, double maxRads) {
        if (Double.isFinite(minRads)) {
            this.minRads = Math.max(0.0, Math.min(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED, minRads));
        }
        if (Double.isFinite(maxRads)) {
            this.maxRads = Math.max(0.0, Math.min(ShaftNetwork.ABSOLUTE_MAXIMUM_SHAFT_SPEED, maxRads));
        }
        if (this.maxRads < this.minRads) {
            this.maxRads = this.minRads;
        }
    }

    public double getLastOutputVoltage() {
        return lastOutputVoltage;
    }
}
