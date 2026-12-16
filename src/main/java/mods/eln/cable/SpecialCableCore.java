package mods.eln.cable;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for {@link SpecialCableTier} cables.
 * <ul>
 *     <li>{@code SIGNAL} / {@code RS485}: low-resistance signal bus with voltage watchdog.</li>
 *     <li>{@code GROUND}: ties connected node to MNA ground through a {@code 0.001 Ohm} bond.</li>
 *     <li>{@code CURRENT_LIMIT}: monitors current and trips/destructs if sustained overcurrent occurs.</li>
 * </ul>
 */
public class SpecialCableCore {
    public static final double GROUND_BOND_RESISTANCE = 0.001;

    private final SpecialCableTier tier;
    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final @Nullable Resistor groundResistor;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess watchdogProcess;

    private double overcurrentAccumulator = 0.0;
    private @Nullable IDestructible destructible;
    private @Nullable Simulator attachedSimulator;
    private boolean destroyed = false;

    public SpecialCableCore(SpecialCableTier tier) {
        this(tier, null);
    }

    public SpecialCableCore(SpecialCableTier tier, @Nullable DoubleSupplier randomSupplier) {
        this.tier = tier;
        this.electricalLoad.setSerialResistance(tier.getSerialResistanceOhm());
        if (tier.getKind() == SpecialCableTier.Kind.GROUND) {
            this.groundResistor = new Resistor(electricalLoad, null);
            this.groundResistor.setResistance(GROUND_BOND_RESISTANCE);
        } else {
            this.groundResistor = null;
        }
        this.voltageWatchdog = randomSupplier != null
                ? new VoltageWatchdog(electricalLoad::getVoltage, randomSupplier)
                : new VoltageWatchdog(electricalLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(tier.getMaxVoltageV());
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
        if (groundResistor != null) {
            simulator.addElectricalComponent(groundResistor);
        }
        simulator.addSlowProcess(watchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(watchdogProcess);
        if (groundResistor != null) {
            target.removeElectricalComponent(groundResistor);
        }
        target.removeElectricalLoad(electricalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public SpecialCableTier getTier() {
        return tier;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    private void stepWatchdog(double dtSeconds) {
        if (destroyed) {
            return;
        }
        boolean overVoltage = voltageWatchdog.process(dtSeconds);
        boolean overCurrent = false;
        if (tier.getKind() == SpecialCableTier.Kind.CURRENT_LIMIT) {
            double current = Math.abs(electricalLoad.getCurrent());
            if (current > tier.getMaxCurrentA()) {
                overcurrentAccumulator += Math.max(0.0, dtSeconds);
                if (overcurrentAccumulator >= 1.5) {
                    overCurrent = true;
                }
            } else {
                overcurrentAccumulator = Math.max(0.0, overcurrentAccumulator - dtSeconds);
            }
        }
        if (overVoltage || overCurrent) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }
}
