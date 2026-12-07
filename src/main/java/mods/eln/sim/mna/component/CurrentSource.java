package mods.eln.sim.mna.component;

import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.misc.ISubSystemProcessI;
import mods.eln.sim.mna.state.State;

public class CurrentSource extends Bipole implements ISubSystemProcessI {
    private final String name;
    private double current;

    public CurrentSource(String name) {
        this.name = name;
    }

    public CurrentSource(String name, State pinA, State pinB) {
        super(pinA, pinB);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public CurrentSource setCurrent(double i) {
        this.current = i;
        return this;
    }

    @Override
    public double getCurrent() {
        return current;
    }

    @Override
    public void applyToSubsystem(SubSystem s) {
    }

    @Override
    public void addToSubsystem(SubSystem s) {
        super.addToSubsystem(s);
        s.addProcess(this);
    }

    @Override
    public void quitSubSystem() {
        if (subSystem != null) {
            subSystem.removeProcess(this);
        }
        super.quitSubSystem();
    }

    @Override
    public void simProcessI(SubSystem s) {
        s.addToI(aPin, current);
        s.addToI(bPin, -current);
    }
}
