package mods.eln.sim.mna.component;

import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.state.CurrentState;
import mods.eln.sim.mna.state.State;

public class Transformer extends Bipole {
    public final CurrentState aCurrentState = new CurrentState();
    public final CurrentState bCurrentState = new CurrentState();
    private double ratio = 1.0;

    public Transformer() {
    }

    public Transformer(State aPin, State bPin) {
        super(aPin, bPin);
    }

    public void setRatio(double ratio) {
        this.ratio = ratio;
        dirty();
    }

    public double getRatio() {
        return ratio;
    }

    @Override
    public void quitSubSystem() {
        if (subSystem != null) {
            subSystem.states.remove(aCurrentState);
            subSystem.states.remove(bCurrentState);
        }
        super.quitSubSystem();
    }

    @Override
    public void addToSubsystem(SubSystem s) {
        super.addToSubsystem(s);
        s.addState(aCurrentState);
        s.addState(bCurrentState);
    }

    @Override
    public void applyToSubsystem(SubSystem s) {
        s.addToA(bPin, bCurrentState, 1.0);
        s.addToA(bCurrentState, bPin, 1.0);
        s.addToA(bCurrentState, aPin, -ratio);

        s.addToA(aPin, aCurrentState, 1.0);
        s.addToA(aCurrentState, aPin, 1.0);
        s.addToA(aCurrentState, bPin, -1.0 / ratio);

        s.addToA(aCurrentState, aCurrentState, 1.0);
        s.addToA(aCurrentState, bCurrentState, ratio);
        s.addToA(bCurrentState, aCurrentState, 1.0);
        s.addToA(bCurrentState, bCurrentState, ratio);
    }

    @Override
    public double getCurrent() {
        return 0.0;
    }
}
