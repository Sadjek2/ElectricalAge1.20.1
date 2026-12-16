package mods.eln.sim.mna.process;

import mods.eln.sim.mna.SubSystem.Thevenin;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.IRootSystemPreStepProcess;
import mods.eln.sim.mna.state.State;

public class TransformerInterSystemProcess implements IRootSystemPreStepProcess {
    private final State aState;
    private final State bState;
    private final VoltageSource aVoltageSource;
    private final VoltageSource bVoltageSource;
    private double ratio = 1.0;

    public TransformerInterSystemProcess(
            State aState,
            State bState,
            VoltageSource aVoltageSource,
            VoltageSource bVoltageSource
    ) {
        this.aState = aState;
        this.bState = bState;
        this.aVoltageSource = aVoltageSource;
        this.bVoltageSource = bVoltageSource;
    }

    @Override
    public void rootSystemPreStepProcess() {
        Thevenin a = aVoltageSource.getSubSystem().getTh(aState, aVoltageSource);
        Thevenin b = bVoltageSource.getSubSystem().getTh(bState, bVoltageSource);

        double voltage = (a.voltage * b.resistance + ratio * b.voltage * a.resistance)
                / (b.resistance + ratio * ratio * a.resistance);
        if (Double.isNaN(voltage)) {
            voltage = 0.0;
        }

        aVoltageSource.setVoltage(voltage);
        bVoltageSource.setVoltage(voltage * ratio);
    }

    public void setRatio(double ratio) {
        this.ratio = ratio;
    }

    public double getRatio() {
        return this.ratio;
    }
}
