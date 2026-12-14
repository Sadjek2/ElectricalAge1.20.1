package mods.eln.cable;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.heater.ElectricalLoadHeatThermalLoad;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for high-voltage cables ({@code 200V}, {@code 800V}, {@code 3200V}).
 * <p>
 * Owns a line-simplifiable {@link ElectricalLoad}, a slow {@link ThermalLoad},
 * Joule heating via {@link ElectricalLoadHeatThermalLoad}, and both {@link ThermalWatchdog}
 * and {@link VoltageWatchdog} overload protections.
 */
public class HvCableCore {
    private final HvCableTier tier;
    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ElectricalLoadHeatThermalLoad heatProcess;
    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog voltageWatchdog;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public HvCableCore(HvCableTier tier) {
        this(tier, null);
    }

    /**
     * Creates a cable core with an optional deterministic random-factor supplier
     * for {@link ThermalWatchdog} and {@link VoltageWatchdog} (useful in unit tests).
     */
    public HvCableCore(HvCableTier tier, DoubleSupplier watchdogRandomSupplier) {
        this.tier = Objects.requireNonNull(tier, "tier must not be null");

        this.electricalLoad.setCanBeSimplifiedByLine(true);
        this.electricalLoad.setSerialResistance(tier.seriesResistanceOhm());

        this.thermalLoad.set(tier.thermalRs(), tier.thermalRp(), tier.thermalCapacity());
        this.thermalLoad.setAsSlow();

        this.heatProcess = new ElectricalLoadHeatThermalLoad(electricalLoad, thermalLoad)
                .limitTemperatureRate(tier.thermalSelfHeatingRateLimit());

        if (watchdogRandomSupplier != null) {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier);
            this.voltageWatchdog = new VoltageWatchdog(electricalLoad::getVoltage, watchdogRandomSupplier);
        } else {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature);
            this.voltageWatchdog = new VoltageWatchdog(electricalLoad::getVoltage);
        }

        this.thermalWatchdog.setTemperatureLimits(
                tier.thermalWarmLimitRelC(),
                tier.thermalCoolLimitRelC()
        );
        this.voltageWatchdog.setNominalVoltage(tier.nominalVoltage());
    }

    /**
     * Registers all electrical/thermal loads and heating processes in {@code simulator}.
     */
    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;

        simulator.addElectricalLoad(electricalLoad);
        simulator.addThermalLoad(thermalLoad);
        simulator.addThermalSlowProcess(heatProcess);
    }

    /**
     * Unregisters all owned loads and processes from {@code simulator}.
     */
    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeThermalSlowProcess(heatProcess);
        simulator.removeThermalLoad(thermalLoad);
        simulator.removeElectricalLoad(electricalLoad);

        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    /**
     * Evaluates thermal and voltage watchdogs after a simulation tick and enqueues
     * destruction into {@link Simulator#addToDestructableSet(IDestructible)} if tripped.
     */
    public void postSimulatorStep(double dtSeconds) {
        if (destroyed) {
            return;
        }
        boolean tripped = thermalWatchdog.process(dtSeconds)
                | voltageWatchdog.process(dtSeconds);
        if (tripped) {
            destroyed = true;
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public HvCableTier getTier() {
        return tier;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ElectricalLoadHeatThermalLoad getHeatProcess() {
        return heatProcess;
    }

    public ThermalWatchdog getThermalWatchdog() {
        return thermalWatchdog;
    }

    public VoltageWatchdog getVoltageWatchdog() {
        return voltageWatchdog;
    }

    public double getVoltage() {
        return electricalLoad.getVoltage();
    }

    public double getCurrent() {
        return electricalLoad.getCurrent();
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

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public boolean isAttached() {
        return attachedSimulator != null;
    }
}
