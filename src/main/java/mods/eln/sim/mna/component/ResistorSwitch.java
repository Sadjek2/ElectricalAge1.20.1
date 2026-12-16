package mods.eln.sim.mna.component;

import mods.eln.sim.mna.misc.MnaConst;
import mods.eln.sim.mna.state.State;

public class ResistorSwitch extends Resistor {
    private final String name;
    private boolean state = false;
    protected double baseResistance = 1.0;

    public ResistorSwitch(String name, State aPin, State bPin) {
        super(aPin, bPin);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setState(boolean state) {
        this.state = state;
        setResistance(baseResistance);
    }

    @Override
    public Resistor setResistance(double resistance) {
        baseResistance = resistance;
        return super.setResistance(state ? resistance : MnaConst.highImpedance);
    }

    public boolean getState() {
        return state;
    }

    public double getBaseResistance() {
        return baseResistance;
    }
}
