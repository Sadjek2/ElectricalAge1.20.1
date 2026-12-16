package mods.eln.sensors;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

/**
 * Pure Java 17 simulation core for {@code light_sensor} ({@code dayLightOnly = false})
 * and {@code daylight_sensor} ({@code dayLightOnly = true}).
 * <p>
 * Ports 1.7.10 {@code ElectricalLightSensorElement} + {@code ElectricalLightSensorSlowProcess}:
 * samples world light (0..15) every {@value #REFRESH_PERIOD_SECONDS} s and drives an analog
 * {@code 0..5 V} signal on {@code outputLoad}.
 */
public class LightSensorCore {
    public static final double REFRESH_PERIOD_SECONDS = 0.2;
    public static final int MAX_LIGHT_LEVEL = 15;

    private final boolean dayLightOnly;
    private final ElectricalLoad outputLoad;
    private final VoltageSource outputSource;

    private int lightLevel = 0;
    private double timeAccumulator = REFRESH_PERIOD_SECONDS; // sample immediately on first tick
    private double outputVoltage = 0.0;
    private @Nullable Simulator attachedSimulator;

    public LightSensorCore(boolean dayLightOnly) {
        this.dayLightOnly = dayLightOnly;
        this.outputLoad = new ElectricalLoad();
        this.outputLoad.setSerialResistance(SensorScaling.SIGNAL_SERIES_RESISTANCE);
        this.outputSource = new VoltageSource("light_sensor_out", outputLoad, null);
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

    public void detachFromSimulator(Simulator simulator) {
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

    /**
     * Advances the 0.2 s sampling timer; returns {@code true} when a world light sample is due.
     */
    public boolean shouldSampleLight(double dtSeconds) {
        timeAccumulator += Math.max(0.0, dtSeconds);
        if (timeAccumulator >= REFRESH_PERIOD_SECONDS) {
            timeAccumulator -= REFRESH_PERIOD_SECONDS;
            return true;
        }
        return false;
    }

    /**
     * Computes 1.7.10-equivalent daylight level (0..15) from sky light (after skyDarken)
     * and celestial angle in radians.
     */
    public static int computeDaylightLevel(int effectiveSkyLight, float celestialAngleRadians) {
        int level = Math.max(0, effectiveSkyLight);
        float f = celestialAngleRadians;
        if (f < (float) Math.PI) {
            f += (0.0F - f) * 0.2F;
        } else {
            f += (((float) Math.PI * 2F) - f) * 0.2F;
        }
        int adjusted = Math.round((float) level * (float) Math.cos(f));
        return Math.max(0, Math.min(MAX_LIGHT_LEVEL, adjusted));
    }

    public void setLightLevel(int lightLevel) {
        this.lightLevel = Math.max(0, Math.min(MAX_LIGHT_LEVEL, lightLevel));
        outputSource.setVoltage(targetVoltage());
    }

    public void preSimulatorStep(double dtSeconds) {
        outputSource.setVoltage(targetVoltage());
    }

    public void postSimulatorStep(double dtSeconds) {
        double uOut = outputLoad.getVoltage();
        this.outputVoltage = Double.isFinite(uOut) ? uOut : targetVoltage();
    }

    private double targetVoltage() {
        return (lightLevel / (double) MAX_LIGHT_LEVEL) * SensorScaling.SVU;
    }

    public boolean isDayLightOnly() {
        return dayLightOnly;
    }

    public ElectricalLoad getOutputLoad() {
        return outputLoad;
    }

    public int getLightLevel() {
        return lightLevel;
    }

    public double getOutputVoltage() {
        return outputVoltage;
    }
}
