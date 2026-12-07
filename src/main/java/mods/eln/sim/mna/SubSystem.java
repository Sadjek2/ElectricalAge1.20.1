package mods.eln.sim.mna;

import mods.eln.sim.mna.component.Component;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.IDestructor;
import mods.eln.sim.mna.misc.ISubSystemProcessFlush;
import mods.eln.sim.mna.misc.ISubSystemProcessI;
import mods.eln.sim.mna.misc.MnaConst;
import mods.eln.sim.mna.state.State;
import mods.eln.sim.mna.state.VoltageState;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java 17 MNA linear subsystem solver ({@code A * x = I}).
 * <p>
 * Ported from {@code mods.eln.sim.mna.SubSystem} in ElectricalAge 1.7.10,
 * replacing {@code commons-math3} QR inversion with a self-contained Gauss-Jordan solver.
 */
public class SubSystem {
    public final ArrayList<Component> component = new ArrayList<>();
    public final List<State> states = new ArrayList<>();
    public final LinkedList<IDestructor> breakDestructor = new LinkedList<>();
    public final ArrayList<SubSystem> interSystemConnectivity = new ArrayList<>();
    private final ArrayList<ISubSystemProcessI> processI = new ArrayList<>();
    private final ArrayList<ISubSystemProcessFlush> processF = new ArrayList<>();
    private State[] statesTab;

    private final RootSystem root;
    private final double dt;
    private boolean matrixValid = false;

    private int stateCount;
    private double[][] matrixA;
    private boolean singularMatrix;

    private double[][] matrixAInv;
    private double[] rhsI;
    private double[] xTemp;
    private boolean breaked = false;

    public SubSystem(RootSystem root, double dt) {
        this.dt = dt;
        this.root = root;
    }

    public RootSystem getRoot() {
        return root;
    }

    public void invalidate() {
        matrixValid = false;
    }

    public void addComponent(Component c) {
        component.add(c);
        c.addToSubsystem(this);
        invalidate();
    }

    public void addState(State s) {
        states.add(s);
        s.setSubsystem(this);
        invalidate();
    }

    public void removeComponent(Component c) {
        component.remove(c);
        c.quitSubSystem();
        invalidate();
    }

    public void removeState(State s) {
        states.remove(s);
        s.quitSubSystem();
        invalidate();
    }

    public void removeProcess(ISubSystemProcessI p) {
        processI.remove(p);
        invalidate();
    }

    public void addComponent(Iterable<Component> iterable) {
        for (Component c : iterable) {
            addComponent(c);
        }
    }

    public void addState(Iterable<State> iterable) {
        for (State s : iterable) {
            addState(s);
        }
    }

    public void addProcess(ISubSystemProcessI p) {
        processI.add(p);
    }

    public void addProcess(ISubSystemProcessFlush p) {
        processF.add(p);
    }

    public void removeProcess(ISubSystemProcessFlush p) {
        processF.remove(p);
    }

    public void generateMatrix() {
        stateCount = states.size();
        matrixA = new double[stateCount][stateCount];
        rhsI = new double[stateCount];
        xTemp = new double[stateCount];

        int idx = 0;
        for (State s : states) {
            s.setId(idx++);
        }

        for (Component c : component) {
            c.applyToSubsystem(this);
        }

        double[][] inv = invertMatrix(matrixA);
        if (inv != null) {
            matrixAInv = inv;
            singularMatrix = false;
        } else {
            matrixAInv = null;
            singularMatrix = true;
        }

        statesTab = states.toArray(new State[0]);
        matrixValid = true;
    }

