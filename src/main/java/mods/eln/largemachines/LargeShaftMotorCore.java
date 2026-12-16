package mods.eln.largemachines;

import mods.eln.mechanical.ShaftNetwork;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 800 V / 10 000 W Large Shaft Motor.
 * Converts electrical power at 800 V into rotational kinetic energy on a {@link ShaftNetwork}.
 */
public class LargeShaftMotorCore {
    public static final double NOMINAL_VOLTAGE_V = 800.0;
    public static final double NOMINAL_POWER_W = 10_000.0;
    public static final double ACTIVE_RESISTANCE_OHM = (NOMINAL_VOLTAGE_V * NOMINAL_VOLTAGE_V) / NOMINAL_POWER_W; // 64 Ohm
    public static final double EFFICIENCY = 0.92;
    public static final double MAX_TARGET_SPEED_RAD_S = 200.0;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;

    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor motorResistor;
    private final Resistor portPullDown;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess slowProcess = this::stepSlow;

    private ShaftNetwork shaft;
    private double accumulatedMechEnergyJ = 0.0;
    private double lastPowerW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public LargeShaftMotorCore() {
        this(null);
    }

    public LargeShaftMotorCore(DoubleSupplier watchdogRandomSupplier) {
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.motorResistor = new Resistor(portLoad, null).setResistance(ACTIVE_RESISTANCE_OHM);
        this.portPullDown = new Resistor(portLoad, null).pullDown();
        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(portLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(NOMINAL_VOLTAGE_V);
    }

    public void setShaft(ShaftNetwork shaft) {
        this.shaft = shaft;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;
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

    private void stepElectrical(double dtSub) {
        if (destroyed || dtSub <= 0.0) {
            lastPowerW = 0.0;
            return;
        }
        if (shaft != null && shaft.getRads() >= MAX_TARGET_SPEED_RAD_S) {
            motorResistor.highImpedance();
            lastPowerW = 0.0;
            return;
        }
        motorResistor.setResistance(ACTIVE_RESISTANCE_OHM);
        double v = portLoad.getVoltage();
        if (Double.isFinite(v) && v != 0.0) {
            double p = (v * v) / ACTIVE_RESISTANCE_OHM;
            lastPowerW = p;
            accumulatedMechEnergyJ += p * EFFICIENCY * dtSub;
        } else {
            lastPowerW = 0.0;
        }
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        if (shaft != null && accumulatedMechEnergyJ > 0.0) {
            shaft.setEnergy(shaft.getEnergy() + accumulatedMechEnergyJ);
            accumulatedMechEnergyJ = 0.0;
        }
        if (voltageWatchdog.process(dtTick)) {
            destroyed = true;
            lastPowerW = 0.0;
            motorResistor.highImpedance();
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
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
