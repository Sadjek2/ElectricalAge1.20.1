package mods.eln.redstoneio;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;

/**
 * Pure-Java 17 simulation core for {@link ElectricalRedstoneInputBlockEntity}.
 * Converts a vanilla redstone signal (0..15) into an analog 0..5 V signal voltage
 * driven by a {@link VoltageSource} on a signal {@link ElectricalLoad}.
 */
public class ElectricalRedstoneInputCore {
    private ElectricalLoad outputLoad;
    private VoltageSource voltageSource;

    private int redstoneLevel = 0;
    private double outputVoltage = 0.0;
    private double current = 0.0;

    private Runnable onSignalChanged;

    public void setOnSignalChanged(Runnable onSignalChanged) {
        this.onSignalChanged = onSignalChanged;
    }

    public void attachToSimulator(Simulator sim) {
        outputLoad = new ElectricalLoad();
        outputLoad.setSerialResistance(RedstoneIoConstants.SIGNAL_SERIES_RESISTANCE);
        outputLoad.setVoltage(outputVoltage);

        voltageSource = new VoltageSource("redstone_input", outputLoad, null);
        voltageSource.setVoltage(RedstoneIoConstants.redstoneToVoltage(redstoneLevel));

        sim.addElectricalLoad(outputLoad);
        sim.addElectricalComponent(voltageSource);
    }

    public void detachFromSimulator(Simulator sim) {
        if (voltageSource != null) {
            sim.removeElectricalComponent(voltageSource);
            voltageSource = null;
        }
        if (outputLoad != null) {
            sim.removeElectricalLoad(outputLoad);
            outputLoad = null;
        }
    }

    public boolean setRedstoneLevel(int level) {
        int clamped = RedstoneIoConstants.clampRedstone(level);
        if (clamped == this.redstoneLevel) {
            return false;
        }
        this.redstoneLevel = clamped;
        double targetVoltage = RedstoneIoConstants.redstoneToVoltage(clamped);
        if (voltageSource != null) {
            voltageSource.setVoltage(targetVoltage);
        }
        if (onSignalChanged != null) {
            onSignalChanged.run();
        }
        return true;
    }

    public void preSimulatorStep(double dtSeconds) {
        if (voltageSource != null) {
            voltageSource.setVoltage(RedstoneIoConstants.redstoneToVoltage(redstoneLevel));
        }
    }

    public void postSimulatorStep(double dtSeconds) {
        if (outputLoad != null) {
            double v = outputLoad.getVoltage();
            double i = outputLoad.getCurrent();
            outputVoltage = Double.isFinite(v) ? v : 0.0;
            current = Double.isFinite(i) ? i : 0.0;
        }
    }

    public void loadState(int redstoneLevel, double outputVoltage) {
        this.redstoneLevel = RedstoneIoConstants.clampRedstone(redstoneLevel);
        this.outputVoltage = Double.isFinite(outputVoltage) ? outputVoltage : 0.0;
        if (outputLoad != null) {
            outputLoad.setVoltage(this.outputVoltage);
        }
        if (voltageSource != null) {
            voltageSource.setVoltage(RedstoneIoConstants.redstoneToVoltage(this.redstoneLevel));
        }
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public int getRedstoneLevel() {
        return redstoneLevel;
    }

    public double getOutputVoltage() {
        return outputLoad != null ? outputLoad.getVoltage() : outputVoltage;
    }

    public double getCurrent() {
        return outputLoad != null ? outputLoad.getCurrent() : current;
    }
}