    /**
     * Inverts a square matrix using Gauss-Jordan elimination with partial pivoting.
     *
     * @return inverted matrix, or {@code null} if singular
     */
    private static double[][] invertMatrix(double[][] src) {
        int n = src.length;
        if (n == 0) {
            return new double[0][0];
        }
        double[][] aug = new double[n][2 * n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(src[i], 0, aug[i], 0, n);
            aug[i][n + i] = 1.0;
        }

        for (int col = 0; col < n; col++) {
            int pivot = col;
            double maxAbs = Math.abs(aug[col][col]);
            for (int row = col + 1; row < n; row++) {
                double abs = Math.abs(aug[row][col]);
                if (abs > maxAbs) {
                    maxAbs = abs;
                    pivot = row;
                }
            }
            if (maxAbs < 1e-18 || !Double.isFinite(maxAbs)) {
                return null;
            }
            if (pivot != col) {
                double[] tmp = aug[col];
                aug[col] = aug[pivot];
                aug[pivot] = tmp;
            }

            double diag = aug[col][col];
            for (int j = col; j < 2 * n; j++) {
                aug[col][j] /= diag;
            }
            for (int row = 0; row < n; row++) {
                if (row == col) {
                    continue;
                }
                double factor = aug[row][col];
                if (factor == 0.0) {
                    continue;
                }
                for (int j = col; j < 2 * n; j++) {
                    aug[row][j] -= factor * aug[col][j];
                }
            }
        }

        double[][] inv = new double[n][n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(aug[i], n, inv[i], 0, n);
        }
        return inv;
    }

    public synchronized SubSystemDebugSnapshot captureDebugSnapshot() {
        if (!matrixValid || matrixA == null) {
            generateMatrix();
        }

        double[][] matrixCopy = new double[stateCount][];
        for (int i = 0; i < stateCount; i++) {
            matrixCopy[i] = matrixA[i].clone();
        }
        double[] rhsCopy = rhsI != null ? rhsI.clone() : new double[0];

        String[] stateDescriptions = new String[stateCount];
        String[] stateOwners = new String[stateCount];
        for (int idx = 0; idx < stateCount; idx++) {
            State state = states.get(idx);
            stateDescriptions[idx] = describeState(state);
            stateOwners[idx] = state != null ? state.getOwner() : null;
        }

        String[] componentDescriptions = new String[component.size()];
        String[] componentOwners = new String[component.size()];
        int[][] componentConnections = new int[component.size()][];
        for (int idx = 0; idx < component.size(); idx++) {
            Component c = component.get(idx);
            componentDescriptions[idx] = describeComponent(c);
            componentOwners[idx] = c != null ? c.getOwner() : null;
            State[] connected = c.getConnectedStates();
            if (connected == null) {
                componentConnections[idx] = new int[0];
            } else {
                int[] connectionIds = new int[connected.length];
                for (int sIdx = 0; sIdx < connected.length; sIdx++) {
                    State state = connected[sIdx];
                    connectionIds[sIdx] = state != null ? state.getId() : -1;
                }
                componentConnections[idx] = connectionIds;
            }
        }

        return new SubSystemDebugSnapshot(
                matrixCopy,
                rhsCopy,
                stateDescriptions,
                stateOwners,
                componentDescriptions,
                componentOwners,
                componentConnections,
                singularMatrix
        );
    }

    private String describeState(State state) {
        if (state == null) {
            return "null";
        }
        StringBuilder builder = new StringBuilder();
        builder.append('#').append(state.getId()).append(' ').append(state.getClass().getSimpleName());
        String owner = state.getOwner();
        if (owner != null && !owner.isEmpty()) {
            builder.append(" [").append(owner).append(']');
        }
        if (state instanceof VoltageState vs) {
            builder.append(String.format(Locale.ROOT, " %.4fV", vs.getVoltage()));
        }
        return builder.toString();
    }

    private String describeComponent(Component component) {
        if (component == null) {
            return "null";
        }
        StringBuilder builder = new StringBuilder(component.getClass().getSimpleName());
        String owner = component.getOwner();
        if (owner != null && !owner.isEmpty()) {
            builder.append(" [").append(owner).append(']');
        }
        return builder.toString();
    }

    public void addToA(State a, State b, double v) {
        if (a == null || b == null) {
            return;
        }
        matrixA[a.getId()][b.getId()] += v;
    }

    public void addToI(State s, double v) {
        if (s == null) {
            return;
        }
        rhsI[s.getId()] += v;
    }

