package mods.eln.passives;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.CurrentSource;
import mods.eln.sim.mna.component.Inductor;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.component.VoltageSource;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for all {@link PassiveDeviceType} devices.
 */
public class PassiveDeviceCore {
    public static final double SERIES_RESISTANCE = 0.01;
    public static final double SIGNAL_THRESHOLD_V = 2.5;
    public static final double SIGNAL_PULLDOWN_OHM = 1.0e7;

    private static final double[] RESISTOR_STEPS = {1.0, 10.0, 50.0, 100.0, 500.0};
    private static final double[] CURRENT_RELAY_STEPS = {1.0, 5.0, 10.0, 25.0};
    private static final double[] CREATIVE_VOLTAGE_STEPS = {0.0, 5.0, 50.0, 200.0, 800.0, 3200.0};
    private static final double[] CREATIVE_CURRENT_STEPS = {0.0, 1.0, 5.0, 10.0, 25.0};

    private final PassiveDeviceType type;
    private final ElectricalLoad primaryLoad = new ElectricalLoad();
    private final @Nullable ElectricalLoad secondaryLoad;
    private final @Nullable ElectricalLoad controlLoad;

    private final @Nullable Resistor resistor;
    private final @Nullable ResistorSwitch switchComp;
    private final @Nullable Inductor inductor;
    private final @Nullable Resistor controlPulldown;
    private final @Nullable VoltageSource voltageSource;
    private final @Nullable CurrentSource currentSource;
    private final @Nullable ThermalLoad thermalLoad;
    private final @Nullable VoltageWatchdog watchdog;
    private final @Nullable IProcess watchdogProcess;

    private double param;
    private boolean stateActive = false;
    private @Nullable IDestructible destructible;
    private @Nullable Simulator attachedSimulator;
    private boolean destroyed = false;

    public PassiveDeviceCore(PassiveDeviceType type) {
        this(type, null);
    }

