package mods.eln.relaydiode;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

/**
 * Pure-Java 17 simulation core for {@link ElectricalRelayBlockEntity}, enabling deterministic unit testing
 * without Minecraft world dependencies.
 */
public class ElectricalRelayCore {
    private final ElectricalRelayTier tier;

    private ElectricalLoad aLoad;
    private ElectricalLoad bLoad;
    private ElectricalLoad gateLoad;
    private Resistor switchResistor;
    private Resistor pullDownA;
    private Resistor pullDownB;
    private Resistor pullDownGate;
    private ElectricalRelayGateProcess gateProcess;
    private VoltageWatchdog voltageWatchdogA;
    private VoltageWatchdog voltageWatchdogB;

    private boolean switchState = false;
    private boolean defaultOutput = false;
    private boolean gateState = false;

    private double aVoltage = 0.0;
    private double bVoltage = 0.0;
    private double gateVoltage = 0.0;
    private double current = 0.0;

    private Runnable onSwitchStateChanged;

    public ElectricalRelayCore(ElectricalRelayTier tier) {
        this.tier = tier;
    }

    public void setOnSwitchStateChanged(Runnable onSwitchStateChanged) {
        this.onSwitchStateChanged = onSwitchStateChanged;
    }

    public void attachToSimulator(Simulator sim, IDestructible destructible) {
        aLoad = new ElectricalLoad();
        aLoad.setSerialResistance(tier.seriesResistance);
        aLoad.setVoltage(aVoltage);

        bLoad = new ElectricalLoad();
        bLoad.setSerialResistance(tier.seriesResistance);
        bLoad.setVoltage(bVoltage);

        gateLoad = new ElectricalLoad();
        gateLoad.setSerialResistance(ElectricalRelayTier.SIGNAL_SERIES_RESISTANCE);
        gateLoad.setVoltage(gateVoltage);

        switchResistor = new Resistor(aLoad, bLoad);
        refreshSwitchResistor();

        pullDownA = new Resistor(aLoad, null).pullDown();
        pullDownB = new Resistor(bLoad, null).pullDown();
        pullDownGate = new Resistor(gateLoad, null).pullDown();

        gateProcess = new ElectricalRelayGateProcess(this, gateLoad);
        gateProcess.setGateState(gateState);

        voltageWatchdogA = new VoltageWatchdog(this::getAVoltage)
                .setNominalVoltage(tier.nominalVoltage);
        voltageWatchdogA.setDestroys(destructible);

        voltageWatchdogB = new VoltageWatchdog(this::getBVoltage)
                .setNominalVoltage(tier.nominalVoltage);
        voltageWatchdogB.setDestroys(destructible);

        sim.addElectricalLoad(aLoad);
        sim.addElectricalLoad(bLoad);
        sim.addElectricalLoad(gateLoad);
        sim.addElectricalComponent(switchResistor);
        sim.addElectricalComponent(pullDownA);
        sim.addElectricalComponent(pullDownB);
        sim.addElectricalComponent(pullDownGate);
        sim.addElectricalProcess(gateProcess);
    }

    public void detachFromSimulator(Simulator sim) {
        if (gateProcess != null) {
            sim.removeElectricalProcess(gateProcess);
        }
        if (switchResistor != null) {
            sim.removeElectricalComponent(switchResistor);
        }
        if (pullDownA != null) {
            sim.removeElectricalComponent(pullDownA);
        }
        if (pullDownB != null) {
            sim.removeElectricalComponent(pullDownB);
        }
        if (pullDownGate != null) {
            sim.removeElectricalComponent(pullDownGate);
        }
        if (aLoad != null) {
            sim.removeElectricalLoad(aLoad);
        }
        if (bLoad != null) {
            sim.removeElectricalLoad(bLoad);
        }
        if (gateLoad != null) {
            sim.removeElectricalLoad(gateLoad);
        }
        gateProcess = null;
        switchResistor = null;
        pullDownA = null;
        pullDownB = null;
        pullDownGate = null;
        aLoad = null;
        bLoad = null;
        gateLoad = null;
        voltageWatchdogA = null;
        voltageWatchdogB = null;
    }

    public void postSimulatorStep(double dtSeconds) {
        if (aLoad != null) {
            aVoltage = aLoad.getVoltage();
            current = aLoad.getCurrent();
        }
        if (bLoad != null) {
            bVoltage = bLoad.getVoltage();
        }
        if (gateLoad != null) {
            gateVoltage = gateLoad.getVoltage();
        }
        if (gateProcess != null) {
            gateState = gateProcess.isGateState();
        }
        if (voltageWatchdogA != null && voltageWatchdogA.process(dtSeconds)) {
            return;
        }
        if (voltageWatchdogB != null) {
            voltageWatchdogB.process(dtSeconds);
        }
    }

    public void setSwitchState(boolean state) {
        if (this.switchState == state) {
            return;
        }
        this.switchState = state;
        refreshSwitchResistor();
        if (onSwitchStateChanged != null) {
            onSwitchStateChanged.run();
        }
    }

    public void refreshSwitchResistor() {
        if (switchResistor == null) {
            return;
        }
        if (!switchState) {
            switchResistor.highImpedance();
        } else {
            switchResistor.setResistance(tier.seriesResistance);
        }
    }

    public void toggleDefaultOutput() {
        setDefaultOutput(!defaultOutput);
    }

    public void setDefaultOutput(boolean defaultOutput) {
        this.defaultOutput = defaultOutput;
        setSwitchState(gateState ^ defaultOutput);
    }

    public ElectricalRelayTier getTier() {
        return tier;
    }

    public ElectricalLoad getALoad() {
        return aLoad;
    }

    public ElectricalLoad getBLoad() {
        return bLoad;
    }

    public ElectricalLoad getGateLoad() {
        return gateLoad;
    }

    public Resistor getSwitchResistor() {
        return switchResistor;
    }

    public VoltageWatchdog getVoltageWatchdogA() {
        return voltageWatchdogA;
    }

    public VoltageWatchdog getVoltageWatchdogB() {
        return voltageWatchdogB;
    }

    public boolean isSwitchState() {
        return switchState;
    }

    public boolean isDefaultOutput() {
        return defaultOutput;
    }

    public boolean isGateState() {
        return gateState;
    }

    public void setGateState(boolean gateState) {
        this.gateState = gateState;
        if (gateProcess != null) {
            gateProcess.setGateState(gateState);
        }
    }

    public void loadState(boolean switchState, boolean defaultOutput, boolean gateState) {
        this.defaultOutput = defaultOutput;
        this.gateState = gateState;
        this.switchState = switchState;
        if (gateProcess != null) {
            gateProcess.setGateState(gateState);
        }
        refreshSwitchResistor();
    }

    public double getAVoltage() {
        return aVoltage;
    }

    public void setAVoltage(double aVoltage) {
        this.aVoltage = aVoltage;
        if (aLoad != null) {
            aLoad.setVoltage(aVoltage);
        }
    }

    public double getBVoltage() {
        return bVoltage;
    }

    public void setBVoltage(double bVoltage) {
        this.bVoltage = bVoltage;
        if (bLoad != null) {
            bLoad.setVoltage(bVoltage);
        }
    }

    public double getGateVoltage() {
        return gateVoltage;
    }

    public void setGateVoltage(double gateVoltage) {
        this.gateVoltage = gateVoltage;
        if (gateLoad != null) {
            gateLoad.setVoltage(gateVoltage);
        }
    }

    public double getCurrent() {
        return current;
    }
}