    public void step() {
        stepCalc();
        stepFlush();
    }

    public void stepCalc() {
        if (!matrixValid) {
            generateMatrix();
        }

        if (!singularMatrix) {
            for (int y = 0; y < stateCount; y++) {
                rhsI[y] = 0.0;
            }
            for (ISubSystemProcessI p : processI) {
                p.simProcessI(this);
            }

            for (int row = 0; row < stateCount; row++) {
                double sum = 0.0;
                for (int col = 0; col < stateCount; col++) {
                    sum += matrixAInv[row][col] * rhsI[col];
                }
                xTemp[row] = sum;
            }
        }
    }

    public double solve(State pin) {
        if (!matrixValid) {
            generateMatrix();
        }

        if (!singularMatrix) {
            for (int y = 0; y < stateCount; y++) {
                rhsI[y] = 0.0;
            }
            for (ISubSystemProcessI p : processI) {
                p.simProcessI(this);
            }

            int row = pin.getId();
            double sum = 0.0;
            for (int col = 0; col < stateCount; col++) {
                sum += matrixAInv[row][col] * rhsI[col];
            }
            return sum;
        }
        return 0.0;
    }

    public void stepFlush() {
        if (!singularMatrix) {
            for (int idx = 0; idx < stateCount; idx++) {
                statesTab[idx].state = xTemp[idx];
            }
        } else {
            for (int idx = 0; idx < stateCount; idx++) {
                statesTab[idx].state = 0.0;
            }
        }

        for (ISubSystemProcessFlush p : processF) {
            p.simProcessFlush();
        }
    }

    public boolean contains(State state) {
        return states.contains(state);
    }

    public void setX(State s, double value) {
        s.state = value;
    }

    public double getX(State s) {
        return s.state;
    }

    public double getXSafe(State pin) {
        return pin == null ? 0.0 : getX(pin);
    }

    public boolean breakSystem() {
        if (breaked) {
            return false;
        }
        while (!breakDestructor.isEmpty()) {
            breakDestructor.pop().destruct();
        }

        for (Component c : component) {
            c.quitSubSystem();
        }
        for (State s : states) {
            s.quitSubSystem();
        }

        if (root != null) {
            for (Component c : component) {
                c.returnToRootSystem(root);
            }
            for (State s : states) {
                s.returnToRootSystem(root);
            }
            root.systems.remove(this);
        }

        invalidate();
        breaked = true;
        return true;
    }

    public double getDt() {
        return dt;
    }

    public boolean isSingular() {
        return singularMatrix;
    }

    public int componentSize() {
        return component.size();
    }

    public static class Thevenin {
        public double resistance;
        public double voltage;

        public boolean isHighImpedance() {
            return resistance > 1e8;
        }
    }

    public Thevenin getTh(State d, VoltageSource voltageSource) {
        Thevenin thevenin = new Thevenin();
        double originalVoltage = d.state;

        double testVoltage = originalVoltage + 5.0;
        voltageSource.setVoltage(testVoltage);
        double testCurrent = solve(voltageSource.getCurrentState());

        voltageSource.setVoltage(originalVoltage);
        double originalCurrent = solve(voltageSource.getCurrentState());

        double theveninResistance = (testVoltage - originalVoltage) / (originalCurrent - testCurrent);
        double theveninVoltage;
        if (theveninResistance > 1e19 || theveninResistance < 0.0) {
            theveninVoltage = 0.0;
            theveninResistance = 1e19;
        } else {
            theveninVoltage = testVoltage + theveninResistance * testCurrent;
        }
        voltageSource.setVoltage(originalVoltage);

        thevenin.resistance = theveninResistance;
        thevenin.voltage = theveninVoltage;

        if (Double.isNaN(thevenin.voltage) || Double.isNaN(thevenin.resistance)) {
            thevenin.voltage = originalVoltage;
            thevenin.resistance = MnaConst.highImpedance;
        }

        return thevenin;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Component c : component) {
            if (c != null) {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
