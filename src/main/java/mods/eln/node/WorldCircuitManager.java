package mods.eln.node;

import mods.eln.sim.CircuitNetwork;
import mods.eln.sim.destruct.DestructionQueue;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Tracks loaded {@link ElnNodeBlockEntity} instances per server level and solves
 * connected DC electrical circuits each server tick.
 */
public final class WorldCircuitManager {
    private static final double TICK_DT_SECONDS = 0.05;
    private static final Map<Level, Map<BlockPos, ElnNodeBlockEntity>> LEVEL_NODES = new WeakHashMap<>();
    private static DestructionQueue activeDestructionQueue = null;

    public static void queueDestruction(IDestructible destructible) {
        if (destructible == null) {
            return;
        }
        if (activeDestructionQueue != null) {
            activeDestructionQueue.enqueue(destructible);
        } else {
            destructible.destruct();
        }
    }

    public static void register(Level level, ElnNodeBlockEntity node) {
        LEVEL_NODES.computeIfAbsent(level, ignored -> new HashMap<>())
                .put(node.getBlockPos().immutable(), node);
    }

    public static void unregister(Level level, ElnNodeBlockEntity node) {
        Map<BlockPos, ElnNodeBlockEntity> nodes = LEVEL_NODES.get(level);
        if (nodes != null) {
            nodes.remove(node.getBlockPos(), node);
        }
    }

