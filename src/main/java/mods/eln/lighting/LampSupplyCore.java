package mods.eln.lighting;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 core for {@code LampSupply} ({@code sixnode/lampsupply} in 1.7.10).
 * <p>
 * Aggregates conductance {@code 1 / R_lamp} from wirelessly linked {@link LampSocketCore} fixtures
 * across 3 configurable channels and applies the equivalent load to the electrical network.
 */
public class LampSupplyCore {
    public static final int CHANNEL_COUNT = 3;
    public static final double DEFAULT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double NOMINAL_MAX_VOLTAGE_V = 240.0;
    public static final String DEFAULT_CHANNEL_NAME = "Default channel";

    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final Resistor loadResistor;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess supplyProcess;
    private final IProcess watchdogProcess;

    private final String[] channelNames = new String[CHANNEL_COUNT];
    private final boolean[] channelEnabled = new boolean[CHANNEL_COUNT];

    private double conductanceAccumulator = 0.0;
    private double lastTotalConductance = 0.0;
    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public LampSupplyCore() {
        this(null);
    }

    public LampSupplyCore(@Nullable DoubleSupplier watchdogRandomSupplier) {
        this.electricalLoad.setSerialResistance(DEFAULT_SERIES_RESISTANCE_OHM);
        this.loadResistor = new Resistor(electricalLoad, null);
        this.loadResistor.highImpedance();
        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(electricalLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(electricalLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(NOMINAL_MAX_VOLTAGE_V);

        this.channelNames[0] = DEFAULT_CHANNEL_NAME;
        this.channelEnabled[0] = true;
        for (int i = 1; i < CHANNEL_COUNT; i++) {
            this.channelNames[i] = "";
            this.channelEnabled[i] = false;
        }

        this.supplyProcess = this::stepSupply;
        this.watchdogProcess = this::stepWatchdog;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(electricalLoad);
        simulator.addElectricalComponent(loadResistor);
        simulator.addSlowProcess(supplyProcess);
        simulator.addSlowProcess(watchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(watchdogProcess);
        target.removeSlowProcess(supplyProcess);
        target.removeElectricalComponent(loadResistor);
        target.removeElectricalLoad(electricalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public String getChannelName(int index) {
        if (index < 0 || index >= CHANNEL_COUNT) {
            return "";
        }
        return channelNames[index];
    }

    public void setChannelName(int index, @Nullable String name) {
        if (index >= 0 && index < CHANNEL_COUNT) {
            channelNames[index] = name != null ? name.trim() : "";
        }
    }

    public boolean isChannelEnabled(int index) {
        return index >= 0 && index < CHANNEL_COUNT && channelEnabled[index];
    }

    public void setChannelEnabled(int index, boolean enabled) {
        if (index >= 0 && index < CHANNEL_COUNT) {
            channelEnabled[index] = enabled;
        }
    }

    public boolean isChannelActive(@Nullable String channelName) {
        if (channelName == null || channelName.isBlank()) {
            return false;
        }
        String trimmed = channelName.trim();
        for (int i = 0; i < CHANNEL_COUNT; i++) {
            if (channelEnabled[i] && trimmed.equals(channelNames[i])) {
                return true;
            }
        }
        return false;
    }

    public void addLoadResistance(double resistanceOhm) {
        if (Double.isFinite(resistanceOhm) && resistanceOhm > 0.0) {
            conductanceAccumulator += 1.0 / resistanceOhm;
        }
    }

    public double getLastTotalConductance() {
        return lastTotalConductance;
    }

    public double getVoltage() {
        return Math.abs(electricalLoad.getVoltage());
    }

    public double getPower() {
        return lastTotalConductance * electricalLoad.getVoltage() * electricalLoad.getVoltage();
    }

    public void stepSupply(double dtSeconds) {
        lastTotalConductance = conductanceAccumulator;
        conductanceAccumulator = 0.0;
        if (lastTotalConductance > 1e-9) {
            loadResistor.setResistance(1.0 / lastTotalConductance);
        } else {
            loadResistor.highImpedance();
        }
    }

    private void stepWatchdog(double dtSeconds) {
        if (destroyed) {
            return;
        }
        if (voltageWatchdog.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }
}
