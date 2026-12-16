package mods.eln.sim.mna.component;

import mods.eln.sim.mna.RootSystem;
import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.misc.ISubSystemProcessFlush;
import mods.eln.sim.mna.state.State;

import java.util.Iterator;
import java.util.LinkedList;

public class Line extends Resistor implements ISubSystemProcessFlush, IAbstractor {
    public LinkedList<Resistor> resistors = new LinkedList<>(); // from a to b
    public LinkedList<State> states = new LinkedList<>(); // from a to b

    private boolean ofInterSystem;

    @Override
    public boolean canBeReplacedByInterSystem() {
        return ofInterSystem;
    }

    public void recalculateResistance() {
        double resistance = 0.0;
        for (Resistor r : resistors) {
            resistance += r.getResistance();
        }
        setResistance(resistance);
    }

    private void restoreResistorIntoCircuit() {
        this.breakConnection();
    }

    public static void newLine(RootSystem root, LinkedList<Resistor> resistors, LinkedList<State> states) {
        if (resistors.size() > 1) {
            Resistor first = resistors.getFirst();
            Resistor last = resistors.getLast();
            State stateBefore = first.aPin == states.getFirst() ? first.bPin : first.aPin;
            State stateAfter = last.aPin == states.getLast() ? last.bPin : last.aPin;

            Line line = new Line();
            line.resistors = resistors;
            line.states = states;
            line.recalculateResistance();
            root.addComponents.removeAll(resistors);
            root.addStates.removeAll(states);
            root.addComponents.add(line);
            line.connectTo(stateBefore, stateAfter);

            root.addProcess(line);

            for (Resistor r : resistors) {
                r.abstractedBy = line;
                line.ofInterSystem |= r.canBeReplacedByInterSystem();
            }

            for (State s : states) {
                s.abstractedBy = line;
            }
        }
    }

    @Override
    public void returnToRootSystem(RootSystem root) {
        for (Resistor r : resistors) {
            r.abstractedBy = null;
        }
        for (State s : states) {
            s.abstractedBy = null;
        }

        restoreResistorIntoCircuit();

        root.addStates.addAll(states);
        root.addComponents.addAll(resistors);

        root.removeProcess(this);
    }

    @Override
    public void simProcessFlush() {
        double aV = aPin != null ? aPin.state : 0.0;
        double bV = bPin != null ? bPin.state : 0.0;
        double current = (aV - bV) * getResistanceInverse();
        double voltage = aV;
        Iterator<Resistor> ir = resistors.iterator();

        for (State s : states) {
            Resistor r = ir.next();
            voltage -= r.getResistance() * current;
            s.state = voltage;
        }
    }

    @Override
    public void addToSubsystem(SubSystem s) {
        s.addProcess(this);
        super.addToSubsystem(s);
    }

    @Override
    public void quitSubSystem() {
        if (subSystem != null) {
            subSystem.removeProcess((ISubSystemProcessFlush) this);
        }
        super.quitSubSystem();
    }

    @Override
    public void dirty(Component component) {
        recalculateResistance();
        if (isAbstracted()) {
            abstractedBy.dirty(this);
        }
    }

    @Override
    public SubSystem getAbstractorSubSystem() {
        return getSubSystem();
    }
}
