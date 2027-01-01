package mods.eln.meters;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;

/**
 * Pure-Java 17 simulation core for {@code mods.eln.meters} devices (#29a):
 * Energy Meter, Digital Display (Nixie), Data Logger, and Voltage Alarm.
 */
public class MeterDeviceCore {
    public static final int LOGGER_CAPACITY = 60;

    private final MeterDeviceType type;
    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor loadResistor;

    private double cumulativeEnergyJ = 0.0;
    private double lastPowerW = 0.0;
    private double alarmThresholdV = 2.5;
    private double displayScale = 1.0;

    private final double[] samples = new double[LOGGER_CAPACITY];
    private int sampleIndex = 0;
    private int sampleCount = 0;
    private double sampleTimer = 0.0;

    private Simulator attachedSimulator;

    public MeterDeviceCore(MeterDeviceType type) {
        this.type = type;
        this.portLoad.setSerialResistance(0.0125);
        this.loadResistor = new Resistor(portLoad, null).setResistance(type.getInputResistanceOhm());
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(portLoad);
        simulator.addElectricalComponent(loadResistor);
        attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeElectricalComponent(loadResistor);
        target.removeElectricalLoad(portLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void stepSlow(double dtSeconds) {
        if (!Double.isFinite(dtSeconds) || dtSeconds <= 0.0) {
            return;
        }
        double v = getVoltage();
        double i = getCurrent();
        lastPowerW = Math.abs(v * i);

        if (type == MeterDeviceType.ENERGY_METER) {
            cumulativeEnergyJ += lastPowerW * dtSeconds;
        } else if (type == MeterDeviceType.DATA_LOGGER) {
            sampleTimer += dtSeconds;
            if (sampleTimer >= 1.0) {
                sampleTimer = 0.0;
                recordSample(v);
            }
        }
    }

    public void recordSample(double value) {
        if (!Double.isFinite(value)) {
            return;
        }
        samples[sampleIndex] = value;
        sampleIndex = (sampleIndex + 1) % LOGGER_CAPACITY;
        if (sampleCount < LOGGER_CAPACITY) {
            sampleCount++;
        }
    }

    public double getMinSample() {
        if (sampleCount == 0) {
            return 0.0;
        }
        double min = Double.POSITIVE_INFINITY;
        for (int i = 0; i < sampleCount; i++) {
            min = Math.min(min, samples[i]);
        }
        return min;
    }

    public double getMaxSample() {
        if (sampleCount == 0) {
            return 0.0;
        }
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < sampleCount; i++) {
            max = Math.max(max, samples[i]);
        }
        return max;
    }

    public double getAvgSample() {
        if (sampleCount == 0) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < sampleCount; i++) {
            sum += samples[i];
        }
        return sum / sampleCount;
    }

    public void clearSamples() {
        sampleIndex = 0;
        sampleCount = 0;
        sampleTimer = 0.0;
    }

    public void resetEnergy() {
        cumulativeEnergyJ = 0.0;
    }

    public boolean isAlarmActive() {
        return type == MeterDeviceType.ALARM && Math.abs(getVoltage()) >= alarmThresholdV;
    }

    public double getDisplayValue() {
        return getVoltage() * displayScale;
    }

    public void cycleDisplayScale() {
        if (displayScale < 5.0) {
            displayScale = 10.0;
        } else if (displayScale < 50.0) {
            displayScale = 100.0;
        } else {
            displayScale = 1.0;
        }
    }

    public void cycleAlarmThreshold() {
        if (alarmThresholdV < 10.0) {
            alarmThresholdV = 45.0;
        } else if (alarmThresholdV < 100.0) {
            alarmThresholdV = 190.0;
        } else if (alarmThresholdV < 400.0) {
            alarmThresholdV = 750.0;
        } else {
            alarmThresholdV = 2.5;
        }
    }

    public MeterDeviceType getType() {
        return type;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public double getVoltage() {
        double v = portLoad.getVoltage();
        return Double.isFinite(v) ? v : 0.0;
    }

    public double getCurrent() {
        double i = loadResistor.getCurrent();
        return Double.isFinite(i) ? i : 0.0;
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public double getCumulativeEnergyJ() {
        return cumulativeEnergyJ;
    }

    public double getCumulativeWh() {
        return cumulativeEnergyJ / 3600.0;
    }

    public void setCumulativeEnergyJ(double energyJ) {
        if (Double.isFinite(energyJ) && energyJ >= 0.0) {
            this.cumulativeEnergyJ = energyJ;
        }
    }

    public double getAlarmThresholdV() {
        return alarmThresholdV;
    }

    public void setAlarmThresholdV(double alarmThresholdV) {
        if (Double.isFinite(alarmThresholdV) && alarmThresholdV >= 0.0) {
            this.alarmThresholdV = alarmThresholdV;
        }
    }

    public double getDisplayScale() {
        return displayScale;
    }

    public void setDisplayScale(double displayScale) {
        if (Double.isFinite(displayScale) && displayScale > 0.0) {
            this.displayScale = displayScale;
        }
    }

    public int getSampleCount() {
        return sampleCount;
    }
}
