package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.IRootSystemPreStepProcess;
import mods.eln.sim.mna.misc.MnaConst;

/**
 * Pure-Java 17 physical core for the Wind Turbine ({@code transparentnode/windturbine} in 1.7.10).
 * <p>
 * Models rotor aerodynamics ({@code C_p(λ)} tip-speed curve, {@code 3.0 m/s} cut-in wind, rotor inertia,
 * quadratic + bearing drag) and electrical regulation ({@code 200 V} nominal, {@code 250 V} max,
 * Thevenin droop + current limit + voltage filter + reverse-current diode guard).
 * <p>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class WindTurbineCore {
    public static final double AIR_DENSITY = 1.225;
    public static final double OPTIMAL_TIP_SPEED_RATIO = 6.0;
    public static final double MAX_POWER_COEFFICIENT = 0.36;
    public static final double CUT_IN_WIND_MS = 3.0;
    public static final double CUT_OUT_DRAG_FACTOR = 0.015;

    public static final double NOMINAL_VOLTAGE_V = 200.0;
    public static final double MAX_VOLTAGE_V = 250.0;
    public static final double NOMINAL_POWER_W = 2500.0;
    public static final double NOMINAL_WIND_MS = 12.0;
    public static final double ROTOR_RADIUS_M = 2.0;
    public static final double ROTOR_SWEPT_AREA_M2 = Math.PI * ROTOR_RADIUS_M * ROTOR_RADIUS_M;
    public static final double ROTOR_INERTIA = 40.0;
    public static final double NOMINAL_ROTOR_RADS = 36.0;
    public static final double GENERATION_EFFICIENCY = 0.90;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.005;
    public static final double REGULATOR_DROOP_RESISTANCE_OHM = 0.2;
    public static final double REGULATOR_CURRENT_LIMIT_A = 15.0;
    public static final double REGULATOR_FILTER_TIME_S = 0.5;

    private final ElectricalLoad positiveLoad = new ElectricalLoad();
    private final VoltageSource powerSource = new VoltageSource("WindTurbineSource", positiveLoad, null);
    private final IRootSystemPreStepProcess electricalPreStep;

    private double rotorRads = 0.0;
    private double environmentWindFactor = 1.0;
    private double windSpeedMs = 0.0;
    private double filteredOutputVoltage = 0.0;
    private double lastElectricalPowerW = 0.0;
    private double lastAerodynamicPowerW = 0.0;
    private double regulatorCurrentLimitRequest = 0.0;

    private Simulator attachedSimulator;

    public WindTurbineCore() {
        this.positiveLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.electricalPreStep = this::stepElectricalPre;
    }

    public static double optimalRotorRads(double windMs) {
        if (!Double.isFinite(windMs) || windMs <= 0.0) {
            return 0.0;
        }
        return Math.max(0.0, OPTIMAL_TIP_SPEED_RATIO * windMs / ROTOR_RADIUS_M);
    }

    public static double powerCoefficient(double rotorRads, double windMs) {
        if (!Double.isFinite(windMs) || !Double.isFinite(rotorRads)
                || windMs < CUT_IN_WIND_MS || rotorRads <= 0.0) {
            return 0.0;
        }
        double ratio = rotorRads * ROTOR_RADIUS_M / (windMs * OPTIMAL_TIP_SPEED_RATIO);
        if (ratio <= 0.0) {
            return 0.0;
        }
        double curve = 2.0 * ratio / (1.0 + ratio * ratio);
        return MAX_POWER_COEFFICIENT * Math.max(0.0, Math.min(1.0, curve));
    }

    public static double availableWindPower(double windMs) {
        if (!Double.isFinite(windMs) || windMs < CUT_IN_WIND_MS) {
            return 0.0;
        }
        return 0.5 * AIR_DENSITY * ROTOR_SWEPT_AREA_M2 * windMs * windMs * windMs;
    }

    public static double aerodynamicPower(double rotorRads, double windMs) {
        if (!Double.isFinite(windMs) || windMs < CUT_IN_WIND_MS) {
            return 0.0;
        }
        double windPower = availableWindPower(windMs);
        if (rotorRads <= 0.1) {
            return windPower * MAX_POWER_COEFFICIENT * 0.08;
        }
        return windPower * powerCoefficient(rotorRads, windMs);
    }

    /**
     * Computes ambient wind speed (m/s) from world elevation {@code y} and weather state.
     */
    public static double computeAmbientWindMs(double y, boolean isRaining, boolean isThundering) {
        double heightFactor = Math.max(0.4, Math.min(2.0, 0.5 + Math.max(0.0, y - 56.0) / 80.0));
        double base = 9.0 * heightFactor;
        if (isThundering) {
            base *= 1.65;
        } else if (isRaining) {
            base *= 1.30;
        }
        return base;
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
        if (simulator.mna != null) {
            simulator.mna.addProcess(electricalPreStep);
        }
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        if (target.mna != null) {
            target.mna.removeProcess(electricalPreStep);
        }
        target.removeElectricalComponent(powerSource);
        target.removeElectricalLoad(positiveLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    private void stepElectricalPre() {
        double dt = attachedSimulator != null ? attachedSimulator.electricalPeriod : 0.05;
        double noLoadVoltage = NOMINAL_VOLTAGE_V * (rotorRads / NOMINAL_ROTOR_RADS);
        noLoadVoltage = Math.max(0.0, Math.min(MAX_VOLTAGE_V, noLoadVoltage));

        SubSystem subSystem = positiveLoad.getSubSystem();
        if (subSystem == null) {
            powerSource.setVoltage(0.0);
            return;
        }

        SubSystem.Thevenin th = subSystem.getTh(positiveLoad, powerSource);
        if (Double.isNaN(th.voltage)) {
            th.voltage = 0.0;
            th.resistance = MnaConst.highImpedance;
        }

        double droopedTarget = Math.max(0.0,
                noLoadVoltage - Math.abs(powerSource.getCurrent()) * REGULATOR_DROOP_RESISTANCE_OHM);
        double commandedVoltage;
        if (th.isHighImpedance()) {
            regulatorCurrentLimitRequest = 0.0;
            commandedVoltage = droopedTarget;
        } else if (th.voltage >= droopedTarget) {
            regulatorCurrentLimitRequest = 0.0;
            commandedVoltage = th.voltage;
        } else {
            regulatorCurrentLimitRequest = REGULATOR_CURRENT_LIMIT_A;
            double currentLimitedVoltage = th.voltage + regulatorCurrentLimitRequest * th.resistance;
            commandedVoltage = Math.min(droopedTarget, currentLimitedVoltage);
        }

        if (filteredOutputVoltage <= 0.0) {
            filteredOutputVoltage = commandedVoltage;
        } else {
            double alpha = Math.max(0.0, Math.min(1.0, dt / REGULATOR_FILTER_TIME_S));
            filteredOutputVoltage += (commandedVoltage - filteredOutputVoltage) * alpha;
        }
        if (!th.isHighImpedance() && filteredOutputVoltage < th.voltage) {
            filteredOutputVoltage = th.voltage;
        }
        if (!Double.isFinite(filteredOutputVoltage) || filteredOutputVoltage < 0.0) {
            filteredOutputVoltage = 0.0;
        }
        powerSource.setVoltage(filteredOutputVoltage);
    }

    /**
     * Advances rotor dynamics for one server tick ({@code dtSeconds}).
     */
    public void stepSlow(double dtSeconds, double ambientWindMs) {
        if (!Double.isFinite(dtSeconds) || dtSeconds <= 0.0) {
            return;
        }
        double effectiveWind = Double.isFinite(ambientWindMs) && ambientWindMs > 0.0
                ? ambientWindMs * environmentWindFactor
                : 0.0;
        this.windSpeedMs = effectiveWind;

        double aeroPower = aerodynamicPower(rotorRads, effectiveWind);
        double rawElec = powerSource.getPower();
        double electricalPower = Double.isFinite(rawElec) ? Math.max(0.0, rawElec) : 0.0;
        double shaftElectricalPower = electricalPower / GENERATION_EFFICIENCY;
        double dragPower = CUT_OUT_DRAG_FACTOR * rotorRads * rotorRads + 0.15 * Math.max(rotorRads, 1.0);

        double currentEnergy = 0.5 * ROTOR_INERTIA * rotorRads * rotorRads;
        double nextEnergy = currentEnergy + (aeroPower - shaftElectricalPower - dragPower) * dtSeconds;
        if (!Double.isFinite(nextEnergy) || nextEnergy <= 0.0) {
            rotorRads = 0.0;
        } else {
            rotorRads = Math.sqrt(2.0 * nextEnergy / ROTOR_INERTIA);
        }

        lastElectricalPowerW = electricalPower;
        lastAerodynamicPowerW = aeroPower;
    }

    // --- Accessors & Mutators ---

    public ElectricalLoad getPositiveLoad() {
        return positiveLoad;
    }

    public VoltageSource getPowerSource() {
        return powerSource;
    }

    public double getRotorRads() {
        return rotorRads;
    }

    public void setRotorRads(double rotorRads) {
        if (Double.isFinite(rotorRads)) {
            this.rotorRads = Math.max(0.0, rotorRads);
        }
    }

    public double getEnvironmentWindFactor() {
        return environmentWindFactor;
    }

    public void setEnvironmentWindFactor(double factor) {
        if (Double.isFinite(factor)) {
            this.environmentWindFactor = Math.max(0.0, Math.min(1.0, factor));
        }
    }

    public double getWindSpeedMs() {
        return windSpeedMs;
    }

    public double getOutputVoltageV() {
        return positiveLoad.getVoltage();
    }

    public double getLastElectricalPowerW() {
        return lastElectricalPowerW;
    }

    public double getLastAerodynamicPowerW() {
        return lastAerodynamicPowerW;
    }

    public double getFilteredOutputVoltage() {
        return filteredOutputVoltage;
    }

    public void setFilteredOutputVoltage(double filteredOutputVoltage) {
        if (Double.isFinite(filteredOutputVoltage)) {
            this.filteredOutputVoltage = Math.max(0.0, filteredOutputVoltage);
        }
    }

    public double getRegulatorCurrentLimitRequest() {
        return regulatorCurrentLimitRequest;
    }
}
