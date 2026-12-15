package mods.eln.largemachines;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the 51.2 kV Grid Switch ({@code gridnode/GridSwitch.kt}).
 * Connects {@link #leftLoad} and {@link #rightLoad} via a {@link ResistorSwitch},
 * controlled manually or via the {@code 0..5 V} {@link #signalLoad} port.
 */
public class GridSwitchCore {
    public static final double NOMINAL_GRID_VOLTAGE_V = 51_200.0;
    public static final double CLOSED_RESISTANCE_OHM = 0.05;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double SIGNAL_THRESHOLD_V = 2.5;

    private final ElectricalLoad leftLoad = new ElectricalLoad();
    private final ElectricalLoad rightLoad = new ElectricalLoad();
    private final ElectricalLoad signalLoad = new ElectricalLoad();

    private final ResistorSwitch mainSwitch;
    private final Resistor leftPullDown;
    private final Resistor rightPullDown;
    private final Resistor signalPullDown;

    private final VoltageWatchdog leftWatchdog;
    private final VoltageWatchdog rightWatchdog;
    private final IProcess slowProcess = this::stepSlow;

    private boolean manualClosed = true;
    private boolean signalControlEnabled = false;
    private boolean closed = true;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public GridSwitchCore() {
        this(null);
    }

    public GridSwitchCore(DoubleSupplier watchdogRandomSupplier) {
        this.leftLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.rightLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.signalLoad.setSerialResistance(0.01);

        this.mainSwitch = new ResistorSwitch("grid_switch", leftLoad, rightLoad);
        this.mainSwitch.setResistance(CLOSED_RESISTANCE_OHM);
        this.mainSwitch.setState(true);

        this.leftPullDown = new Resistor(leftLoad, null).pullDown();
        this.rightPullDown = new Resistor(rightLoad, null).pullDown();
        this.signalPullDown = new Resistor(signalLoad, null).pullDown();

        if (watchdogRandomSupplier != null) {
            this.leftWatchdog = new VoltageWatchdog(leftLoad::getVoltage, watchdogRandomSupplier);
            this.rightWatchdog = new VoltageWatchdog(rightLoad::getVoltage, watchdogRandomSupplier);
        } else {
            this.leftWatchdog = new VoltageWatchdog(leftLoad::getVoltage);
            this.rightWatchdog = new VoltageWatchdog(rightLoad::getVoltage);
        }
        this.leftWatchdog.setNominalVoltage(NOMINAL_GRID_VOLTAGE_V);
        this.rightWatchdog.setNominalVoltage(NOMINAL_GRID_VOLTAGE_V);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;
        updateSwitchState();

        simulator.addElectricalLoad(leftLoad);
        simulator.addElectricalLoad(rightLoad);
        simulator.addElectricalLoad(signalLoad);
        simulator.addElectricalComponent(mainSwitch);
        simulator.addElectricalComponent(leftPullDown);
        simulator.addElectricalComponent(rightPullDown);
        simulator.addElectricalComponent(signalPullDown);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeElectricalComponent(signalPullDown);
        simulator.removeElectricalComponent(rightPullDown);
        simulator.removeElectricalComponent(leftPullDown);
        simulator.removeElectricalComponent(mainSwitch);
        simulator.removeElectricalLoad(signalLoad);
        simulator.removeElectricalLoad(rightLoad);
        simulator.removeElectricalLoad(leftLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void updateSwitchState() {
        boolean target = !destroyed && (signalControlEnabled
                ? Math.abs(signalLoad.getVoltage()) >= SIGNAL_THRESHOLD_V
                : manualClosed);
        this.closed = target;
        this.mainSwitch.setState(target);
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        updateSwitchState();
        if (leftWatchdog.process(dtTick) | rightWatchdog.process(dtTick)) {
            destroyed = true;
            this.closed = false;
            this.mainSwitch.setState(false);
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public void setManualClosed(boolean manualClosed) {
        this.manualClosed = manualClosed;
        updateSwitchState();
    }

    public boolean isManualClosed() {
        return manualClosed;
    }

    public void setSignalControlEnabled(boolean signalControlEnabled) {
        this.signalControlEnabled = signalControlEnabled;
        updateSwitchState();
    }

    public boolean isSignalControlEnabled() {
        return signalControlEnabled;
    }

    public boolean isClosed() {
        return closed;
    }

    public ElectricalLoad getLeftLoad() {
        return leftLoad;
    }

    public ElectricalLoad getRightLoad() {
        return rightLoad;
    }

    public ElectricalLoad getSignalLoad() {
        return signalLoad;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
