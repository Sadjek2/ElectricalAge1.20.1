package mods.eln.sim.mna;

import mods.eln.sim.mna.component.Component;
import mods.eln.sim.mna.component.InterSystemAbstraction;
import mods.eln.sim.mna.component.Line;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.misc.IRootSystemPreStepProcess;
import mods.eln.sim.mna.misc.ISubSystemProcessFlush;
import mods.eln.sim.mna.state.State;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java 17 top-level MNA solver orchestrator.
 * <p>
 * Partitions electrical networks into independent {@link SubSystem}s (with line simplification
 * and {@link InterSystemAbstraction} bridges for large graphs) and advances them each step.
 * Ported from {@code mods.eln.sim.mna.RootSystem} in ElectricalAge 1.7.10.
 */
public class RootSystem {
    private static final int MAX_SUBSYSTEM_SIZE = 100;

    private final double dt;
    private final int interSystemOverSampling;

    public final ArrayList<SubSystem> systems = new ArrayList<>();
    public final Set<Component> addComponents = new HashSet<>();
    public final HashSet<State> addStates = new HashSet<>();

    private final ArrayList<ISubSystemProcessFlush> processF = new ArrayList<>();
    private final ArrayList<IRootSystemPreStepProcess> processPre = new ArrayList<>();

    public RootSystem(double dt, int interSystemOverSampling) {
        this.dt = dt;
        this.interSystemOverSampling = interSystemOverSampling;
    }

    public void addComponent(Component c) {
        addComponents.add(c);
        c.onAddToRootSystem();

        for (State s : c.getConnectedStates()) {
            if (s == null) {
                continue;
            }
            if (s.getSubSystem() != null) {
                breakSystems(s.getSubSystem());
            }
        }
    }

    public void removeComponent(Component c) {
        SubSystem system = c.getSubSystem();
        if (system != null) {
            breakSystems(system);
        }
        addComponents.remove(c);
        c.onRemoveFromRootSystem();
    }

    public void addState(State s) {
        for (Component c : new ArrayList<>(s.getConnectedComponentsNotAbstracted())) {
            if (c.getSubSystem() != null) {
                breakSystems(c.getSubSystem());
            }
        }
        addStates.add(s);
    }

    public void removeState(State s) {
        SubSystem system = s.getSubSystem();
        if (system != null) {
            breakSystems(system);
        }
        addStates.remove(s);
    }

    public void generate() {
        if (!addComponents.isEmpty() || !addStates.isEmpty()) {
            generateLine();
            generateSystems();
            generateInterSystems();
        }
    }

    private boolean isValidForLine(State s) {
        if (!s.canBeSimplifiedByLine()) {
            return false;
        }
        List<Component> sc = s.getConnectedComponentsNotAbstracted();
        if (sc.size() != 2) {
            return false;
        }
        for (Component c : sc) {
            if (!(c instanceof Resistor)) {
                return false;
            }
        }
        return true;
    }

    private void generateLine() {
        Set<State> stateScope = new HashSet<>();
        for (State s : addStates) {
            if (isValidForLine(s)) {
                stateScope.add(s);
            }
        }

        while (!stateScope.isEmpty()) {
            State sRoot = stateScope.iterator().next();

            State sPtr = sRoot;
            Resistor rPtr = (Resistor) sPtr.getConnectedComponentsNotAbstracted().get(0);
            while (true) {
                for (Component c : sPtr.getConnectedComponentsNotAbstracted()) {
                    if (c != rPtr) {
                        rPtr = (Resistor) c;
                        break;
                    }
                }
                State sNext = null;
                if (sPtr != rPtr.aPin) {
                    sNext = rPtr.aPin;
                } else if (sPtr != rPtr.bPin) {
                    sNext = rPtr.bPin;
                }
                if (sNext == null || sNext == sRoot || !stateScope.contains(sNext)) {
                    break;
                }
                sPtr = sNext;
            }

            LinkedList<State> lineStates = new LinkedList<>();
            LinkedList<Resistor> lineResistors = new LinkedList<>();

            lineResistors.add(rPtr);
            while (true) {
                lineStates.add(sPtr);
                stateScope.remove(sPtr);
                for (Component c : sPtr.getConnectedComponentsNotAbstracted()) {
                    if (c != rPtr) {
                        rPtr = (Resistor) c;
                        break;
                    }
                }
                lineResistors.add(rPtr);

                State sNext = null;
                if (sPtr != rPtr.aPin) {
                    sNext = rPtr.aPin;
                } else if (sPtr != rPtr.bPin) {
                    sNext = rPtr.bPin;
                }
                if (sNext == null || !stateScope.contains(sNext)) {
                    break;
                }
                sPtr = sNext;
            }

            if (lineResistors.getFirst() == lineResistors.getLast()) {
                lineResistors.pop();
                lineStates.pop();
            }

            Line.newLine(this, lineResistors, lineStates);
        }
    }

