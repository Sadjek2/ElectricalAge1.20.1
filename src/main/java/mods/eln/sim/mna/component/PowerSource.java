package mods.eln.sim.mna.component;

import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.misc.IRootSystemPreStepProcess;
import mods.eln.sim.mna.state.State;

public class PowerSource extends VoltageSource implements IRootSystemPreStepProcess {
    private double power;
    private double maximumVoltage;
    private double maximumCurrent;

    public PowerSource(String name, State aPin) {
        super(name, aPin, null);
    }

    public void setPower(double P) {
        this.power = P;
    }

    public void setMaximums(double Umax, double Imax) {
        this.maximumVoltage = Umax;
        this.maximumCurrent = Imax;
    }

    public void setMaximumCurrent(double maximumCurrent) {
        this.maximumCurrent = maximumCurrent;
    }

    public void setMaximumVoltage(double maximumVoltage) {
        this.maximumVoltage = maximumVoltage;
    }

    public double getPower() {
        return power;
    }

    public double getMaximumVoltage() {
        return maximumVoltage;
    }

    public double getMaximumCurrent() {
        return maximumCurrent;
    }

    @Override
    public void quitSubSystem() {
        if (getSubSystem() != null && getSubSystem().getRoot() != null) {
            getSubSystem().getRoot().removeProcess(this);
        }
        super.quitSubSystem();
    }

    @Override
    public void addToSubsystem(SubSystem s) {
        super.addToSubsystem(s);
        if (s.getRoot() != null) {
            s.getRoot().addProcess(this);
        }
    }

    @Override
    public void rootSystemPreStepProcess() {
        SubSystem.Thevenin t = aPin.getSubSystem().getTh(aPin, this);

        double u = (Math.sqrt(t.voltage * t.voltage + 4.0 * power * t.resistance) + t.voltage) / 2.0;
        u = Math.min(Math.min(u, maximumVoltage), t.voltage + t.resistance * maximumCurrent);
        if (Double.isNaN(u)) {
            u = 0.0;
        }
        if (u < t.voltage) {
            u = t.voltage;
        }

        setVoltage(u);
    }

    public double getEffectivePower() {
        return getVoltage() * getCurrent();
    }
}
