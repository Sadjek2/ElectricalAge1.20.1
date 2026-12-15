package mods.eln.thermal;

import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for the Copper Thermal Cable ({@code sixnode/thermalcable} in 1.7.10).
 * <p>
 * Owns a slow {@link ThermalLoad} (compatible with all 1.20.1 thermal devices such as
 * {@link HeatFurnaceCore} and {@link mods.eln.cooling.ThermalDissipatorCore}) and a
 * {@link ThermalWatchdog} with 1.7.10 temperature limits ({@code 980 °C} rel / {@code -200 °C} rel).
 * <p>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class ThermalCableCore {
    /** Maximum relative temperature before thermal failure ({@code 1000 °C} abs - {@code 20 °C} ambient). */
    public static final double WARM_LIMIT_REL_C = 980.0;
    /** Minimum relative temperature before cryogenic failure. */
    public static final double COOL_LIMIT_REL_C = -200.0;

    /**
     * Series thermal resistance per half-block (K/W).
     * Yields {@code 2 * Rs = 0.004 K/W} per block ({@code 4 K} drop at {@code 1 kW}) while remaining
     * strictly non-oscillatory on the 20 Hz slow thermal step ({@code dt = 0.05 s}).
     */
    public static final double THERMAL_RS_K_PER_W = 0.002;

    /**
     * Parallel ambient thermal resistance (K/W), matching 1.7.10 {@code 500 °C / 10 W = 50 K/W}.
     */
    public static final double THERMAL_RP_K_PER_W = 50.0;

    /**
     * Thermal heat capacity (J/K), chosen so explicit Euler on {@code dt = 0.05 s} is strictly
     * monotonic even at a 6-way junction: {@code 0.05 * (1/50 + 6/(2*0.002)) / 100 = 0.75 < 1.0}.
     */
    public static final double THERMAL_CAPACITY_J_PER_K = 100.0;

    /** Warm copper-orange tint color (RGB) for the surface-mounted cable model. */
    public static final int TINT_COLOR_RGB = 0xD4622A;

    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ThermalWatchdog thermalWatchdog;
    private final IProcess watchdogProcess;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public ThermalCableCore() {
        this(null);
    }

    public ThermalCableCore(@Nullable DoubleSupplier watchdogRandomSupplier) {
        this.thermalLoad.set(THERMAL_RS_K_PER_W, THERMAL_RP_K_PER_W, THERMAL_CAPACITY_J_PER_K);
        this.thermalLoad.setAsSlow();

        this.thermalWatchdog = watchdogRandomSupplier != null
                ? new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier)
                : new ThermalWatchdog(thermalLoad::getTemperature);
        this.thermalWatchdog.setTemperatureLimits(WARM_LIMIT_REL_C, COOL_LIMIT_REL_C);

        this.watchdogProcess = this::stepWatchdog;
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
        simulator.addSlowProcess(watchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(watchdogProcess);
        target.removeThermalLoad(thermalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    private void stepWatchdog(double dtSeconds) {
        if (destroyed) {
            return;
        }
        if (thermalWatchdog.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ThermalWatchdog getThermalWatchdog() {
        return thermalWatchdog;
    }

    public double getTemperatureRelC() {
        return thermalLoad.getTemperature();
    }

    public double getTemperatureAbsC() {
        return PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
    }

    public void setTemperatureRelC(double relativeTempC) {
        if (Double.isFinite(relativeTempC)) {
            thermalLoad.temperatureCelsius = relativeTempC;
        }
    }

    public double getThermalPowerW() {
        return thermalLoad.getPower();
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }
}