    @SubscribeEvent
    public void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            LEVEL_NODES.remove(level);
        }
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide()) {
            return;
        }

        Map<BlockPos, ElnNodeBlockEntity> nodes = LEVEL_NODES.get(event.level);
        if (nodes == null || nodes.isEmpty()) {
            return;
        }

        // Remove any stale entries before solving
        nodes.values().removeIf(ElnNodeBlockEntity::isRemoved);

        DestructionQueue tickQueue = new DestructionQueue();
        activeDestructionQueue = tickQueue;
        try {
            // Snapshot temperatures at start of tick for symmetric inter-node thermal conduction
            Map<BlockPos, Double> tempSnapshot = new HashMap<>(nodes.size());
            for (Map.Entry<BlockPos, ElnNodeBlockEntity> entry : nodes.entrySet()) {
                tempSnapshot.put(entry.getKey(), entry.getValue().getTemperature());
            }

            Set<BlockPos> visited = new HashSet<>();
            List<BlockPos> allPositions = new ArrayList<>(nodes.keySet());
            List<ElnNodeBlockEntity> openSwitches = new ArrayList<>();

            for (BlockPos startPos : allPositions) {
                if (visited.contains(startPos)) {
                    continue;
                }
                ElnNodeBlockEntity startNode = nodes.get(startPos);
                if (startNode == null || startNode.isRemoved()) {
                    continue;
                }

                if (!startNode.isConducting()) {
                    visited.add(startPos);
                    if (startNode.getNodeKind() == ElnNodeKind.SWITCH) {
                        openSwitches.add(startNode);
                    } else {
                        startNode.applySimulationResult(0.0, 0.0, 0.0, TICK_DT_SECONDS);
                    }
                    continue;
                }

                // Collect connected component of conducting nodes via BFS
                List<ElnNodeBlockEntity> component = new ArrayList<>();
                Map<BlockPos, Integer> indexMap = new HashMap<>();
                Queue<BlockPos> queue = new ArrayDeque<>();
                queue.add(startPos);
                visited.add(startPos);

                while (!queue.isEmpty()) {
                    BlockPos pos = queue.poll();
                    ElnNodeBlockEntity node = nodes.get(pos);
                    if (node == null || node.isRemoved() || !node.isConducting()) {
                        continue;
                    }
                    indexMap.put(pos, component.size());
                    component.add(node);

                    for (Direction dir : Direction.values()) {
                        if (!node.canConnectInDirection(dir)) {
                            continue;
                        }
                        BlockPos neighborPos = pos.relative(dir);
                        if (!visited.contains(neighborPos)) {
                            ElnNodeBlockEntity neighbor = nodes.get(neighborPos);
                            if (neighbor != null
                                    && !neighbor.isRemoved()
                                    && neighbor.isConducting()
                                    && neighbor.canConnectInDirection(dir.getOpposite())) {
                                visited.add(neighborPos);
                                queue.add(neighborPos);
                            }
                        }
                    }
                }

                if (component.isEmpty()) {
                    continue;
                }

                solveComponent(component, indexMap, nodes, tempSnapshot);
            }

            // Check open switches for dielectric overvoltage independently on terminal A (NORTH) and terminal B (SOUTH)
            for (ElnNodeBlockEntity sw : openSwitches) {
                if (sw.isRemoved()) {
                    continue;
                }
                BlockPos swPos = sw.getBlockPos();
                double voltageA = readTerminalVoltage(nodes, sw, swPos, Direction.NORTH);
                double voltageB = readTerminalVoltage(nodes, sw, swPos, Direction.SOUTH);
                sw.applyOpenSwitchTerminalVoltages(voltageA, voltageB, TICK_DT_SECONDS);
            }
        } finally {
            activeDestructionQueue = null;
        }

        // Batch-execute all tripped destructions at the end of the tick (matching 1.7.10 Simulator.destructableSet)
        tickQueue.flush();
    }

    private static double readTerminalVoltage(
            Map<BlockPos, ElnNodeBlockEntity> nodes,
            ElnNodeBlockEntity sw,
            BlockPos swPos,
            Direction dir
    ) {
        if (!sw.canConnectInDirection(dir)) {
            return 0.0;
        }
        ElnNodeBlockEntity neighbor = nodes.get(swPos.relative(dir));
        if (neighbor != null
                && !neighbor.isRemoved()
                && neighbor.isConducting()
                && neighbor.canConnectInDirection(dir.getOpposite())) {
            return Math.abs(neighbor.getVoltage());
        }
        return 0.0;
    }

    private static void solveComponent(
            List<ElnNodeBlockEntity> component,
            Map<BlockPos, Integer> indexMap,
            Map<BlockPos, ElnNodeBlockEntity> allNodes,
            Map<BlockPos, Double> tempSnapshot
    ) {
        int n = component.size();
        CircuitNetwork network = new CircuitNetwork(n);

        for (int i = 0; i < n; i++) {
            ElnNodeBlockEntity node = component.get(i);
            ElnNodeKind kind = node.getNodeKind();

            if (kind == ElnNodeKind.GENERATOR && node.isSourceActive()) {
                double targetPower = node.getSourceTargetPower();
                if (targetPower > 0.0) {
                    network.addPowerSource(
                            i,
                            targetPower,
                            node.getSourceMaxVoltage(),
                            node.getSourceInternalResistance(),
                            node.getSourceMaxCurrent()
                    );
                } else {
                    network.addVoltageSource(
                            i,
                            node.getSourceVoltage(),
                            node.getSourceInternalResistance(),
                            node.getSourceMaxCurrent()
                    );
                }
            }
            if (kind == ElnNodeKind.LAMP && kind.loadResistance > 0.0 && !node.isLampBurnedOut()) {
                network.addLoadToGround(i, kind.loadResistance);
            }

            BlockPos pos = node.getBlockPos();
            for (Direction dir : Direction.values()) {
                if (!node.canConnectInDirection(dir)) {
                    continue;
                }
                Integer neighborIdx = indexMap.get(pos.relative(dir));
                if (neighborIdx != null && neighborIdx > i) {
                    ElnNodeBlockEntity neighbor = component.get(neighborIdx);
                    if (!neighbor.canConnectInDirection(dir.getOpposite())) {
                        continue;
                    }
                    ElnNodeKind neighborKind = neighbor.getNodeKind();
                    double edgeResistance = kind.seriesResistance + neighborKind.seriesResistance;
                    network.addResistor(i, neighborIdx, edgeResistance);
                }
            }
        }

        CircuitNetwork.NodeResult[] results = MnaComponentBridge.requiresMnaSolver(component)
                ? MnaComponentBridge.solve(component, indexMap, TICK_DT_SECONDS)
                : network.solve();
        for (int i = 0; i < n; i++) {
            ElnNodeBlockEntity node = component.get(i);
            if (node.isRemoved()) {
                continue;
            }
            double conductanceSum = 0.0;
            double weightedTempSum = 0.0;
            if (node.hasThermalLoad() && node.getNodeKind().thermalConductance > 0.0) {
                double gA = node.getNodeKind().thermalConductance;
                BlockPos pos = node.getBlockPos();
                for (Direction dir : Direction.values()) {
                    if (!node.canConnectInDirection(dir)) {
                        continue;
                    }
                    BlockPos neighborPos = pos.relative(dir);
                    ElnNodeBlockEntity neighbor = allNodes.get(neighborPos);
                    if (neighbor != null
                            && !neighbor.isRemoved()
                            && neighbor.hasThermalLoad()
                            && neighbor.canConnectInDirection(dir.getOpposite())) {
                        double gB = neighbor.getNodeKind().thermalConductance;
                        if (gB > 0.0) {
                            double gPair = (gA * gB) / (gA + gB);
                            double neighborTemp = tempSnapshot.getOrDefault(neighborPos, neighbor.getTemperature());
                            conductanceSum += gPair;
                            weightedTempSum += gPair * neighborTemp;
                        }
                    }
                }
            }

            CircuitNetwork.NodeResult r = results[i];
            node.applySimulationResult(
                    r.voltage(),
                    r.current(),
                    r.power(),
                    conductanceSum,
                    weightedTempSum,
                    TICK_DT_SECONDS
            );
        }
    }
}
