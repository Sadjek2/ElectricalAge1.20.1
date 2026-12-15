package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.PowerSource;

/**
 * Pure-Java 17 physical core for the Water Turbine ({@code transparentnode/waterturbine} in 1.7.10).
 * <p>
 * Generates {@code 30 W} nominal LV power (up to {@code 50 V}) when placed above flowing water,
 * modulated by tidal time-of-day oscillations and rain/thunder weather, smoothed by a 2-second filter.
 * <p>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class WaterTurbineCore {
    public static final double NOMINAL_POWER_W = 30.0;
    public static final double MAX_VOLTAGE_V = 50.0;
    public static final double MAX_CURRENT_A = 3.0;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double FILTER_TAU_S = 2.0;

    private final ElectricalLoad positiveLoad = new ElectricalLoad();
    private final PowerSource powerSource = new PowerSource("WaterTurbineSource", positiveLoad);

    private double filteredPowerW = 0.0;
    private double lastWaterFactor = 0.0;

    private Simulator attachedSimulator;

    public WaterTurbineCore() {
        this.positiveLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.powerSource.setMaximums(MAX_VOLTAGE_V, MAX_CURRENT_A);
    }

    /**
     * Computes water power multiplier:
     * <ul>
     *     <li>{@code < 0.0} when no water is present (decays output);</li>
     *     <li>{@code 0.0} for still water source (no current);</li>
     *     <li>{@code > 0.0} for flowing water, scaled by tidal cycle and weather.</li>
     * </ul>
     */
    public static double computeWaterFactor(
            boolean isWater,
            boolean isFlowing,
            long dayTimeTicks,
            boolean isRaining,
            boolean isThundering
    ) {
        if (!isWater) {
            return -1.0;
        }
        if (!isFlowing) {
            return 0.0;
        }
        double timeFrac = ((dayTimeTicks % 24000L) + 24000L) % 24000L / 24000.0;
        double timeFactor = 1.0 + 0.2 * Math.sin((timeFrac - 0.20) * Math.PI * 2.0);
        double weatherBonus = isThundering ? 1.0 : (isRaining ? 0.5 : 0.0);
        double weatherFactor = 1.0 + weatherBonus * 2.0;
        return timeFactor * weatherFactor;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(positiveLoad);
        simulator.addElectricalComponent(powerSource);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeElectricalComponent(powerSource);
        target.removeElectricalLoad(positiveLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    /**
     * Advances filtered power output for {@code dtSeconds} given {@code waterFactor}.
     */
    public void stepSlow(double dtSeconds, double waterFactor) {
        if (!Double.isFinite(dtSeconds) || dtSeconds <= 0.0 || !Double.isFinite(waterFactor)) {
            return;
        }
        this.lastWaterFactor = waterFactor;
        if (waterFactor < 0.0) {
            double decay = Math.max(0.0, 1.0 - 0.5 * dtSeconds);
            filteredPowerW *= decay;
        } else {
            double targetW = waterFactor * NOMINAL_POWER_W;
            double alpha = Math.max(0.0, Math.min(1.0, dtSeconds / FILTER_TAU_S));
            filteredPowerW += (targetW - filteredPowerW) * alpha;
        }
        if (!Double.isFinite(filteredPowerW) || filteredPowerW < 0.0) {
            filteredPowerW = 0.0;
        }
        powerSource.setPower(filteredPowerW);
        powerSource.setMaximums(MAX_VOLTAGE_V, MAX_CURRENT_A);
    }

    // --- Accessors & Mutators ---

    public ElectricalLoad getPositiveLoad() {
        return positiveLoad;
    }

    public PowerSource getPowerSource() {
        return powerSource;
    }

    public double getFilteredPowerW() {
        return filteredPowerW;
    }

    public void setFilteredPowerW(double filteredPowerW) {
        if (Double.isFinite(filteredPowerW)) {
            this.filteredPowerW = Math.max(0.0, filteredPowerW);
            this.powerSource.setPower(this.filteredPowerW);
        }
    }

    public double getLastWaterFactor() {
        return lastWaterFactor;
    }

    public double getOutputVoltageV() {
        return positiveLoad.getVoltage();
    }

    public double getActualPowerW() {
        double p = powerSource.getPower();
        return Double.isFinite(p) ? Math.max(0.0, p) : 0.0;
    }
}
