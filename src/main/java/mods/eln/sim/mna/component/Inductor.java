package mods.eln.sim.mna.component;

import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.misc.ISubSystemProcessI;
import mods.eln.sim.mna.state.CurrentState;
import mods.eln.sim.mna.state.State;

public class Inductor extends Bipole implements ISubSystemProcessI {
    private final String name;
    private double inductance = 0.0;
    private double inductancePerStep;
    private final CurrentState currentState = new CurrentState();

    public Inductor(String name) {
        this.name = name;
    }

    public Inductor(String name, State aPin, State bPin) {
        super(aPin, bPin);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public double getCurrent() {
        return currentState.state;
    }

    public double getInductance() {
        return inductance;
    }

    public void setInductance(double inductance) {
        this.inductance = inductance;
        dirty();
    }

    public double getEnergy() {
        double current = getCurrent();
        return current * current * inductance / 2.0;
    }

    @Override
    public void applyToSubsystem(SubSystem s) {
        inductancePerStep = -inductance / s.getDt();

        s.addToA(aPin, currentState, 1.0);
        s.addToA(bPin, currentState, -1.0);
        s.addToA(currentState, aPin, 1.0);
        s.addToA(currentState, bPin, -1.0);
        s.addToA(currentState, currentState, inductancePerStep);
    }

    @Override
    public void simProcessI(SubSystem s) {
        s.addToI(currentState, inductancePerStep * currentState.state);
    }

    @Override
    public void quitSubSystem() {
        if (subSystem != null) {
            subSystem.states.remove(getCurrentState());
            subSystem.removeProcess(this);
        }
        super.quitSubSystem();
    }

    @Override
    public void addToSubsystem(SubSystem s) {
        super.addToSubsystem(s);
        s.addState(getCurrentState());
        s.addProcess(this);
    }

    public CurrentState getCurrentState() {
        return currentState;
    }

    public void resetStates() {
        currentState.state = 0.0;
    }
}
