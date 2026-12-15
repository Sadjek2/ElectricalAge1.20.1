package mods.eln.advanced;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 200 V / 1500 W AutoMiner.
 * Accumulates electrical energy toward mining the next block beneath the rig.
 */
public class AutoMinerCore {
    public static final double NOMINAL_VOLTAGE_V = 200.0;
    public static final double NOMINAL_POWER_W = 1500.0;
    public static final double ACTIVE_RESISTANCE_OHM = (NOMINAL_VOLTAGE_V * NOMINAL_VOLTAGE_V) / NOMINAL_POWER_W;
    public static final double ENERGY_PER_BLOCK_J = 3000.0;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;

    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor motorResistor;
    private final Resistor portPullDown;
    private final VoltageWatchdog voltageWatchdog;

    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess slowProcess = this::stepSlow;

    private boolean enabled = true;
    private double accumulatedEnergyJ = 0.0;
    private double lastPowerW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public AutoMinerCore() {
        this(null);
    }

    public AutoMinerCore(DoubleSupplier watchdogRandomSupplier) {
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.motorResistor = new Resistor(portLoad, null).setResistance(ACTIVE_RESISTANCE_OHM);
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
        simulator.addElectricalComponent(motorResistor);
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
        simulator.removeElectricalComponent(motorResistor);
        simulator.removeElectricalLoad(portLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        updateResistor();
    }

    public boolean isEnabled() {
        return enabled;
    }

    private void updateResistor() {
        if (!destroyed && enabled) {
            motorResistor.setResistance(ACTIVE_RESISTANCE_OHM);
        } else {
            motorResistor.highImpedance();
        }
    }

    private void stepElectrical(double dtSub) {
        if (destroyed || !enabled || dtSub <= 0.0) {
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
        accumulatedEnergyJ = Math.min(ENERGY_PER_BLOCK_J * 2.0, accumulatedEnergyJ + p * dtSub);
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

    public boolean tryConsumeMineEnergy() {
        if (accumulatedEnergyJ >= ENERGY_PER_BLOCK_J) {
            accumulatedEnergyJ -= ENERGY_PER_BLOCK_J;
            return true;
        }
        return false;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public double getPortVoltageV() {
        double v = portLoad.getVoltage();
        return Double.isFinite(v) ? v : 0.0;
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public double getAccumulatedEnergyJ() {
        return accumulatedEnergyJ;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
