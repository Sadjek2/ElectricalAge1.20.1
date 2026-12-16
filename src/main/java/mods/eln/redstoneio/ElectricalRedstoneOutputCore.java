package mods.eln.redstoneio;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;

/**
 * Pure-Java 17 simulation core for {@link ElectricalRedstoneOutputBlockEntity}.
 * Reads a 0..5 V signal voltage from {@link ElectricalLoad} (with a 1e9 Ohm pull-down resistor
 * so an open input never produces a singular MNA matrix) and converts it to a 0..15 redstone level
 * with 0.2 s rate-limiting matching 1.7.10 {@code ElectricalRedstoneOutputSlowProcess}.
 */
public class ElectricalRedstoneOutputCore {
    private ElectricalLoad inputLoad;
    private Resistor pullDown;
    private IProcess slowProcess;

    private int redstoneLevel = 0;
    private double inputVoltage = 0.0;
    private double current = 0.0;
    private double sleepCounter = 0.0;

    private Runnable onRedstoneChanged;

    public void setOnRedstoneChanged(Runnable onRedstoneChanged) {
        this.onRedstoneChanged = onRedstoneChanged;
    }

    public void attachToSimulator(Simulator sim) {
        inputLoad = new ElectricalLoad();
        inputLoad.setSerialResistance(RedstoneIoConstants.SIGNAL_SERIES_RESISTANCE);
        inputLoad.setVoltage(inputVoltage);

        pullDown = new Resistor(inputLoad, null).pullDown();
        slowProcess = this::tickSlowProcess;

        sim.addElectricalLoad(inputLoad);
        sim.addElectricalComponent(pullDown);
        sim.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator sim) {
        if (slowProcess != null) {
            sim.removeSlowProcess(slowProcess);
            slowProcess = null;
        }
        if (pullDown != null) {
            sim.removeElectricalComponent(pullDown);
            pullDown = null;
        }
        if (inputLoad != null) {
            sim.removeElectricalLoad(inputLoad);
            inputLoad = null;
        }
    }

    private void tickSlowProcess(double dt) {
        if (sleepCounter <= 0.0) {
            if (refreshRedstone()) {
                sleepCounter = RedstoneIoConstants.OUTPUT_REFRESH_INTERVAL_SECONDS;
            }
        } else {
            sleepCounter -= dt;
            if (sleepCounter < 0.0) {
                sleepCounter = 0.0;
            }
        }
    }

    public boolean refreshRedstone() {
        double v = getInputVoltage();
        int newValue = RedstoneIoConstants.voltageToRedstone(v);
        if (newValue != redstoneLevel) {
            redstoneLevel = newValue;
            if (onRedstoneChanged != null) {
                onRedstoneChanged.run();
            }
            return true;
        }
        return false;
    }

    public void postSimulatorStep(double dtSeconds) {
        if (inputLoad != null) {
            double v = inputLoad.getVoltage();
            double i = inputLoad.getCurrent();
            inputVoltage = Double.isFinite(v) ? v : 0.0;
            current = Double.isFinite(i) ? i : 0.0;
        }
    }

    public void loadState(int redstoneLevel, double inputVoltage) {
        this.redstoneLevel = RedstoneIoConstants.clampRedstone(redstoneLevel);
        this.inputVoltage = Double.isFinite(inputVoltage) ? inputVoltage : 0.0;
        this.sleepCounter = 0.0;
        if (inputLoad != null) {
            inputLoad.setVoltage(this.inputVoltage);
        }
    }

    public ElectricalLoad getInputLoad() {
        return inputLoad;
    }

    public int getRedstoneLevel() {
        return redstoneLevel;
    }

    public double getInputVoltage() {
        return inputLoad != null ? inputLoad.getVoltage() : inputVoltage;
    }

    public double getCurrent() {
        return inputLoad != null ? inputLoad.getCurrent() : current;
    }
}
