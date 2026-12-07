package mods.eln.sim.destruct;

import mods.eln.sim.mna.component.Resistor;

/**
 * Monitors dissipated power on a {@link Resistor} and triggers destruction on sustained overpower.
 * Compatible with {@code IProcess} via method reference {@code watchdog::process}.
 * <p>
 * Ported from {@code ResistorPowerWatchdog.kt} in ElectricalAge 1.7.10.
 */
public class ResistorPowerWatchdog extends ValueWatchdog {
    private final Resistor resistor;

    public ResistorPowerWatchdog(Resistor resistor) {
        this.resistor = resistor;
    }

    public ResistorPowerWatchdog setMaximumPower(double maximumPower) {
        this.max = maximumPower;
        this.min = -1.0;
        this.timeoutReset = maximumPower * 0.20 * 5.0;
        return this;
    }

    @Override
    public double getValue() {
        return resistor.getPower();
    }
}
