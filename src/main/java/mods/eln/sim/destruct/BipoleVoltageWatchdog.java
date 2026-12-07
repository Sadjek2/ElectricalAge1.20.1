package mods.eln.sim.destruct;

import mods.eln.sim.mna.component.Bipole;

/**
 * Monitors voltage across a {@link Bipole} and triggers destruction on sustained overvoltage.
 * Compatible with {@code IProcess} via method reference {@code watchdog::process}.
 * <p>
 * Ported from {@code BipoleVoltageWatchdog.kt} in ElectricalAge 1.7.10.
 */
public class BipoleVoltageWatchdog extends ValueWatchdog {
    private final Bipole bipole;

    public BipoleVoltageWatchdog(Bipole bipole) {
        this.bipole = bipole;
    }

    public BipoleVoltageWatchdog setNominalVoltage(double nominalVoltage) {
        this.max = nominalVoltage * 1.3;
        this.min = -this.max;
        this.timeoutReset = nominalVoltage * 0.10 * 5.0;
        return this;
    }

    @Override
    public double getValue() {
        return bipole.getVoltage();
    }
}
