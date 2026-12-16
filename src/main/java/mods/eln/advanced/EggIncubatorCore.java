package mods.eln.advanced;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 50 V / 200 W Egg Incubator.
 */
public class EggIncubatorCore {
    public static final double NOMINAL_VOLTAGE_V = 50.0;
    public static final double NOMINAL_POWER_W = 200.0;
    public static final double ACTIVE_RESISTANCE_OHM = (NOMINAL_VOLTAGE_V * NOMINAL_VOLTAGE_V) / NOMINAL_POWER_W; // 12.5 Ohm
    public static final double ENERGY_PER_EGG_J = 2000.0;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;

    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor heaterResistor;
    private final Resistor portPullDown;
    private final VoltageWatchdog voltageWatchdog;

    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess slowProcess = this::stepSlow;

    private boolean hasEggs = false;
    private double accumulatedEnergyJ = 0.0;
    private double lastPowerW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public EggIncubatorCore() {
        this(null);
    }

    public EggIncubatorCore(DoubleSupplier watchdogRandomSupplier) {
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.heaterResistor = new Resistor(portLoad, null);
        this.heaterResistor.highImpedance();
        this.portPullDown = new Resistor(portLoad, null).pullDown();
        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(portLoad::getVoltage);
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
        simulator.addElectricalProcess(electricalProcess);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeElectricalProcess(electricalProcess);
        simulator.removeElectricalComponent(portPullDown);
        simulator.removeElectricalComponent(heaterResistor);
        simulator.removeElectricalLoad(portLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    public void setHasEggs(boolean hasEggs) {
        this.hasEggs = hasEggs;
        if (!hasEggs) {
            this.accumulatedEnergyJ = 0.0;
        }
        updateResistor();
    }

    private void updateResistor() {
        if (!destroyed && hasEggs) {
            heaterResistor.setResistance(ACTIVE_RESISTANCE_OHM);
        } else {
            heaterResistor.highImpedance();
        }
    }

    private void stepElectrical(double dtSub) {
        if (destroyed || !hasEggs || dtSub <= 0.0) {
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
        accumulatedEnergyJ += p * dtSub;
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        if (voltageWatchdog.process(dtTick)) {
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

    public boolean tryConsumeHatchedEgg() {
        if (accumulatedEnergyJ >= ENERGY_PER_EGG_J) {
            accumulatedEnergyJ -= ENERGY_PER_EGG_J;
            return true;
        }
        return false;
    }

    public double getProgress() {
        return Math.max(0.0, Math.min(1.0, accumulatedEnergyJ / ENERGY_PER_EGG_J));
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
