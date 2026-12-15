package mods.eln.largemachines;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.Transformer;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for the High-Voltage Grid DC-DC Transformer
 * ({@code gridnode/transformer}: {@code 120 kV} primary <-> {@code 30 kV} secondary, default ratio {@code 0.25}).
 */
public class GridTransformerCore {
    public static final double PRIMARY_NOMINAL_V = 120_000.0;
    public static final double SECONDARY_NOMINAL_V = 30_000.0;
    public static final double DEFAULT_RATIO = 0.25;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.05;

    private final ElectricalLoad primaryLoad = new ElectricalLoad();
    private final ElectricalLoad secondaryLoad = new ElectricalLoad();
    private final Transformer transformer;
    private final Resistor primaryPullDown;
    private final Resistor secondaryPullDown;

    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog primaryWatchdog;
    private final VoltageWatchdog secondaryWatchdog;

    private final IProcess slowProcess = this::stepSlow;
    private double ratio = DEFAULT_RATIO;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public GridTransformerCore() {
        this(null);
    }

    public GridTransformerCore(DoubleSupplier watchdogRandomSupplier) {
        this.primaryLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM * 4.0);
        this.secondaryLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);

        this.transformer = new Transformer(primaryLoad, secondaryLoad);
        this.transformer.setRatio(DEFAULT_RATIO);

        this.primaryPullDown = new Resistor(primaryLoad, null).pullDown();
        this.secondaryPullDown = new Resistor(secondaryLoad, null).pullDown();

        this.thermalLoad.set(0.01, 10.0, 5000.0);
        this.thermalLoad.setAsSlow();

        if (watchdogRandomSupplier != null) {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier);
            this.primaryWatchdog = new VoltageWatchdog(primaryLoad::getVoltage, watchdogRandomSupplier);
            this.secondaryWatchdog = new VoltageWatchdog(secondaryLoad::getVoltage, watchdogRandomSupplier);
        } else {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature);
            this.primaryWatchdog = new VoltageWatchdog(primaryLoad::getVoltage);
            this.secondaryWatchdog = new VoltageWatchdog(secondaryLoad::getVoltage);
        }
        this.thermalWatchdog.setTemperatureLimits(80.0, -100.0);
        this.primaryWatchdog.setNominalVoltage(PRIMARY_NOMINAL_V);
        this.secondaryWatchdog.setNominalVoltage(SECONDARY_NOMINAL_V);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;

        simulator.addElectricalLoad(primaryLoad);
        simulator.addElectricalLoad(secondaryLoad);
        simulator.addElectricalComponent(transformer);
        simulator.addElectricalComponent(primaryPullDown);
        simulator.addElectricalComponent(secondaryPullDown);
        simulator.addThermalLoad(thermalLoad);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeThermalLoad(thermalLoad);
        simulator.removeElectricalComponent(secondaryPullDown);
        simulator.removeElectricalComponent(primaryPullDown);
        simulator.removeElectricalComponent(transformer);
        simulator.removeElectricalLoad(secondaryLoad);
        simulator.removeElectricalLoad(primaryLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        boolean tripped = thermalWatchdog.process(dtTick)
                | primaryWatchdog.process(dtTick)
                | secondaryWatchdog.process(dtTick);
        if (tripped) {
            destroyed = true;
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public double getRatio() {
        return ratio;
    }

    public void setRatio(double ratio) {
        if (Double.isFinite(ratio) && ratio > 0.0) {
            this.ratio = Math.max(0.0625, Math.min(16.0, ratio));
            this.transformer.setRatio(this.ratio);
        }
    }

    public ElectricalLoad getPrimaryLoad() {
        return primaryLoad;
    }

    public ElectricalLoad getSecondaryLoad() {
        return secondaryLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public double getTemperatureCelsius() {
        return PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
