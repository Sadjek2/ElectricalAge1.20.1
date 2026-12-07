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
    public record PowerSourceElement(
            int node,
            double targetPower,
            double maxVoltage,
            double internalResistance,
            double maxCurrent
    ) {}

    public record NodeResult(double voltage, double current, double power) {}

    private final int nodeCount;
    private final List<ResistorEdge> edges = new ArrayList<>();
    private final List<LoadElement> loads = new ArrayList<>();
    private final List<SourceElement> sources = new ArrayList<>();
    private final List<PowerSourceElement> powerSources = new ArrayList<>();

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

    /**
     * Adds a power-regulated voltage source using the 1.7.10 {@code PowerSource} Thevenin equivalent:
     * {@code U = (sqrt(U_th^2 + 4 * P * R_th) + U_th) / 2}, clamped by {@code maxVoltage} and {@code maxCurrent}.
     */
    public void addPowerSource(
            int node,
            double targetPowerWatts,
            double maxVoltageVolts,
            double internalResistanceOhms,
            double maxCurrentAmps
    ) {
        checkNode(node);
        double clampedMaxI = maxCurrentAmps > 0.0 ? maxCurrentAmps : Double.POSITIVE_INFINITY;
        powerSources.add(new PowerSourceElement(
                node,
                Math.max(0.0, targetPowerWatts),
                Math.max(0.0, maxVoltageVolts),
                Math.max(internalResistanceOhms, MIN_RESISTANCE),
                clampedMaxI
        ));
    }

    public NodeResult[] solve() {
        NodeResult[] results = new NodeResult[nodeCount];
        if (nodeCount == 0) {
            return results;
        }

        List<SourceElement> allSources = resolveAllSources();
        boolean[] currentLimited = new boolean[allSources.size()];
        double[] voltages = solvePass(allSources, currentLimited);

        // Piecewise-linear pass: clamp any voltage source exceeding its maximum current limit
        boolean anyNewlyLimited = false;
        for (int idx = 0; idx < allSources.size(); idx++) {
            SourceElement s = allSources.get(idx);
            if (Double.isFinite(s.maxCurrent())) {
                double i = (s.voltage() - voltages[s.node()]) / s.internalResistance();
                if (i > s.maxCurrent() + 1e-6) {
                    currentLimited[idx] = true;
                    anyNewlyLimited = true;
                }
            }
        }
        if (anyNewlyLimited) {
            voltages = solvePass(allSources, currentLimited);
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
        for (int idx = 0; idx < allSources.size(); idx++) {
            SourceElement s = allSources.get(idx);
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

    private List<SourceElement> resolveAllSources() {
        if (powerSources.isEmpty()) {
            return sources;
        }

        double[] psVoltages = new double[powerSources.size()];
        for (int i = 0; i < powerSources.size(); i++) {
            psVoltages[i] = powerSources.get(i).maxVoltage();
        }

        int iterations = powerSources.size() > 1 ? 6 : 1;
        for (int iter = 0; iter < iterations; iter++) {
            for (int psIdx = 0; psIdx < powerSources.size(); psIdx++) {
                PowerSourceElement ps = powerSources.get(psIdx);
                List<SourceElement> otherSources = new ArrayList<>(sources.size() + powerSources.size() - 1);
                otherSources.addAll(sources);
                for (int j = 0; j < powerSources.size(); j++) {
                    if (j != psIdx) {
                        PowerSourceElement other = powerSources.get(j);
                        otherSources.add(new SourceElement(
                                other.node(), psVoltages[j], other.internalResistance(), other.maxCurrent()
                        ));
                    }
                }

                double[] openCircuit = solvePass(otherSources, new boolean[otherSources.size()]);
                double uTh = openCircuit[ps.node()];

                double rNet = computeTheveninResistance(ps.node(), otherSources);
                double rTh = ps.internalResistance() + rNet;

                double u = (Math.sqrt(uTh * uTh + 4.0 * ps.targetPower() * rTh) + uTh) / 2.0;
                u = Math.min(Math.min(u, ps.maxVoltage()), uTh + rTh * ps.maxCurrent());
                if (Double.isNaN(u)) {
                    u = 0.0;
                }
                if (u < uTh) {
                    u = uTh;
                }
                psVoltages[psIdx] = u;
            }
        }

        List<SourceElement> resolved = new ArrayList<>(sources.size() + powerSources.size());
        resolved.addAll(sources);
        for (int i = 0; i < powerSources.size(); i++) {
            PowerSourceElement ps = powerSources.get(i);
            resolved.add(new SourceElement(ps.node(), psVoltages[i], ps.internalResistance(), ps.maxCurrent()));
        }
        return resolved;
    }

    private double computeTheveninResistance(int targetNode, List<SourceElement> otherSources) {
        double[][] g = new double[nodeCount][nodeCount];
        double[] rhs = new double[nodeCount];
        populatePassiveConductances(g);
        for (SourceElement s : otherSources) {
            g[s.node()][s.node()] += 1.0 / s.internalResistance();
        }
        rhs[targetNode] = 1.0;
        double[] v = solveLinearSystem(g, rhs);
        return Math.max(0.0, v[targetNode]);
    }

    private double[] solvePass(List<SourceElement> activeSources, boolean[] currentLimited) {
        double[][] g = new double[nodeCount][nodeCount];
        double[] rhs = new double[nodeCount];
        populatePassiveConductances(g);

        for (int idx = 0; idx < activeSources.size(); idx++) {
            SourceElement s = activeSources.get(idx);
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

    private void populatePassiveConductances(double[][] g) {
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
