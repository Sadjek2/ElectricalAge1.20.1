package mods.eln.thermal;

import mods.eln.furnace.RegulatorSpec;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for the Stone Heat Furnace ({@code transparentnode/heatfurnace} in 1.7.10).
 * <p>
 * Combines:
 * <ul>
 *     <li>Combustion model ({@code FurnaceProcess}): burns fuel energy from {@code combustibleBuffer}
 *         into {@code combustibleEnergy} (up to {@link #NOMINAL_COMBUSTIBLE_ENERGY_J}) and injects
 *         thermal power {@code (combustibleEnergy / nominalCombustibleEnergy) * nominalPower * gain}
 *         into its slow {@link ThermalLoad}.</li>
 *     <li>Upgrades: up to {@link #MAX_COMBUSTION_CHAMBERS} combustion chambers (+{@link #COMBUSTION_CHAMBER_POWER_W} W each),
 *         optional thermal insulation (scales {@code Rp} by {@code 1 / conductionFactor} and melts above {@code maxTempRelC}),
 *         and optional {@link RegulatorSpec} (On/Off 1%, On/Off 10%, Analog PID).</li>
 *     <li>External 0–5 V electrical gate control ({@code controlExternal}): reads {@code electricalCmdLoad}
 *         voltage ({@code ratio = V / 5.0}); below {@code 0.1} disables fuel intake and sets {@code gain = 0.1},
 *         otherwise enables fuel intake and sets {@code gain = clamp(ratio, 0.1, 1.0)}.</li>
 *     <li>Thermal safety via {@link ThermalWatchdog} ({@code 780 °C} rel / {@code -100 °C} rel).</li>
 * </ul>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class HeatFurnaceCore {
    // --- 1.7.10 Stone Heat Furnace constants ---
    public static final double BASE_NOMINAL_POWER_W = 4000.0;
    public static final double COMBUSTION_CHAMBER_POWER_W = 500.0;
    public static final int MAX_COMBUSTION_CHAMBERS = 8;

    /** Vanilla coal (1600 burn ticks) = 80,000 J -> 50 J per vanilla burn tick. */
    public static final double COAL_ENERGY_REFERENCE_J = 80000.0;
    public static final double ENERGY_PER_BURN_TICK_J = COAL_ENERGY_REFERENCE_J / 1600.0;
    public static final double NOMINAL_COMBUSTIBLE_ENERGY_J = COAL_ENERGY_REFERENCE_J * 2.0 / 3.0;

    public static final double GAIN_MIN = 0.1;
    public static final double GAIN_MAX = 1.0;

    /** Relative temperature limits from ThermalLoadInitializerByPowerDrop(780, -100, 10, 2). */
    public static final double WARM_LIMIT_REL_C = 780.0;
    public static final double COOL_LIMIT_REL_C = -100.0;
    public static final double HEATING_TAU_S = 10.0;

    public static final double BASE_THERMAL_C = BASE_NOMINAL_POWER_W * HEATING_TAU_S / WARM_LIMIT_REL_C;
    public static final double BASE_THERMAL_RP = WARM_LIMIT_REL_C / BASE_NOMINAL_POWER_W;
    /**
     * Series thermal resistance (K/W) tuned for unconditional non-oscillatory stability on
     * the 20 Hz slow thermal step ({@code dt = 0.05 s}) when connected to {@link ThermalCableCore}
     * ({@code 0.002 K/W}) or {@link mods.eln.cooling.ThermalDissipatorCore}.
     */
    public static final double THERMAL_RS = 0.002;

    /** External 5V signal input nominal voltage (1.7.10 SVU = 5.0 V). */
    public static final double EXTERNAL_SIGNAL_NOMINAL_V = 5.0;
    public static final double SIGNAL_PORT_SERIES_RESISTANCE_OHM = 0.0125;

    /** Working point and Analog PID gains from 1.7.10 HeatFurnaceElement.computeInventory(). */
    public static final double REGULATOR_WORKING_POINT_C = 500.0;
    public static final double ANALOG_P = 10.0;
    public static final double ANALOG_I = 0.1;
    public static final double ANALOG_D = 0.1;
    public static final double MIN_TARGET_TEMP_REL_C = 0.0;
    public static final double MAX_TARGET_TEMP_REL_C = 750.0;

    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ElectricalLoad electricalCmdLoad = new ElectricalLoad();
    private final Resistor cmdPullDown;
    private final ThermalWatchdog thermalWatchdog;

    private final IProcess thermalStepProcess;
    private final IProcess slowStepProcess;

    private double nominalPowerW = BASE_NOMINAL_POWER_W;
    private int combustionChamberCount = 0;

    private double combustibleEnergyJ = 0.0;
    private double combustibleBufferJ = 0.0;
    private double gain = GAIN_MIN;
    private double lastPowerW = 0.0;

    private boolean takeFuel = false;
    private boolean controlExternal = false;

    // Regulator state
    private RegulatorSpec regulatorSpec = RegulatorSpec.NONE;
    private double targetTempRelC = 0.0;
    private double errorIntegrated = 0.0;
    private double hitLast = 0.0;
    private boolean regulatorBoot = true;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public HeatFurnaceCore() {
        this(null);
    }

    public HeatFurnaceCore(@Nullable DoubleSupplier watchdogRandomSupplier) {
        this.thermalLoad.set(THERMAL_RS, BASE_THERMAL_RP, BASE_THERMAL_C);
        this.thermalLoad.setAsSlow();

        this.electricalCmdLoad.setSerialResistance(SIGNAL_PORT_SERIES_RESISTANCE_OHM);
        this.cmdPullDown = new Resistor(electricalCmdLoad, null).pullDown();

        this.thermalWatchdog = watchdogRandomSupplier != null
                ? new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier)
                : new ThermalWatchdog(thermalLoad::getTemperature);
        this.thermalWatchdog.setTemperatureLimits(WARM_LIMIT_REL_C, COOL_LIMIT_REL_C);

        this.thermalStepProcess = this::stepThermal;
        this.slowStepProcess = this::stepSlow;
    }

    /**
     * Converts vanilla furnace burn time (ticks) into thermal fuel energy in Joules.
     * Coal (1600 ticks) yields {@code 80,000 J}.
     */
    public static double getFuelEnergyJ(int burnTicks) {
        if (burnTicks <= 0) {
            return 0.0;
        }
        return burnTicks * ENERGY_PER_BURN_TICK_J;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.checkThermalLoad(THERMAL_RS, BASE_THERMAL_RP, BASE_THERMAL_C);
        simulator.addThermalLoad(thermalLoad);
        simulator.addElectricalLoad(electricalCmdLoad);
        simulator.addElectricalComponent(cmdPullDown);
        simulator.addThermalSlowProcess(thermalStepProcess);
        simulator.addSlowProcess(slowStepProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(slowStepProcess);
        target.removeThermalSlowProcess(thermalStepProcess);
        target.removeElectricalComponent(cmdPullDown);
        target.removeElectricalLoad(electricalCmdLoad);
        target.removeThermalLoad(thermalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    private void stepThermal(double dtSeconds) {
        if (dtSeconds <= 0.0) {
            return;
        }
        stepRegulator(dtSeconds);

        double powerW = computeCurrentPowerW();
        double energyConsumed = Math.min(combustibleEnergyJ, powerW * dtSeconds);
        if (energyConsumed < 0.0 || !Double.isFinite(energyConsumed)) {
            energyConsumed = 0.0;
        }
        combustibleEnergyJ -= energyConsumed;
        if (combustibleEnergyJ < 0.0) {
            combustibleEnergyJ = 0.0;
        }
        double injectedPowerW = energyConsumed / dtSeconds;
        lastPowerW = injectedPowerW;
        if (injectedPowerW > 0.0) {
            thermalLoad.movePowerTo(injectedPowerW);
        }
    }

    private void stepRegulator(double dtSeconds) {
        if (controlExternal) {
            double ratio = electricalCmdLoad.getVoltage() / EXTERNAL_SIGNAL_NOMINAL_V;
            if (!Double.isFinite(ratio) || ratio < GAIN_MIN) {
                takeFuel = false;
                setGain(GAIN_MIN);
            } else {
                takeFuel = true;
                setGain(ratio);
            }
            return;
        }

        if (regulatorSpec == RegulatorSpec.NONE) {
            // Manual mode: gain is controlled directly by the user.
            return;
        }

        double hit = thermalLoad.getTemperature();
        if (regulatorSpec.type == RegulatorSpec.Type.ON_OFF) {
            double halfHyst = regulatorSpec.hysteresis * REGULATOR_WORKING_POINT_C / 2.0;
            if (hit > targetTempRelC + halfHyst) {
                setGain(GAIN_MIN);
            } else if (hit < targetTempRelC - halfHyst) {
                setGain(GAIN_MAX);
            }
        } else if (regulatorSpec.type == RegulatorSpec.Type.ANALOG) {
            double p = ANALOG_P / REGULATOR_WORKING_POINT_C;
            double i = ANALOG_I / REGULATOR_WORKING_POINT_C;
            double d = ANALOG_D / REGULATOR_WORKING_POINT_C;

            if (regulatorBoot) {
                hitLast = hit;
                regulatorBoot = false;
            }

            double error = targetTempRelC - hit;
            double fP = error * p;
            double cmd = fP - (hit - hitLast) * d * dtSeconds;

            errorIntegrated += error * dtSeconds * i;
            if (errorIntegrated > 1.0 - fP) {
                errorIntegrated = Math.max(0.0, 1.0 - fP);
            } else if (errorIntegrated < -1.0 + fP) {
                errorIntegrated = Math.min(0.0, -1.0 + fP);
            }

            cmd += errorIntegrated;
            setGain(cmd);
            hitLast = hit;
        }
    }

    private void stepSlow(double dtSeconds) {
        refillActiveCombustionFromBuffer();

        if (!destroyed && thermalWatchdog.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    /**
     * Transfers fuel energy from {@link #combustibleBufferJ} into the active combustion chamber
     * {@link #combustibleEnergyJ} up to {@link #NOMINAL_COMBUSTIBLE_ENERGY_J}.
     */
    public void refillActiveCombustionFromBuffer() {
        if (combustibleBufferJ <= 0.0) {
            return;
        }
        double capacityLeft = NOMINAL_COMBUSTIBLE_ENERGY_J - combustibleEnergyJ;
        if (capacityLeft <= 0.0) {
            return;
        }
        double transfer = Math.min(combustibleBufferJ, capacityLeft);
        combustibleEnergyJ += transfer;
        combustibleBufferJ -= transfer;
    }

    /**
     * @return {@code true} if fuel intake is enabled and total stored fuel energy is below
     *         {@link #NOMINAL_COMBUSTIBLE_ENERGY_J}.
     */
    public boolean canAcceptFuel() {
        return takeFuel && (combustibleEnergyJ + combustibleBufferJ) < NOMINAL_COMBUSTIBLE_ENERGY_J;
    }

    /**
     * Adds fuel energy (Joules) into the fuel buffer and immediately tops up active combustion.
     *
     * @return {@code true} if fuel was accepted.
     */
    public boolean feedFuelEnergyJ(double energyJ) {
        if (energyJ <= 0.0 || !Double.isFinite(energyJ) || !canAcceptFuel()) {
            return false;
        }
        combustibleBufferJ += energyJ;
        refillActiveCombustionFromBuffer();
        return true;
    }

    /**
     * Updates the number of installed Combustion Chamber upgrades ({@code 0..8}),
     * updating {@code nominalPowerW = 4000 + 500 * count}.
     */
    public void setCombustionChamberCount(int count) {
        int clamped = Math.max(0, Math.min(MAX_COMBUSTION_CHAMBERS, count));
        this.combustionChamberCount = clamped;
        this.nominalPowerW = BASE_NOMINAL_POWER_W + COMBUSTION_CHAMBER_POWER_W * clamped;
    }

    /**
     * Applies thermal insulation to {@code thermalLoad.Rp}.
     *
     * @param conductionFactor conduction multiplier ({@code 1.0} = no insulation, {@code 0.5} = insulated)
     * @param maxTempRelC      maximum relative temperature the insulation survives before melting
     * @return {@code true} if the insulation melted (caller should consume the insulation item)
     */
    public boolean applyThermalInsulation(double conductionFactor, double maxTempRelC) {
        if (conductionFactor <= 0.0 || !Double.isFinite(conductionFactor) || conductionFactor >= 1.0
                || Double.isNaN(maxTempRelC)) {
            thermalLoad.setRp(BASE_THERMAL_RP);
            return false;
        }
        if (thermalLoad.getTemperature() > maxTempRelC) {
            thermalLoad.setRp(BASE_THERMAL_RP);
            return true;
        }
        thermalLoad.setRp(BASE_THERMAL_RP / conductionFactor);
        return false;
    }

    public void clearThermalInsulation() {
        thermalLoad.setRp(BASE_THERMAL_RP);
    }

    public void setRegulatorSpec(@Nullable RegulatorSpec spec) {
        RegulatorSpec resolved = spec != null ? spec : RegulatorSpec.NONE;
        if (resolved != this.regulatorSpec) {
            this.regulatorSpec = resolved;
            this.errorIntegrated = 0.0;
            this.hitLast = thermalLoad.getTemperature();
            this.regulatorBoot = true;
        }
    }

    public RegulatorSpec getRegulatorSpec() {
        return regulatorSpec;
    }

    public double computeCurrentPowerW() {
        if (combustibleEnergyJ <= 0.0) {
            return 0.0;
        }
        return (combustibleEnergyJ / NOMINAL_COMBUSTIBLE_ENERGY_J) * nominalPowerW * gain;
    }

    public boolean isLit() {
        return combustibleEnergyJ > 1.0 || lastPowerW > 1.0;
    }

    // --- Accessors & Mutators ---

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ElectricalLoad getElectricalCmdLoad() {
        return electricalCmdLoad;
    }

    public ThermalWatchdog getThermalWatchdog() {
        return thermalWatchdog;
    }

    public double getNominalPowerW() {
        return nominalPowerW;
    }

    public int getCombustionChamberCount() {
        return combustionChamberCount;
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public double getCombustibleEnergyJ() {
        return combustibleEnergyJ;
    }

    public void setCombustibleEnergyJ(double energyJ) {
        if (Double.isFinite(energyJ)) {
            this.combustibleEnergyJ = Math.max(0.0, Math.min(NOMINAL_COMBUSTIBLE_ENERGY_J, energyJ));
        }
    }

    public double getCombustibleBufferJ() {
        return combustibleBufferJ;
    }

    public void setCombustibleBufferJ(double bufferJ) {
        if (Double.isFinite(bufferJ)) {
            this.combustibleBufferJ = Math.max(0.0, bufferJ);
        }
    }

    public double getGain() {
        return gain;
    }

    public void setGain(double gain) {
        if (!Double.isFinite(gain)) {
            return;
        }
        this.gain = Math.max(GAIN_MIN, Math.min(GAIN_MAX, gain));
    }

    public double getTargetTempRelC() {
        return targetTempRelC;
    }

    public void setTargetTempRelC(double targetTempRelC) {
        if (!Double.isFinite(targetTempRelC)) {
            return;
        }
        this.targetTempRelC = Math.max(MIN_TARGET_TEMP_REL_C, Math.min(MAX_TARGET_TEMP_REL_C, targetTempRelC));
    }

    public boolean isTakeFuel() {
        return takeFuel;
    }

    public void setTakeFuel(boolean takeFuel) {
        this.takeFuel = takeFuel;
    }

    public boolean isControlExternal() {
        return controlExternal;
    }

    public void setControlExternal(boolean controlExternal) {
        if (this.controlExternal != controlExternal) {
            this.controlExternal = controlExternal;
            if (controlExternal) {
                this.targetTempRelC = 0.0;
            }
        }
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

    public double getErrorIntegrated() {
        return errorIntegrated;
    }

    public void setErrorIntegrated(double errorIntegrated) {
        if (Double.isFinite(errorIntegrated)) {
            this.errorIntegrated = errorIntegrated;
        }
    }

    public double getHitLast() {
        return hitLast;
    }

    public void setHitLast(double hitLast) {
        if (Double.isFinite(hitLast)) {
            this.hitLast = hitLast;
            this.regulatorBoot = false;
        }
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }
}
