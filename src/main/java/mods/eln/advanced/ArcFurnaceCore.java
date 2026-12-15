package mods.eln.advanced;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 800 V Electric Arc Furnace ({@code OldArcFurnaceDescriptor}).
 * <p>
 * Nominal parameters: {@code 800 V}, {@code 10 000 W} ({@code R = 64.0 Ohm} when active),
 * protected by {@link VoltageWatchdog} ({@code 800 V}) and {@link ThermalWatchdog} ({@code +80 C} rel).
 */
public class ArcFurnaceCore {
    public static final double NOMINAL_VOLTAGE_V = 800.0;
    public static final double NOMINAL_POWER_W = 10_000.0;
    public static final double ACTIVE_RESISTANCE_OHM = (NOMINAL_VOLTAGE_V * NOMINAL_VOLTAGE_V) / NOMINAL_POWER_W; // 64 Ohm
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double THERMAL_WARM_LIMIT_REL_C = 80.0;
    public static final double THERMAL_COOL_LIMIT_REL_C = -100.0;

    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor heaterResistor;
    private final Resistor portPullDown;
    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog voltageWatchdog;

    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess thermalSlowProcess = this::stepThermal;
    private final IProcess slowProcess = this::stepSlow;

    private boolean active = false;
    private double recipeEnergyRequiredJ = 20_000.0;
    private double accumulatedEnergyJ = 0.0;
    private double accumulatedLossJ = 0.0;
    private double lastPowerW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public ArcFurnaceCore() {
        this(null);
    }

    public ArcFurnaceCore(DoubleSupplier watchdogRandomSupplier) {
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.heaterResistor = new Resistor(portLoad, null);
        this.heaterResistor.highImpedance();
        this.portPullDown = new Resistor(portLoad, null).pullDown();

        this.thermalLoad.set(0.01, 10.0, 4000.0);
        this.thermalLoad.setAsSlow();

        if (watchdogRandomSupplier != null) {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier);
            this.voltageWatchdog = new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier);
        } else {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature);
            this.voltageWatchdog = new VoltageWatchdog(portLoad::getVoltage);
        }
        this.thermalWatchdog.setTemperatureLimits(THERMAL_WARM_LIMIT_REL_C, THERMAL_COOL_LIMIT_REL_C);
        this.voltageWatchdog.setNominalVoltage(NOMINAL_VOLTAGE_V);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;
        updateResistor();

        simulator.addElectricalLoad(portLoad);
        simulator.addElectricalComponent(heaterResistor);
        simulator.addElectricalComponent(portPullDown);
        simulator.addThermalLoad(thermalLoad);

        simulator.addElectricalProcess(electricalProcess);
        simulator.addThermalSlowProcess(thermalSlowProcess);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeThermalSlowProcess(thermalSlowProcess);
        simulator.removeElectricalProcess(electricalProcess);
        simulator.removeThermalLoad(thermalLoad);
        simulator.removeElectricalComponent(portPullDown);
        simulator.removeElectricalComponent(heaterResistor);
        simulator.removeElectricalLoad(portLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    public void setActive(boolean active, double recipeEnergyRequiredJ) {
        this.active = active;
        if (Double.isFinite(recipeEnergyRequiredJ) && recipeEnergyRequiredJ > 0.0) {
            this.recipeEnergyRequiredJ = recipeEnergyRequiredJ;
        }
        if (!active) {
            this.accumulatedEnergyJ = 0.0;
        }
        updateResistor();
    }

    private void updateResistor() {
        if (!destroyed && active) {
            heaterResistor.setResistance(ACTIVE_RESISTANCE_OHM);
        } else {
            heaterResistor.highImpedance();
        }
    }

    private void stepElectrical(double dtSub) {
        if (destroyed || !active || dtSub <= 0.0) {
            lastPowerW = 0.0;
            return;
        }
        double v = portLoad.getVoltage();
        if (!Double.isFinite(v)) {
            lastPowerW = 0.0;
            return;
        }
        double p = (v * v) / ACTIVE_RESISTANCE_OHM;
        lastPowerW = p;
        double dE = p * dtSub;
        accumulatedEnergyJ += dE;
        accumulatedLossJ += dE * 0.08;
    }

    private void stepThermal(double dtTick) {
        if (dtTick > 0.0 && accumulatedLossJ > 0.0) {
            thermalLoad.movePowerTo(accumulatedLossJ / dtTick);
            accumulatedLossJ = 0.0;
        }
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        boolean tripped = thermalWatchdog.process(dtTick) | voltageWatchdog.process(dtTick);
        if (tripped) {
            destroyed = true;
            lastPowerW = 0.0;
            updateResistor();
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public boolean consumeCompletedRecipe() {
        if (accumulatedEnergyJ >= recipeEnergyRequiredJ) {
            accumulatedEnergyJ -= recipeEnergyRequiredJ;
            return true;
        }
        return false;
    }

    public double getProgress() {
        return recipeEnergyRequiredJ > 0.0
                ? Math.max(0.0, Math.min(1.0, accumulatedEnergyJ / recipeEnergyRequiredJ))
                : 0.0;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public double getPortVoltageV() {
        double v = portLoad.getVoltage();
        return Double.isFinite(v) ? v : 0.0;
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public double getTemperatureCelsius() {
        return PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
    }

    public double getRelativeTemperatureC() {
        return thermalLoad.getTemperature();
    }

    public void setRelativeTemperatureC(double relativeTempC) {
        if (Double.isFinite(relativeTempC)) {
            thermalLoad.temperatureCelsius = relativeTempC;
        }
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
