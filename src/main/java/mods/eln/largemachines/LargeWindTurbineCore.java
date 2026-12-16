package mods.eln.largemachines;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 200 V / 10 000 W Large Wind Turbine.
 */
public class LargeWindTurbineCore {
    public static final double NOMINAL_VOLTAGE_V = 200.0;
    public static final double MAX_POWER_W = 10_000.0;
    public static final double SOURCE_RESISTANCE_OHM = 0.4;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;

    private final ElectricalLoad internalLoad = new ElectricalLoad();
    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final VoltageSource voltageSource;
    private final Resistor seriesResistor;
    private final Resistor portPullDown;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess slowProcess = this::stepSlow;

    private double windFactor = 0.5;
    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public LargeWindTurbineCore() {
        this(null);
    }

    public LargeWindTurbineCore(DoubleSupplier watchdogRandomSupplier) {
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.voltageSource = new VoltageSource("large_wind_src", internalLoad, null);
        this.seriesResistor = new Resistor(internalLoad, portLoad).setResistance(SOURCE_RESISTANCE_OHM);
        this.portPullDown = new Resistor(portLoad, null).pullDown();
        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(portLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(NOMINAL_VOLTAGE_V);
        updateOutput();
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;
        updateOutput();

        simulator.addElectricalLoad(internalLoad);
        simulator.addElectricalLoad(portLoad);
        simulator.addElectricalComponent(voltageSource);
        simulator.addElectricalComponent(seriesResistor);
        simulator.addElectricalComponent(portPullDown);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeElectricalComponent(portPullDown);
        simulator.removeElectricalComponent(seriesResistor);
        simulator.removeElectricalComponent(voltageSource);
        simulator.removeElectricalLoad(portLoad);
        simulator.removeElectricalLoad(internalLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    public void setEnvironment(int blockY, boolean raining, boolean thundering) {
        double heightFactor = Math.max(0.2, Math.min(1.5, (blockY - 40.0) / 80.0));
        double weatherMult = thundering ? 1.4 : (raining ? 1.2 : 1.0);
        this.windFactor = Math.max(0.0, Math.min(1.0, heightFactor * weatherMult * 0.75));
        updateOutput();
    }

    public void setWindFactor(double windFactor) {
        if (Double.isFinite(windFactor)) {
            this.windFactor = Math.max(0.0, Math.min(1.0, windFactor));
            updateOutput();
        }
    }

    private void updateOutput() {
        if (destroyed || windFactor <= 0.01) {
            voltageSource.setVoltage(0.0);
        } else {
            voltageSource.setVoltage(NOMINAL_VOLTAGE_V * (0.2 + 0.8 * windFactor));
        }
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        if (voltageWatchdog.process(dtTick)) {
            destroyed = true;
            updateOutput();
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

    public double getWindFactor() {
        return windFactor;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
