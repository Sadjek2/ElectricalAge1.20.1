package mods.eln.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java DC Nodal Analysis (MNA-style) circuit solver without any Minecraft dependencies.
 * <p>
 * Models nodes connected by series resistors (cables, closed switches), voltage sources
 * (generators with internal resistance), and loads to ground (lamps, machines).
 */
public final class CircuitNetwork {
    private static final double MIN_RESISTANCE = 1e-4;
    private static final double LEAKAGE_CONDUCTANCE = 1e-9;

    public record ResistorEdge(int nodeA, int nodeB, double resistance) {}
    public record LoadElement(int node, double resistance) {}
    public record SourceElement(int node, double voltage, double internalResistance, double maxCurrent) {
        public SourceElement(int node, double voltage, double internalResistance) {
            this(node, voltage, internalResistance, Double.POSITIVE_INFINITY);
        }
    }

    public record NodeResult(double voltage, double current, double power) {}

    private final int nodeCount;
    private final List<ResistorEdge> edges = new ArrayList<>();
    private final List<LoadElement> loads = new ArrayList<>();
    private final List<SourceElement> sources = new ArrayList<>();

    public CircuitNetwork(int nodeCount) {
        if (nodeCount < 0) {
            throw new IllegalArgumentException("nodeCount must be >= 0");
        }
        this.nodeCount = nodeCount;
    }

    public void addResistor(int nodeA, int nodeB, double resistanceOhms) {
        checkNode(nodeA);
        checkNode(nodeB);
        if (nodeA == nodeB) {
            return;
        }
        edges.add(new ResistorEdge(nodeA, nodeB, Math.max(resistanceOhms, MIN_RESISTANCE)));
    }

    public void addLoadToGround(int node, double resistanceOhms) {
        checkNode(node);
        loads.add(new LoadElement(node, Math.max(resistanceOhms, MIN_RESISTANCE)));
    }

    public void addVoltageSource(int node, double voltageVolts, double internalResistanceOhms) {
        addVoltageSource(node, voltageVolts, internalResistanceOhms, Double.POSITIVE_INFINITY);
    }

    /**
     * Adds a voltage source with an upper output current limit (modeling 1.7.10 {@code PowerSource.setMaximumCurrent}).
     */
    public void addVoltageSource(int node, double voltageVolts, double internalResistanceOhms, double maxCurrentAmps) {
        checkNode(node);
        double clampedMaxI = maxCurrentAmps > 0.0 ? maxCurrentAmps : Double.POSITIVE_INFINITY;
        sources.add(new SourceElement(node, voltageVolts, Math.max(internalResistanceOhms, MIN_RESISTANCE), clampedMaxI));
    }

    public NodeResult[] solve() {
        NodeResult[] results = new NodeResult[nodeCount];
        if (nodeCount == 0) {
            return results;
        }

        boolean[] currentLimited = new boolean[sources.size()];
        double[] voltages = solvePass(currentLimited);

        // Piecewise-linear pass: clamp any voltage source exceeding its maximum current limit
        boolean anyNewlyLimited = false;
        for (int idx = 0; idx < sources.size(); idx++) {
            SourceElement s = sources.get(idx);
            if (Double.isFinite(s.maxCurrent())) {
                double i = (s.voltage() - voltages[s.node()]) / s.internalResistance();
                if (i > s.maxCurrent() + 1e-6) {
                    currentLimited[idx] = true;
                    anyNewlyLimited = true;
                }
            }
        }
        if (anyNewlyLimited) {
            voltages = solvePass(currentLimited);
        }

        double[] edgeCurrentSum = new double[nodeCount];
        double[] edgePowerSum = new double[nodeCount];
        for (ResistorEdge e : edges) {
            double dv = voltages[e.nodeA()] - voltages[e.nodeB()];
            double current = Math.abs(dv) / e.resistance();
            double power = current * current * e.resistance();
            edgeCurrentSum[e.nodeA()] += current;
            edgeCurrentSum[e.nodeB()] += current;
            edgePowerSum[e.nodeA()] += 0.5 * power;
            edgePowerSum[e.nodeB()] += 0.5 * power;
        }

        double[] loadCurrent = new double[nodeCount];
        double[] loadPower = new double[nodeCount];
        for (LoadElement l : loads) {
            double v = voltages[l.node()];
            double i = Math.abs(v) / l.resistance();
            loadCurrent[l.node()] += i;
            loadPower[l.node()] += v * v / l.resistance();
        }

        double[] sourceCurrent = new double[nodeCount];
        double[] sourcePower = new double[nodeCount];
        for (int idx = 0; idx < sources.size(); idx++) {
            SourceElement s = sources.get(idx);
            double v = voltages[s.node()];
            double i = currentLimited[idx]
                    ? s.maxCurrent()
                    : Math.abs(s.voltage() - v) / s.internalResistance();
            sourceCurrent[s.node()] += i;
            sourcePower[s.node()] += Math.abs(v) * i;
        }

        for (int i = 0; i < nodeCount; i++) {
            double v = Math.abs(voltages[i]) < 1e-6 ? 0.0 : voltages[i];
            double totalThroughCurrent = 0.5 * (edgeCurrentSum[i] + loadCurrent[i] + sourceCurrent[i]);
            if (totalThroughCurrent < 1e-6) {
                totalThroughCurrent = 0.0;
            }
            double power = loadPower[i] > 0.0
                    ? loadPower[i]
                    : (sourcePower[i] > 0.0 ? sourcePower[i] : edgePowerSum[i]);
            if (power < 1e-6) {
                power = 0.0;
            }
            results[i] = new NodeResult(v, totalThroughCurrent, power);
        }

        return results;
    }

