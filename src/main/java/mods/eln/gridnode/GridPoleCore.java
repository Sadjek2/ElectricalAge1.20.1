package mods.eln.gridnode;

import mods.eln.cable.HvCableTier;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.heater.ElectricalLoadHeatThermalLoad;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.process.TransformerInterSystemProcess;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for all {@link GridPoleVariant}s, ported from 1.7.10
 * {@code ElectricalPoleElement.kt}.
 */
public class GridPoleCore {
    public static final double TRANSFORMER_RATIO = 0.25; // 4:1 step-down to ground

    private final GridPoleVariant variant;
    private final HvCableTier cableTier = HvCableTier.VHV_3200V;

    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ElectricalLoadHeatThermalLoad heater;
    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess watchdogProcess;

    // Optional built-in 4:1 transformer for UTILITY_POLE_TRANSFORMER
    private final @Nullable ElectricalLoad secondaryLoad;
    private final @Nullable VoltageSource primaryVoltageSource;
    private final @Nullable VoltageSource secondaryVoltageSource;
    private final @Nullable TransformerInterSystemProcess transformerProcess;
    private final @Nullable VoltageWatchdog secondaryVoltageWatchdog;

    private @Nullable IDestructible destructible;
    private @Nullable Simulator attachedSimulator;
    private boolean destroyed = false;

    public GridPoleCore(GridPoleVariant variant) {
        this(variant, null);
    }

    public GridPoleCore(GridPoleVariant variant, @Nullable DoubleSupplier watchdogRandomSupplier) {
        this.variant = variant;

        this.electricalLoad.setCanBeSimplifiedByLine(true);
        this.electricalLoad.setSerialResistance(cableTier.seriesResistanceOhm());
        this.thermalLoad.set(cableTier.thermalRs(), cableTier.thermalRp(), cableTier.thermalCapacity());
        this.thermalLoad.setAsSlow();

        this.heater = new ElectricalLoadHeatThermalLoad(electricalLoad, thermalLoad);
        this.heater.limitTemperatureRate(cableTier.thermalSelfHeatingRateLimit());

        this.thermalWatchdog = watchdogRandomSupplier != null
                ? new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier)
                : new ThermalWatchdog(thermalLoad::getTemperature);
        this.thermalWatchdog.setTemperatureLimits(
                HvCableTier.THERMAL_WARM_LIMIT_REL_C,
                HvCableTier.THERMAL_COOL_LIMIT_REL_C
        );

        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(electricalLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(electricalLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(variant.voltageLimitV());

        if (variant.includesTransformer()) {
            this.secondaryLoad = new ElectricalLoad();
            this.secondaryLoad.setSerialResistance(cableTier.seriesResistanceOhm() * 4.0);
            this.primaryVoltageSource = new VoltageSource("grid_pole_primary", electricalLoad, null);
            this.secondaryVoltageSource = new VoltageSource("grid_pole_secondary", secondaryLoad, null);
            this.transformerProcess = new TransformerInterSystemProcess(
                    electricalLoad, secondaryLoad, primaryVoltageSource, secondaryVoltageSource
            );
            this.transformerProcess.setRatio(TRANSFORMER_RATIO);
            this.secondaryVoltageWatchdog = watchdogRandomSupplier != null
                    ? new VoltageWatchdog(secondaryLoad::getVoltage, watchdogRandomSupplier)
                    : new VoltageWatchdog(secondaryLoad::getVoltage);
            this.secondaryVoltageWatchdog.setNominalVoltage(cableTier.nominalVoltage());
        } else {
            this.secondaryLoad = null;
            this.primaryVoltageSource = null;
            this.secondaryVoltageSource = null;
            this.transformerProcess = null;
            this.secondaryVoltageWatchdog = null;
        }

        this.watchdogProcess = this::stepWatchdogs;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.checkThermalLoad(cableTier.thermalRs(), cableTier.thermalRp(), cableTier.thermalCapacity());
        simulator.addElectricalLoad(electricalLoad);
        simulator.addThermalLoad(thermalLoad);
        simulator.addSlowProcess(heater);
        simulator.addSlowProcess(watchdogProcess);

        if (secondaryLoad != null && primaryVoltageSource != null && secondaryVoltageSource != null) {
            simulator.addElectricalLoad(secondaryLoad);
            simulator.addElectricalComponent(primaryVoltageSource);
            simulator.addElectricalComponent(secondaryVoltageSource);
            if (simulator.mna != null && transformerProcess != null) {
                simulator.mna.addProcess(transformerProcess);
            }
        }
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        if (secondaryLoad != null && primaryVoltageSource != null && secondaryVoltageSource != null) {
            if (target.mna != null && transformerProcess != null) {
                target.mna.removeProcess(transformerProcess);
            }
            target.removeElectricalComponent(secondaryVoltageSource);
            target.removeElectricalComponent(primaryVoltageSource);
            target.removeElectricalLoad(secondaryLoad);
        }
        target.removeSlowProcess(watchdogProcess);
        target.removeSlowProcess(heater);
        target.removeThermalLoad(thermalLoad);
        target.removeElectricalLoad(electricalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    private void stepWatchdogs(double dtSeconds) {
        if (destroyed) {
            return;
        }
        boolean tripped = thermalWatchdog.process(dtSeconds) || voltageWatchdog.process(dtSeconds);
        if (secondaryVoltageWatchdog != null) {
            tripped |= secondaryVoltageWatchdog.process(dtSeconds);
        }
        if (tripped) {
            destroyed = true;
            if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    /**
     * Computes series resistance (Ohms) for an overhead span of {@code lengthMeters}
     * using {@code tier}'s per-meter resistance ({@code 2 * Rs * lengthMeters}).
     */
    public static double computeSpanResistance(HvCableTier tier, double lengthMeters) {
        double safeLength = Math.max(1.0, lengthMeters);
        return 2.0 * tier.seriesResistanceOhm() * safeLength;
    }

    public GridPoleVariant getVariant() {
        return variant;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public @Nullable ElectricalLoad getSecondaryLoad() {
        return secondaryLoad;
    }

    /**
     * Returns the ground-level electrical port load exposed on horizontal block faces,
     * or {@code null} for overhead-only poles.
     */
    public @Nullable ElectricalLoad getGroundPortLoad() {
        return switch (variant.kind()) {
            case OVERHEAD -> null;
            case TRANSFORMER_TO_GROUND -> secondaryLoad;
            case SHUNT_TO_GROUND -> electricalLoad;
        };
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public double getGridVoltageV() {
        return electricalLoad.getVoltage();
    }

    public double getGridCurrentA() {
        return electricalLoad.getCurrent();
    }

    public double getGroundVoltageV() {
        ElectricalLoad g = getGroundPortLoad();
        return g != null ? g.getVoltage() : 0.0;
    }
}