    public PassiveDeviceCore(PassiveDeviceType type, @Nullable DoubleSupplier randomSupplier) {
        this.type = type;
        this.param = type.getDefaultParam();
        this.primaryLoad.setSerialResistance(SERIES_RESISTANCE);

        switch (type.getCategory()) {
            case HUB, SOCKET -> {
                this.secondaryLoad = null;
                this.controlLoad = null;
                this.resistor = null;
                this.switchComp = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.voltageSource = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case RESISTOR -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = null;
                this.resistor = new Resistor(primaryLoad, secondaryLoad);
                this.resistor.setResistance(param);
                this.switchComp = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.voltageSource = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case RHEOSTAT -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = new ElectricalLoad();
                this.controlLoad.setSerialResistance(SERIES_RESISTANCE);
                this.resistor = new Resistor(primaryLoad, secondaryLoad);
                this.resistor.setResistance(param);
                this.controlPulldown = new Resistor(controlLoad, null);
                this.controlPulldown.setResistance(SIGNAL_PULLDOWN_OHM);
                this.switchComp = null;
                this.inductor = null;
                this.voltageSource = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case THERMISTOR -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = null;
                this.resistor = new Resistor(primaryLoad, secondaryLoad);
                this.resistor.setResistance(param);
                this.thermalLoad = new ThermalLoad();
                this.thermalLoad.setAsSlow();
                this.switchComp = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.voltageSource = null;
                this.currentSource = null;
            }
            case INDUCTOR -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = null;
                this.inductor = new Inductor("passive_inductor_" + type.getId(), primaryLoad, secondaryLoad);
                this.inductor.setInductance(param);
                this.resistor = null;
                this.switchComp = null;
                this.controlPulldown = null;
                this.voltageSource = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case RELAY -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = new ElectricalLoad();
                this.controlLoad.setSerialResistance(SERIES_RESISTANCE);
                this.switchComp = new ResistorSwitch("relay_" + type.getId(), primaryLoad, secondaryLoad);
                this.switchComp.setResistance(0.01);
                this.switchComp.setState(false);
                this.controlPulldown = new Resistor(controlLoad, null);
                this.controlPulldown.setResistance(SIGNAL_PULLDOWN_OHM);
                this.resistor = null;
                this.inductor = null;
                this.voltageSource = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case CURRENT_RELAY -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = new ElectricalLoad();
                this.controlLoad.setSerialResistance(SERIES_RESISTANCE);
                this.resistor = new Resistor(primaryLoad, secondaryLoad);
                this.resistor.setResistance(0.01);
                this.voltageSource = new VoltageSource("current_relay_out", controlLoad, null);
                this.voltageSource.setVoltage(0.0);
                this.switchComp = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case SWITCH -> {
                this.secondaryLoad = new ElectricalLoad();
                this.secondaryLoad.setSerialResistance(SERIES_RESISTANCE);
                this.controlLoad = null;
                this.switchComp = new ResistorSwitch("switch_" + type.getId(), primaryLoad, secondaryLoad);
                this.switchComp.setResistance(0.01);
                this.switchComp.setState(false);
                this.resistor = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.voltageSource = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case CREATIVE_VOLTAGE -> {
                this.secondaryLoad = null;
                this.controlLoad = null;
                this.voltageSource = new VoltageSource("creative_v_src", primaryLoad, null);
                this.voltageSource.setVoltage(param);
                this.resistor = null;
                this.switchComp = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.currentSource = null;
                this.thermalLoad = null;
            }
            case CREATIVE_CURRENT -> {
                this.secondaryLoad = null;
                this.controlLoad = null;
                this.currentSource = new CurrentSource("creative_i_src", primaryLoad, null);
                this.currentSource.setCurrent(param);
                this.resistor = null;
                this.switchComp = null;
                this.inductor = null;
                this.controlPulldown = null;
                this.voltageSource = null;
                this.thermalLoad = null;
            }
            default -> throw new IllegalStateException("Unexpected category: " + type.getCategory());
        }

        if (type.getCategory() != PassiveDeviceType.Category.CREATIVE_VOLTAGE
                && type.getCategory() != PassiveDeviceType.Category.CREATIVE_CURRENT) {
            this.watchdog = randomSupplier != null
                    ? new VoltageWatchdog(primaryLoad::getVoltage, randomSupplier)
                    : new VoltageWatchdog(primaryLoad::getVoltage);
            this.watchdog.setNominalVoltage(type.getMaxVoltageV());
            this.watchdogProcess = this::stepWatchdog;
        } else {
            this.watchdog = null;
            this.watchdogProcess = null;
        }
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(primaryLoad);
        if (secondaryLoad != null) simulator.addElectricalLoad(secondaryLoad);
        if (controlLoad != null) simulator.addElectricalLoad(controlLoad);
        if (resistor != null) simulator.addElectricalComponent(resistor);
        if (switchComp != null) simulator.addElectricalComponent(switchComp);
        if (inductor != null) simulator.addElectricalComponent(inductor);
        if (controlPulldown != null) simulator.addElectricalComponent(controlPulldown);
        if (voltageSource != null) simulator.addElectricalComponent(voltageSource);
        if (currentSource != null) simulator.addElectricalComponent(currentSource);
        if (thermalLoad != null) simulator.addThermalLoad(thermalLoad);
        if (watchdogProcess != null) simulator.addSlowProcess(watchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        if (watchdogProcess != null) target.removeSlowProcess(watchdogProcess);
        if (thermalLoad != null) target.removeThermalLoad(thermalLoad);
        if (currentSource != null) target.removeElectricalComponent(currentSource);
        if (voltageSource != null) target.removeElectricalComponent(voltageSource);
        if (controlPulldown != null) target.removeElectricalComponent(controlPulldown);
        if (inductor != null) target.removeElectricalComponent(inductor);
        if (switchComp != null) target.removeElectricalComponent(switchComp);
        if (resistor != null) target.removeElectricalComponent(resistor);
        if (controlLoad != null) target.removeElectricalLoad(controlLoad);
        if (secondaryLoad != null) target.removeElectricalLoad(secondaryLoad);
        target.removeElectricalLoad(primaryLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public PassiveDeviceType getType() {
        return type;
    }

    public ElectricalLoad getPrimaryLoad() {
        return primaryLoad;
    }

    public @Nullable ElectricalLoad getSecondaryLoad() {
        return secondaryLoad;
    }

    public @Nullable ElectricalLoad getControlLoad() {
        return controlLoad;
    }

    public @Nullable ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public double getParam() {
        return param;
    }

    public void setParam(double value) {
        this.param = Double.isFinite(value) ? Math.max(0.0, value) : type.getDefaultParam();
        if (resistor != null && type.getCategory() == PassiveDeviceType.Category.RESISTOR) {
            resistor.setResistance(Math.max(0.1, param));
        } else if (voltageSource != null && type.getCategory() == PassiveDeviceType.Category.CREATIVE_VOLTAGE) {
            voltageSource.setVoltage(param);
        } else if (currentSource != null && type.getCategory() == PassiveDeviceType.Category.CREATIVE_CURRENT) {
            currentSource.setCurrent(param);
        }
    }

    public boolean isStateActive() {
        return stateActive;
    }

    public void setStateActive(boolean active) {
        this.stateActive = active;
        if (switchComp != null && type.getCategory() == PassiveDeviceType.Category.SWITCH) {
            switchComp.setState(active);
        }
    }

    /**
     * Cycles the user-configurable parameter on right-click (resistance, threshold, switch state, or source level).
     */
    public void cycleOnInteract() {
        switch (type.getCategory()) {
            case RESISTOR -> setParam(nextInTable(RESISTOR_STEPS, param));
            case CURRENT_RELAY -> setParam(nextInTable(CURRENT_RELAY_STEPS, param));
            case SWITCH -> setStateActive(!stateActive);
            case CREATIVE_VOLTAGE -> setParam(nextInTable(CREATIVE_VOLTAGE_STEPS, param));
            case CREATIVE_CURRENT -> setParam(nextInTable(CREATIVE_CURRENT_STEPS, param));
            default -> {
            }
        }
    }

    private static double nextInTable(double[] table, double current) {
        for (int i = 0; i < table.length; i++) {
            if (Math.abs(table[i] - current) < 1e-3) {
                return table[(i + 1) % table.length];
            }
        }
        return table[0];
    }

    public void step() {
        switch (type.getCategory()) {
            case RHEOSTAT -> {
                if (controlLoad != null && resistor != null) {
                    double vCtrl = Math.max(0.0, Math.min(5.0, Math.abs(controlLoad.getVoltage())));
                    double r = 1.0 + (vCtrl / 5.0) * 499.0;
                    param = r;
                    resistor.setResistance(r);
                }
            }
            case THERMISTOR -> {
                if (thermalLoad != null && resistor != null) {
                    double tempC = thermalLoad.getTemperature();
                    double r = Math.max(1.0, 100.0 * (1.0 + 0.01 * tempC));
                    param = r;
                    resistor.setResistance(r);
                }
            }
            case RELAY -> {
                if (controlLoad != null && switchComp != null) {
                    boolean active = Math.abs(controlLoad.getVoltage()) >= SIGNAL_THRESHOLD_V;
                    stateActive = active;
                    switchComp.setState(active);
                }
            }
            case CURRENT_RELAY -> {
                if (resistor != null && voltageSource != null) {
                    double current = Math.abs(resistor.getCurrent());
                    boolean tripped = current >= param;
                    stateActive = tripped;
                    voltageSource.setVoltage(tripped ? 5.0 : 0.0);
                }
            }
            default -> {
            }
        }
    }

    private void stepWatchdog(double dtSeconds) {
        if (destroyed || watchdog == null) {
            return;
        }
        if (watchdog.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }
}