    private void generateSystems() {
        LinkedList<State> firstState = new LinkedList<>();
        for (State s : addStates) {
            if (s.mustBeFarFromInterSystem()) {
                firstState.add(s);
            }
        }

        for (State s : firstState) {
            if (s.getSubSystem() == null) {
                buildSubSystem(s);
            }
        }

        while (!addStates.isEmpty()) {
            State root = addStates.iterator().next();
            buildSubSystem(root);
        }
    }

    public void generateInterSystems() {
        Iterator<Component> ic = addComponents.iterator();
        while (ic.hasNext()) {
            Component c = ic.next();
            if (!(c instanceof Resistor r)) {
                continue;
            }
            if (r.aPin == null || r.bPin == null) {
                continue;
            }
            if (r.aPin.getSubSystem() != null && r.bPin.getSubSystem() != null) {
                new InterSystemAbstraction(this, r);
                ic.remove();
            }
        }
    }

    public void step() {
        generate();
        for (int idx = 0; idx < interSystemOverSampling; idx++) {
            for (IRootSystemPreStepProcess p : processPre) {
                p.rootSystemPreStepProcess();
            }
        }

        for (SubSystem s : systems) {
            s.stepCalc();
        }
        for (SubSystem s : systems) {
            s.stepFlush();
        }
        for (ISubSystemProcessFlush p : processF) {
            p.simProcessFlush();
        }
    }

    private void buildSubSystem(State root) {
        Set<Component> componentSet = new HashSet<>();
        Set<State> stateSet = new HashSet<>();

        LinkedList<State> roots = new LinkedList<>();
        roots.push(root);
        buildSubSystem(roots, componentSet, stateSet);

        addComponents.removeAll(componentSet);
        addStates.removeAll(stateSet);

        SubSystem subSystem = new SubSystem(this, dt);
        subSystem.addState(stateSet);
        subSystem.addComponent(componentSet);

        systems.add(subSystem);
    }

    private void buildSubSystem(LinkedList<State> roots, Set<Component> componentSet, Set<State> stateSet) {
        boolean privateSystem = roots.getFirst().isPrivateSubSystem();

        while (!roots.isEmpty()) {
            State sExplored = roots.pollFirst();
            stateSet.add(sExplored);

            for (Component c : sExplored.getConnectedComponentsNotAbstracted()) {
                if (!privateSystem && roots.size() + stateSet.size() > MAX_SUBSYSTEM_SIZE && c.canBeReplacedByInterSystem()) {
                    continue;
                }
                if (componentSet.contains(c)) {
                    continue;
                }
                boolean noGo = false;
                for (State sNext : c.getConnectedStates()) {
                    if (sNext == null) {
                        continue;
                    }
                    if (sNext.getSubSystem() != null) {
                        noGo = true;
                        break;
                    }
                    if (sNext.isPrivateSubSystem() != privateSystem) {
                        noGo = true;
                        break;
                    }
                }

                if (noGo) {
                    continue;
                }
                componentSet.add(c);
                for (State sNext : c.getConnectedStates()) {
                    if (sNext == null || stateSet.contains(sNext)) {
                        continue;
                    }
                    roots.addLast(sNext);
                }
            }
        }
    }

    public void breakSystems(SubSystem sub) {
        if (sub.breakSystem()) {
            for (SubSystem s : sub.interSystemConnectivity) {
                breakSystems(s);
            }
        }
    }

    public int getSubSystemCount() {
        return systems.size();
    }

    public void addProcess(ISubSystemProcessFlush p) {
        processF.add(p);
    }

    public void removeProcess(ISubSystemProcessFlush p) {
        processF.remove(p);
    }

    public void addProcess(IRootSystemPreStepProcess p) {
        processPre.add(p);
    }

    public void removeProcess(IRootSystemPreStepProcess p) {
        processPre.remove(p);
    }

    public boolean isRegistered(State state) {
        return state.getSubSystem() != null || addStates.contains(state);
    }
}
