package mods.eln.node;

import mods.eln.blocks.TestTransformerBlock;
import mods.eln.sim.CircuitNetwork;
import mods.eln.sim.mna.RootSystem;
import mods.eln.sim.mna.component.Capacitor;
import mods.eln.sim.mna.component.PowerSource;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.Transformer;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.state.VoltageState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bridges connected {@link ElnNodeBlockEntity} components containing {@code TEST_TRANSFORMER}
 * or {@code TEST_CAPACITOR} directly onto the full {@code sim/mna/} {@link RootSystem} solver.
 */
public final class MnaComponentBridge {
    public static final double TEST_CAPACITOR_FARADS = 0.1;

    private MnaComponentBridge() {
    }

    public static boolean requiresMnaSolver(List<ElnNodeBlockEntity> component) {
        for (ElnNodeBlockEntity node : component) {
            ElnNodeKind kind = node.getNodeKind();
            if (kind == ElnNodeKind.TEST_TRANSFORMER || kind == ElnNodeKind.TEST_CAPACITOR) {
                return true;
            }
        }
        return false;
    }

    public static CircuitNetwork.NodeResult[] solve(
            List<ElnNodeBlockEntity> component,
            Map<BlockPos, Integer> indexMap,
            double dtSeconds
    ) {
        int n = component.size();
        RootSystem root = new RootSystem(dtSeconds, 1);

        VoltageState[] primaryStates = new VoltageState[n];
        VoltageState[] secondaryStates = new VoltageState[n];
        Resistor[] loadResistors = new Resistor[n];
        VoltageSource[] voltageSources = new VoltageSource[n];
        PowerSource[] powerSources = new PowerSource[n];
        List<Resistor>[] nodeEdges = new List[n];

        for (int i = 0; i < n; i++) {
            nodeEdges[i] = new ArrayList<>();
            ElnNodeBlockEntity node = component.get(i);
            ElnNodeKind kind = node.getNodeKind();

            VoltageState pin = new VoltageState();
            if (kind == ElnNodeKind.TEST_CAPACITOR) {
                pin.setVoltage(node.getVoltage());
            }
            root.addState(pin);
            primaryStates[i] = pin;

            if (kind == ElnNodeKind.TEST_TRANSFORMER) {
                VoltageState sec = new VoltageState();
                root.addState(sec);
                secondaryStates[i] = sec;

                Transformer tx = new Transformer(pin, sec);
                tx.setRatio(node.getTransformerRatio());
                root.addComponent(tx);
                root.addComponent(new Resistor(pin, null).pullDown());
                root.addComponent(new Resistor(sec, null).pullDown());
            } else if (kind == ElnNodeKind.TEST_CAPACITOR) {
                Capacitor cap = new Capacitor(pin, null);
                cap.setCoulombs(TEST_CAPACITOR_FARADS);
                root.addComponent(cap);
                root.addComponent(new Resistor(pin, null).pullDown());
            } else {
                root.addComponent(new Resistor(pin, null).pullDown());
            }

            if (kind == ElnNodeKind.GENERATOR && node.isSourceActive()) {
                double rInt = Math.max(1e-4, node.getSourceInternalResistance());
                VoltageState internalNode = new VoltageState();
                root.addState(internalNode);

                double targetPower = node.getSourceTargetPower();
                if (targetPower > 0.0) {
                    PowerSource ps = new PowerSource("ps_" + i, internalNode);
                    ps.setPower(targetPower);
                    ps.setMaximums(node.getSourceMaxVoltage(), node.getSourceMaxCurrent());
                    root.addComponent(ps);
                    powerSources[i] = ps;
                } else {
                    VoltageSource vs = new VoltageSource("vs_" + i, internalNode, null);
                    vs.setVoltage(node.getSourceVoltage());
                    root.addComponent(vs);
                    voltageSources[i] = vs;
                }
                root.addComponent(new Resistor(internalNode, pin).setResistance(rInt));
            }

            if (kind == ElnNodeKind.LAMP && kind.loadResistance > 0.0 && !node.isLampBurnedOut()) {
                Resistor load = new Resistor(pin, null).setResistance(kind.loadResistance);
                root.addComponent(load);
                loadResistors[i] = load;
            }
        }

        for (int i = 0; i < n; i++) {
            ElnNodeBlockEntity node = component.get(i);
            ElnNodeKind kind = node.getNodeKind();
            BlockPos pos = node.getBlockPos();

            for (Direction dir : Direction.values()) {
                if (!node.canConnectInDirection(dir)) {
                    continue;
                }
                Integer neighborIdx = indexMap.get(pos.relative(dir));
                if (neighborIdx == null || neighborIdx <= i) {
                    continue;
                }
                ElnNodeBlockEntity neighbor = component.get(neighborIdx);
                if (!neighbor.canConnectInDirection(dir.getOpposite())) {
                    continue;
                }
                VoltageState pinA = selectPinForDirection(node, primaryStates[i], secondaryStates[i], dir);
                VoltageState pinB = selectPinForDirection(
                        neighbor,
                        primaryStates[neighborIdx],
                        secondaryStates[neighborIdx],
                        dir.getOpposite()
                );
                double edgeR = Math.max(1e-4, kind.seriesResistance + neighbor.getNodeKind().seriesResistance);
                Resistor edge = new Resistor(pinA, pinB).setResistance(edgeR);
                root.addComponent(edge);
                nodeEdges[i].add(edge);
                nodeEdges[neighborIdx].add(edge);
            }
        }

        root.step();

        CircuitNetwork.NodeResult[] results = new CircuitNetwork.NodeResult[n];
        for (int i = 0; i < n; i++) {
            ElnNodeBlockEntity node = component.get(i);
            double v = primaryStates[i].getVoltage();
            if (Math.abs(v) < 1e-6) {
                v = 0.0;
            }

            if (node.getNodeKind() == ElnNodeKind.TEST_TRANSFORMER && secondaryStates[i] != null) {
                double vSec = secondaryStates[i].getVoltage();
                node.setSecondaryVoltage(Math.abs(vSec) < 1e-6 ? 0.0 : vSec);
            }

            double current;
            double power;
            if (powerSources[i] != null) {
                current = Math.abs(powerSources[i].getCurrent());
                power = Math.abs(v) * current;
            } else if (voltageSources[i] != null) {
                current = Math.abs(voltageSources[i].getCurrent());
                power = Math.abs(v) * current;
            } else if (loadResistors[i] != null) {
                current = Math.abs(loadResistors[i].getCurrent());
                power = Math.abs(loadResistors[i].getPower());
            } else {
                double edgeISum = 0.0;
                double edgePSum = 0.0;
                for (Resistor r : nodeEdges[i]) {
                    edgeISum += Math.abs(r.getCurrent());
                    edgePSum += 0.5 * Math.abs(r.getPower());
                }
                current = 0.5 * edgeISum;
                power = edgePSum;
            }
            if (current < 1e-6) {
                current = 0.0;
            }
            if (power < 1e-6) {
                power = 0.0;
            }
            results[i] = new CircuitNetwork.NodeResult(v, current, power);
        }
        return results;
    }

    private static VoltageState selectPinForDirection(
            ElnNodeBlockEntity node,
            VoltageState primary,
            VoltageState secondary,
            Direction dir
    ) {
        if (node.getNodeKind() == ElnNodeKind.TEST_TRANSFORMER && secondary != null) {
            BlockState state = node.getBlockState();
            if (state.hasProperty(TestTransformerBlock.FACING)
                    && dir == state.getValue(TestTransformerBlock.FACING)) {
                return secondary;
            }
        }
        return primary;
    }
}
