package mods.eln.advanced;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 800 V Experimental Teleporter.
 * Charges up to {@link #MAX_BUFFER_J} and consumes {@link #ENERGY_PER_TELEPORT_J} per teleportation.
 */
public class TeleporterCore {
    public static final double NOMINAL_VOLTAGE_V = 800.0;
    public static final double CHARGE_POWER_W = 8000.0;
    public static final double CHARGE_RESISTANCE_OHM = (NOMINAL_VOLTAGE_V * NOMINAL_VOLTAGE_V) / CHARGE_POWER_W; // 80 Ohm
    public static final double MAX_BUFFER_J = 100_000.0;
    public static final double ENERGY_PER_TELEPORT_J = 50_000.0;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;

    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor chargeResistor;
    private final Resistor portPullDown;
    private final VoltageWatchdog voltageWatchdog;

    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess slowProcess = this::stepSlow;

    private double bufferedEnergyJ = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public TeleporterCore() {
        this(null);
    }

    public TeleporterCore(DoubleSupplier watchdogRandomSupplier) {
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.chargeResistor = new Resistor(portLoad, null).setResistance(CHARGE_RESISTANCE_OHM);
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
        simulator.addElectricalComponent(chargeResistor);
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
        simulator.removeElectricalComponent(chargeResistor);
        simulator.removeElectricalLoad(portLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void updateResistor() {
        if (!destroyed && bufferedEnergyJ < MAX_BUFFER_J) {
            chargeResistor.setResistance(CHARGE_RESISTANCE_OHM);
        } else {
            chargeResistor.highImpedance();
        }
    }

    private void stepElectrical(double dtSub) {
        if (destroyed || dtSub <= 0.0 || bufferedEnergyJ >= MAX_BUFFER_J) {
            updateResistor();
            return;
        }
        double v = portLoad.getVoltage();
        if (Double.isFinite(v) && v != 0.0) {
            double p = (v * v) / CHARGE_RESISTANCE_OHM;
            bufferedEnergyJ = Math.min(MAX_BUFFER_J, bufferedEnergyJ + p * dtSub);
        }
        updateResistor();
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        if (voltageWatchdog.process(dtTick)) {
            destroyed = true;
            updateResistor();
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public boolean tryConsumeTeleportEnergy() {
        if (destroyed || bufferedEnergyJ < ENERGY_PER_TELEPORT_J) {
            return false;
        }
        bufferedEnergyJ -= ENERGY_PER_TELEPORT_J;
        updateResistor();
        return true;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public double getBufferedEnergyJ() {
        return bufferedEnergyJ;
    }

    public void setBufferedEnergyJ(double energyJ) {
        this.bufferedEnergyJ = Double.isFinite(energyJ)
                ? Math.max(0.0, Math.min(MAX_BUFFER_J, energyJ))
                : 0.0;
        updateResistor();
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
