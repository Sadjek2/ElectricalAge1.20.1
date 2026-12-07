package mods.eln.node;

import mods.eln.sim.CircuitNetwork;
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

        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> allPositions = new ArrayList<>(nodes.keySet());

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
                startNode.applySimulationResult(0.0, 0.0, 0.0, TICK_DT_SECONDS);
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
                    BlockPos neighborPos = pos.relative(dir);
                    if (!visited.contains(neighborPos)) {
                        ElnNodeBlockEntity neighbor = nodes.get(neighborPos);
                        if (neighbor != null && !neighbor.isRemoved() && neighbor.isConducting()) {
                            visited.add(neighborPos);
                            queue.add(neighborPos);
                        }
                    }
                }
            }

            if (component.isEmpty()) {
                continue;
            }

            solveComponent(component, indexMap);
        }
    }

    private static void solveComponent(
            List<ElnNodeBlockEntity> component,
            Map<BlockPos, Integer> indexMap
    ) {
        int n = component.size();
        CircuitNetwork network = new CircuitNetwork(n);

        for (int i = 0; i < n; i++) {
            ElnNodeBlockEntity node = component.get(i);
            ElnNodeKind kind = node.getNodeKind();

            if (kind == ElnNodeKind.GENERATOR && node.isSourceActive()) {
                network.addVoltageSource(i, node.getSourceVoltage(), node.getSourceInternalResistance());
            }
            if (kind == ElnNodeKind.LAMP && kind.loadResistance > 0.0) {
                network.addLoadToGround(i, kind.loadResistance);
            }

            BlockPos pos = node.getBlockPos();
            for (Direction dir : Direction.values()) {
                Integer neighborIdx = indexMap.get(pos.relative(dir));
                if (neighborIdx != null && neighborIdx > i) {
                    ElnNodeKind neighborKind = component.get(neighborIdx).getNodeKind();
                    double edgeResistance = 0.5 * (kind.seriesResistance + neighborKind.seriesResistance);
                    network.addResistor(i, neighborIdx, edgeResistance);
                }
            }
        }

        CircuitNetwork.NodeResult[] results = network.solve();
        for (int i = 0; i < n; i++) {
            CircuitNetwork.NodeResult r = results[i];
            component.get(i).applySimulationResult(r.voltage(), r.current(), r.power(), TICK_DT_SECONDS);
        }
    }
}