    private double[] solvePass(boolean[] currentLimited) {
        double[][] g = new double[nodeCount][nodeCount];
        double[] rhs = new double[nodeCount];

        // Tiny leakage to ground prevents singular matrices on floating islands.
        for (int i = 0; i < nodeCount; i++) {
            g[i][i] = LEAKAGE_CONDUCTANCE;
        }

        for (ResistorEdge e : edges) {
            double cond = 1.0 / e.resistance();
            g[e.nodeA()][e.nodeA()] += cond;
            g[e.nodeB()][e.nodeB()] += cond;
            g[e.nodeA()][e.nodeB()] -= cond;
            g[e.nodeB()][e.nodeA()] -= cond;
        }

        for (LoadElement l : loads) {
            g[l.node()][l.node()] += 1.0 / l.resistance();
        }

        for (int idx = 0; idx < sources.size(); idx++) {
            SourceElement s = sources.get(idx);
            if (currentLimited[idx]) {
                rhs[s.node()] += s.maxCurrent();
            } else {
                double cond = 1.0 / s.internalResistance();
                g[s.node()][s.node()] += cond;
                rhs[s.node()] += s.voltage() * cond;
            }
        }

        return solveLinearSystem(g, rhs);
    }

    private void checkNode(int node) {
        if (node < 0 || node >= nodeCount) {
            throw new IndexOutOfBoundsException("Node index out of range: " + node);
        }
    }

    private static double[] solveLinearSystem(double[][] a, double[] b) {
        int n = b.length;
        double[][] m = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(a[i], 0, m[i], 0, n);
            m[i][n] = b[i];
        }

        for (int col = 0; col < n; col++) {
            int pivot = col;
            double maxAbs = Math.abs(m[col][col]);
            for (int row = col + 1; row < n; row++) {
                double abs = Math.abs(m[row][col]);
                if (abs > maxAbs) {
                    maxAbs = abs;
                    pivot = row;
                }
            }

            if (pivot != col) {
                double[] tmp = m[col];
                m[col] = m[pivot];
                m[pivot] = tmp;
            }

            double diag = m[col][col];
            if (Math.abs(diag) < 1e-15) {
                continue;
            }

            for (int row = col + 1; row < n; row++) {
                double factor = m[row][col] / diag;
                if (factor == 0.0) {
                    continue;
                }
                for (int k = col; k <= n; k++) {
                    m[row][k] -= factor * m[col][k];
                }
            }
        }

        double[] x = new double[n];
        for (int row = n - 1; row >= 0; row--) {
            double diag = m[row][row];
            if (Math.abs(diag) < 1e-15) {
                x[row] = 0.0;
                continue;
            }
            double sum = m[row][n];
            for (int col = row + 1; col < n; col++) {
                sum -= m[row][col] * x[col];
            }
            x[row] = sum / diag;
        }
        return x;
    }
}
