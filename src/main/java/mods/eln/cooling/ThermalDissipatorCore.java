package mods.eln.cooling;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for Passive and Active Thermal Dissipators.
 * <p>
 * Ported from {@code ThermalDissipatorPassiveDescriptor/Element} and
 * {@code ThermalDissipatorActiveDescriptor/Element/SlowProcess} in ElectricalAge 1.7.10.
 * <p>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class ThermalDissipatorCore {
    /**
     * Operating mode of the thermal dissipator.
     */
    public enum Mode {
        PASSIVE,
        ACTIVE
    }

    // --- Passive Thermal Dissipator (1.7.10: Small Passive Thermal Dissipator) ---
    public static final double PASSIVE_WARM_LIMIT_REL_C = 200.0;
    public static final double PASSIVE_COOL_LIMIT_REL_C = -100.0;
    public static final double PASSIVE_NOMINAL_POWER_W = 250.0;
    public static final double PASSIVE_NOMINAL_TEMP_REL_C = 30.0;
    public static final double PASSIVE_NOMINAL_TAU_S = 10.0;
    public static final double PASSIVE_NOMINAL_CONNECTION_DROP_C = 1.0;
    public static final double PASSIVE_THERMAL_C =
            PASSIVE_NOMINAL_POWER_W * PASSIVE_NOMINAL_TAU_S / PASSIVE_NOMINAL_TEMP_REL_C;
    public static final double PASSIVE_THERMAL_RP =
            PASSIVE_NOMINAL_TEMP_REL_C / PASSIVE_NOMINAL_POWER_W;
    public static final double PASSIVE_THERMAL_RS =
            PASSIVE_NOMINAL_CONNECTION_DROP_C / PASSIVE_NOMINAL_POWER_W;

    // --- Active Thermal Dissipator (1.7.10: Small Active Thermal Dissipator, 50V) ---
    public static final double ACTIVE_NOMINAL_VOLTAGE_V = 50.0;
    public static final double ACTIVE_ELECTRICAL_NOMINAL_POWER_W = 50.0;
    public static final double ACTIVE_ELECTRICAL_COOLING_POWER_W = 800.0;
    public static final double ACTIVE_PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double ACTIVE_ELECTRICAL_RP_OHM =
            ACTIVE_NOMINAL_VOLTAGE_V * ACTIVE_NOMINAL_VOLTAGE_V / ACTIVE_ELECTRICAL_NOMINAL_POWER_W;

    public static final double ACTIVE_WARM_LIMIT_REL_C = 130.0;
    public static final double ACTIVE_COOL_LIMIT_REL_C = -100.0;
    public static final double ACTIVE_PASSIVE_NOMINAL_POWER_W = 200.0;
    public static final double ACTIVE_NOMINAL_TEMP_REL_C = 30.0;
    public static final double ACTIVE_NOMINAL_TAU_S = 10.0;
    public static final double ACTIVE_NOMINAL_CONNECTION_DROP_C = 1.0;
    public static final double ACTIVE_THERMAL_C =
            (ACTIVE_PASSIVE_NOMINAL_POWER_W + ACTIVE_ELECTRICAL_COOLING_POWER_W)
                    * ACTIVE_NOMINAL_TAU_S / ACTIVE_NOMINAL_TEMP_REL_C;
    public static final double ACTIVE_THERMAL_RP =
            ACTIVE_NOMINAL_TEMP_REL_C / ACTIVE_PASSIVE_NOMINAL_POWER_W;
    public static final double ACTIVE_ELECTRICAL_TO_THERMAL_RP =
            ACTIVE_NOMINAL_TEMP_REL_C / ACTIVE_ELECTRICAL_COOLING_POWER_W;
    public static final double ACTIVE_THERMAL_RS =
            ACTIVE_NOMINAL_CONNECTION_DROP_C
                    / (ACTIVE_PASSIVE_NOMINAL_POWER_W + ACTIVE_ELECTRICAL_COOLING_POWER_W);

    private final Mode mode;
    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final double baseThermalRs;
    private final double baseThermalRp;
    private final double baseThermalC;

    @Nullable
    private final ElectricalLoad electricalLoad;
    @Nullable
    private final Resistor powerResistor;
    @Nullable
    private final VoltageWatchdog voltageWatchdog;
    @Nullable
    private final IProcess activeCoolingProcess;

    private final ThermalWatchdog thermalWatchdog;
    private final IProcess watchdogProcess;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    /**
     * Creates a thermal dissipator core in the given mode.
     */
    public ThermalDissipatorCore(Mode mode) {
        this(mode, null);
    }

    /**
     * Creates a thermal dissipator core with an optional deterministic random-factor supplier
     * for {@link ThermalWatchdog} and {@link VoltageWatchdog} (useful in unit tests).
     */
    public ThermalDissipatorCore(Mode mode, @Nullable DoubleSupplier watchdogRandomSupplier) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.thermalLoad.setAsSlow();

        if (mode == Mode.PASSIVE) {
            this.baseThermalRs = PASSIVE_THERMAL_RS;
            this.baseThermalRp = PASSIVE_THERMAL_RP;
            this.baseThermalC = PASSIVE_THERMAL_C;
            this.thermalLoad.set(baseThermalRs, baseThermalRp, baseThermalC);

            this.electricalLoad = null;
            this.powerResistor = null;
            this.voltageWatchdog = null;
            this.activeCoolingProcess = null;

            this.thermalWatchdog = watchdogRandomSupplier != null
                    ? new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier)
                    : new ThermalWatchdog(thermalLoad::getTemperature);
            this.thermalWatchdog.setTemperatureLimits(PASSIVE_WARM_LIMIT_REL_C, PASSIVE_COOL_LIMIT_REL_C);
        } else {
            this.baseThermalRs = ACTIVE_THERMAL_RS;
            this.baseThermalRp = ACTIVE_THERMAL_RP;
            this.baseThermalC = ACTIVE_THERMAL_C;
            this.thermalLoad.set(baseThermalRs, baseThermalRp, baseThermalC);

            this.electricalLoad = new ElectricalLoad();
            this.electricalLoad.setSerialResistance(ACTIVE_PORT_SERIES_RESISTANCE_OHM);
            this.powerResistor = new Resistor(electricalLoad, null)
                    .setResistance(ACTIVE_ELECTRICAL_RP_OHM);

            this.thermalWatchdog = watchdogRandomSupplier != null
                    ? new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier)
                    : new ThermalWatchdog(thermalLoad::getTemperature);
            this.thermalWatchdog.setTemperatureLimits(ACTIVE_WARM_LIMIT_REL_C, ACTIVE_COOL_LIMIT_REL_C);

            this.voltageWatchdog = watchdogRandomSupplier != null
                    ? new VoltageWatchdog(electricalLoad::getVoltage, watchdogRandomSupplier)
                    : new VoltageWatchdog(electricalLoad::getVoltage);
            this.voltageWatchdog.setNominalVoltage(ACTIVE_NOMINAL_VOLTAGE_V);

            this.activeCoolingProcess = this::stepActiveCooling;
        }

        this.watchdogProcess = this::stepWatchdogs;
    }

    /**
     * Registers all owned loads, components, and processes into {@code simulator}
     * after verifying thermal integration stability via {@link Simulator#checkThermalLoad}.
     */
    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }

        simulator.checkThermalLoad(baseThermalRs, baseThermalRp, baseThermalC);
        if (mode == Mode.ACTIVE) {
            double nominalActiveRp = 1.0 / (1.0 / baseThermalRp + 1.0 / ACTIVE_ELECTRICAL_TO_THERMAL_RP);
            simulator.checkThermalLoad(baseThermalRs, nominalActiveRp, baseThermalC);
        }

        attachedSimulator = simulator;
        simulator.addThermalLoad(thermalLoad);

        if (mode == Mode.ACTIVE) {
            simulator.addElectricalLoad(electricalLoad);
            simulator.addElectricalComponent(powerResistor);
            simulator.addThermalSlowProcess(activeCoolingProcess);
        }

        simulator.addSlowProcess(watchdogProcess);
    }

    /**
     * Unregisters all owned loads, components, and processes from {@code simulator}.
     */
    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(watchdogProcess);

        if (mode == Mode.ACTIVE) {
            simulator.removeThermalSlowProcess(activeCoolingProcess);
            simulator.removeElectricalComponent(powerResistor);
            simulator.removeElectricalLoad(electricalLoad);
        }

        simulator.removeThermalLoad(thermalLoad);

        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void stepActiveCooling(double dtSeconds) {
        if (powerResistor == null) {
            return;
        }
        double poweredFactor = getPoweredFactor();
        double effectiveRp = 1.0 / (1.0 / baseThermalRp + poweredFactor / ACTIVE_ELECTRICAL_TO_THERMAL_RP);
        thermalLoad.setRp(effectiveRp);
    }

    private void stepWatchdogs(double dtSeconds) {
        if (destroyed) {
            return;
        }
        boolean tripped = thermalWatchdog.process(dtSeconds);
        if (voltageWatchdog != null) {
            tripped |= voltageWatchdog.process(dtSeconds);
        }
        if (tripped) {
            destroyed = true;
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public Mode getMode() {
        return mode;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    @Nullable
    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    @Nullable
    public Resistor getPowerResistor() {
        return powerResistor;
    }

    public double getVoltage() {
        return electricalLoad != null ? electricalLoad.getVoltage() : 0.0;
    }

    public double getCurrent() {
        return powerResistor != null ? powerResistor.getCurrent() : 0.0;
    }

    public double getElectricalPower() {
        if (powerResistor == null) {
            return 0.0;
        }
        double power = powerResistor.getPower();
        return Double.isFinite(power) ? power : 0.0;
    }

    /**
     * Returns the fan power factor {@code P / P_nom = (U / U_nom)^2} for active mode, or 0 for passive.
     */
    public double getPoweredFactor() {
        if (mode != Mode.ACTIVE || powerResistor == null) {
            return 0.0;
        }
        double power = powerResistor.getPower();
        if (!Double.isFinite(power) || power <= 0.0) {
            return 0.0;
        }
        return power / ACTIVE_ELECTRICAL_NOMINAL_POWER_W;
    }

    public double getEffectiveRp() {
        return thermalLoad.Rp;
    }

    public double getTemperatureCelsius() {
        return thermalLoad.getTemperature();
    }

    public void setTemperatureCelsius(double temperatureRelC) {
        if (Double.isFinite(temperatureRelC)) {
            thermalLoad.temperatureCelsius = temperatureRelC;
        }
    }

    public double getThermalPower() {
        return thermalLoad.getPower();
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public boolean isDestroyed() {
        return destroyed;
    }
}
