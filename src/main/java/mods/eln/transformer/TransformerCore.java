package mods.eln.transformer;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.heater.ResistorHeatThermalLoad;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.Transformer;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for the Voltage Transformer.
 * <p>
 * Models an ideal MNA {@link Transformer} flanked by primary and secondary copper winding
 * {@link Resistor}s, port {@link ElectricalLoad}s with standard series resistance,
 * lumped {@link ThermalLoad} heating via {@link ResistorHeatThermalLoad},
 * {@link ThermalWatchdog}, and two independent {@link VoltageWatchdog}s (primary and secondary).
 * <p>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class TransformerCore {
    /**
     * Standard selectable transformation ratios (secondary / primary voltage).
     */
    public enum RatioPreset {
        STEP_DOWN_16_1("16:1", 1.0 / 16.0),
        STEP_DOWN_4_1("4:1", 0.25),
        STEP_DOWN_2_1("2:1", 0.5),
        ISOLATION_1_1("1:1", 1.0),
        STEP_UP_1_2("1:2", 2.0),
        STEP_UP_1_4("1:4", 4.0),
        STEP_UP_1_16("1:16", 16.0);

        private final String label;
        private final double ratio;

        RatioPreset(String label, double ratio) {
            this.label = label;
            this.ratio = ratio;
        }

        public String getLabel() {
            return label;
        }

        public double getRatio() {
            return ratio;
        }

        public static RatioPreset fromRatio(double ratio) {
            RatioPreset best = STEP_DOWN_4_1;
            double bestDiff = Double.MAX_VALUE;
            for (RatioPreset preset : values()) {
                double diff = Math.abs(preset.ratio - ratio);
                if (diff < bestDiff) {
                    bestDiff = diff;
                    best = preset;
                }
            }
            return best;
        }
    }

    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double WINDING_RESISTANCE_OHM = 0.05;
    public static final double THERMAL_CAPACITY_J_PER_K = 30.0;
    public static final double THERMAL_RP_K_PER_W = 4.0;
    public static final double THERMAL_RS_K_PER_W = 0.05;
    public static final double MAX_TEMP_REL_C = 130.0;
    public static final double MIN_TEMP_REL_C = -100.0;
    public static final double DEFAULT_MAX_NOMINAL_VOLTAGE = 800.0;
    public static final double DEFAULT_RATIO = RatioPreset.STEP_DOWN_4_1.getRatio();

    private final ElectricalLoad primaryPortLoad = new ElectricalLoad();
    private final ElectricalLoad internalPrimaryLoad = new ElectricalLoad();
    private final ElectricalLoad internalSecondaryLoad = new ElectricalLoad();
    private final ElectricalLoad secondaryPortLoad = new ElectricalLoad();

    private final Resistor primaryPullDown;
    private final Resistor secondaryPullDown;
    private final Resistor primaryWindingResistor;
    private final Resistor secondaryWindingResistor;
    private final Transformer transformer;

    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ResistorHeatThermalLoad primaryHeater;
    private final ResistorHeatThermalLoad secondaryHeater;

    private final VoltageWatchdog primaryVoltageWatchdog;
    private final VoltageWatchdog secondaryVoltageWatchdog;
    private final ThermalWatchdog thermalWatchdog;
    private final IProcess watchdogProcess;

    private double ratio = DEFAULT_RATIO;
    private double primaryNominalVoltage = DEFAULT_MAX_NOMINAL_VOLTAGE;
    private double secondaryNominalVoltage = DEFAULT_MAX_NOMINAL_VOLTAGE;
    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public TransformerCore() {
        this(null);
    }

    /**
     * Creates a transformer core with an optional deterministic random-factor supplier
     * for {@link VoltageWatchdog} and {@link ThermalWatchdog} (useful in unit tests).
     */
    public TransformerCore(DoubleSupplier watchdogRandomSupplier) {
        this.primaryPortLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.secondaryPortLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);

        this.primaryPullDown = new Resistor(primaryPortLoad, null).pullDown();
        this.secondaryPullDown = new Resistor(secondaryPortLoad, null).pullDown();
        this.primaryWindingResistor = new Resistor(primaryPortLoad, internalPrimaryLoad)
                .setResistance(WINDING_RESISTANCE_OHM);
        this.secondaryWindingResistor = new Resistor(internalSecondaryLoad, secondaryPortLoad)
                .setResistance(WINDING_RESISTANCE_OHM);
        this.transformer = new Transformer(internalPrimaryLoad, internalSecondaryLoad);
        this.transformer.setRatio(this.ratio);

        this.thermalLoad.set(THERMAL_RS_K_PER_W, THERMAL_RP_K_PER_W, THERMAL_CAPACITY_J_PER_K);
        this.thermalLoad.setAsSlow();
        this.primaryHeater = new ResistorHeatThermalLoad(primaryWindingResistor, thermalLoad);
        this.secondaryHeater = new ResistorHeatThermalLoad(secondaryWindingResistor, thermalLoad);

        if (watchdogRandomSupplier != null) {
            this.primaryVoltageWatchdog = new VoltageWatchdog(primaryPortLoad::getVoltage, watchdogRandomSupplier);
            this.secondaryVoltageWatchdog = new VoltageWatchdog(secondaryPortLoad::getVoltage, watchdogRandomSupplier);
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier);
        } else {
            this.primaryVoltageWatchdog = new VoltageWatchdog(primaryPortLoad::getVoltage);
            this.secondaryVoltageWatchdog = new VoltageWatchdog(secondaryPortLoad::getVoltage);
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature);
        }
        this.primaryVoltageWatchdog.setNominalVoltage(primaryNominalVoltage);
        this.secondaryVoltageWatchdog.setNominalVoltage(secondaryNominalVoltage);
        this.thermalWatchdog.setTemperatureLimits(MAX_TEMP_REL_C, MIN_TEMP_REL_C);

        this.watchdogProcess = this::stepWatchdogs;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;

        simulator.addElectricalLoad(primaryPortLoad);
        simulator.addElectricalLoad(internalPrimaryLoad);
        simulator.addElectricalLoad(internalSecondaryLoad);
        simulator.addElectricalLoad(secondaryPortLoad);

        simulator.addElectricalComponent(primaryPullDown);
        simulator.addElectricalComponent(secondaryPullDown);
        simulator.addElectricalComponent(primaryWindingResistor);
        simulator.addElectricalComponent(secondaryWindingResistor);
        transformer.setRatio(ratio);
        simulator.addElectricalComponent(transformer);

        simulator.addThermalLoad(thermalLoad);
        simulator.addThermalSlowProcess(primaryHeater);
        simulator.addThermalSlowProcess(secondaryHeater);
        simulator.addSlowProcess(watchdogProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(watchdogProcess);
        simulator.removeThermalSlowProcess(primaryHeater);
        simulator.removeThermalSlowProcess(secondaryHeater);
        simulator.removeThermalLoad(thermalLoad);

        simulator.removeElectricalComponent(transformer);
        simulator.removeElectricalComponent(primaryWindingResistor);
        simulator.removeElectricalComponent(secondaryWindingResistor);
        simulator.removeElectricalComponent(primaryPullDown);
        simulator.removeElectricalComponent(secondaryPullDown);

        simulator.removeElectricalLoad(primaryPortLoad);
        simulator.removeElectricalLoad(internalPrimaryLoad);
        simulator.removeElectricalLoad(internalSecondaryLoad);
        simulator.removeElectricalLoad(secondaryPortLoad);

        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void stepWatchdogs(double dtSeconds) {
        if (destroyed) {
            return;
        }
        boolean tripped = primaryVoltageWatchdog.process(dtSeconds)
                | secondaryVoltageWatchdog.process(dtSeconds)
                | thermalWatchdog.process(dtSeconds);
        if (tripped) {
            destroyed = true;
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public ElectricalLoad getPrimaryPortLoad() {
        return primaryPortLoad;
    }

    public ElectricalLoad getSecondaryPortLoad() {
        return secondaryPortLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public double getRatio() {
        return ratio;
    }

    public void setRatio(double ratio) {
        if (!Double.isFinite(ratio) || ratio <= 0.0) {
            return;
        }
        this.ratio = ratio;
        this.transformer.setRatio(ratio);
    }

    public RatioPreset getRatioPreset() {
        return RatioPreset.fromRatio(ratio);
    }

    public void setRatioPreset(RatioPreset preset) {
        if (preset != null) {
            setRatio(preset.getRatio());
        }
    }

    public double getPrimaryNominalVoltage() {
        return primaryNominalVoltage;
    }

    public void setPrimaryNominalVoltage(double nominalVoltage) {
        if (Double.isFinite(nominalVoltage) && nominalVoltage > 0.0) {
            this.primaryNominalVoltage = nominalVoltage;
            this.primaryVoltageWatchdog.setNominalVoltage(nominalVoltage);
        }
    }

    public double getSecondaryNominalVoltage() {
        return secondaryNominalVoltage;
    }

    public void setSecondaryNominalVoltage(double nominalVoltage) {
        if (Double.isFinite(nominalVoltage) && nominalVoltage > 0.0) {
            this.secondaryNominalVoltage = nominalVoltage;
            this.secondaryVoltageWatchdog.setNominalVoltage(nominalVoltage);
        }
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public boolean isAttached() {
        return attachedSimulator != null;
    }

    public double getPrimaryVoltage() {
        return primaryPortLoad.getVoltage();
    }

    public double getSecondaryVoltage() {
        return secondaryPortLoad.getVoltage();
    }

    public double getPrimaryCurrent() {
        return primaryWindingResistor.getCurrent();
    }

    public double getSecondaryCurrent() {
        return secondaryWindingResistor.getCurrent();
    }

    public double getRelativeTemperatureCelsius() {
        return thermalLoad.getTemperature();
    }

    public double getTemperatureCelsius() {
        return PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
    }

    public void restoreRelativeTemperatureCelsius(double relativeTempC) {
        if (Double.isFinite(relativeTempC)) {
            thermalLoad.temperatureCelsius = relativeTempC;
        }
    }

    public VoltageWatchdog getPrimaryVoltageWatchdog() {
        return primaryVoltageWatchdog;
    }

    public VoltageWatchdog getSecondaryVoltageWatchdog() {
        return secondaryVoltageWatchdog;
    }

    public ThermalWatchdog getThermalWatchdog() {
        return thermalWatchdog;
    }
}
