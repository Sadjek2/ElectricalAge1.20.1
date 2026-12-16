package mods.eln.node;

import mods.eln.core.ElnConfig;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tracks loaded {@link IElnElectricalNode} instances per server level and drives a
 * persistent {@link Simulator} + {@code RootSystem} each server tick.
 */
public final class WorldCircuitManager {
    public static final double TICK_DT_SECONDS = 0.05;
    private static final Map<Level, LevelContext> LEVELS = new WeakHashMap<>();

    private record EdgeKey(BlockPos posA, BlockPos posB) {
        static EdgeKey of(BlockPos a, BlockPos b) {
            return a.compareTo(b) <= 0 ? new EdgeKey(a, b) : new EdgeKey(b, a);
        }

        boolean involves(BlockPos pos) {
            return posA.equals(pos) || posB.equals(pos);
        }
    }

    private record EdgePair(ElectricalConnection electrical, ThermalConnection thermal) {}

    private static final class LevelContext {
        final Simulator simulator;
        final Map<BlockPos, IElnElectricalNode> nodes = new HashMap<>();
        final Map<EdgeKey, EdgePair> edges = new HashMap<>();

        LevelContext() {
            this.simulator = createSimulator(ElnConfig.getSimulationSettings());
        }
    }

    /**
     * Creates and initializes a {@link Simulator} using the given {@link ElnConfig.SimulationSettings}
     * (or {@link ElnConfig#getSimulationSettings()} when {@code settings} is {@code null}).
     */
    public static Simulator createSimulator(ElnConfig.SimulationSettings settings) {
        ElnConfig.SimulationSettings resolved = settings != null ? settings : ElnConfig.getSimulationSettings();
        Simulator simulator = new Simulator(
                TICK_DT_SECONDS,
                resolved.electricalPeriodSeconds(),
                resolved.electricalInterSystemOverSampling(),
                resolved.thermalPeriodSeconds()
        );
        simulator.init();
        return simulator;
    }

    private WorldCircuitManager() {
    }

    public static void register(Level level, IElnElectricalNode node) {
        if (level == null || level.isClientSide() || node == null) {
            return;
        }
        LevelContext ctx = LEVELS.computeIfAbsent(level, ignored -> new LevelContext());
        BlockPos pos = node.getNodePos().immutable();
        IElnElectricalNode existing = ctx.nodes.get(pos);
        if (existing == node) {
            return;
        }
        if (existing != null) {
            removeIncidentEdges(ctx, pos);
            existing.detachFromSimulator(ctx.simulator);
        }
        ctx.nodes.put(pos, node);
        node.attachToSimulator(ctx.simulator);
        rebuildNeighborConnections(ctx, node);
    }

    public static void unregister(Level level, IElnElectricalNode node) {
        if (level == null || level.isClientSide() || node == null) {
            return;
        }
        LevelContext ctx = LEVELS.get(level);
        if (ctx == null) {
            return;
        }
        BlockPos pos = node.getNodePos();
        IElnElectricalNode current = ctx.nodes.get(pos);
        if (current == node) {
            removeIncidentEdges(ctx, pos);
            node.detachFromSimulator(ctx.simulator);
            ctx.nodes.remove(pos);
        }
    }

    /**
     * Rebuilds electrical and thermal connections for a node whose orientation or
     * connectivity changed (e.g., block rotation).
     */
    public static void refreshConnections(Level level, IElnElectricalNode node) {
        if (level == null || level.isClientSide() || node == null) {
            return;
        }
        LevelContext ctx = LEVELS.get(level);
        if (ctx == null || ctx.nodes.get(node.getNodePos()) != node) {
            return;
        }
        removeIncidentEdges(ctx, node.getNodePos());
        rebuildNeighborConnections(ctx, node);
    }

    public static void queueDestruction(Level level, IDestructible target) {
        if (level == null || level.isClientSide() || target == null) {
            return;
        }
        LevelContext ctx = LEVELS.get(level);
        if (ctx != null) {
            ctx.simulator.addToDestructableSet(target);
        } else {
            target.destruct();
        }
    }

    private static void removeIncidentEdges(LevelContext ctx, BlockPos pos) {
        Iterator<Map.Entry<EdgeKey, EdgePair>> it = ctx.edges.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<EdgeKey, EdgePair> entry = it.next();
            if (entry.getKey().involves(pos)) {
                EdgePair pair = entry.getValue();
                if (pair.electrical() != null) {
                    ctx.simulator.removeElectricalComponent(pair.electrical());
                }
                if (pair.thermal() != null) {
                    ctx.simulator.removeThermalConnection(pair.thermal());
                }
                it.remove();
            }
        }
    }

    private static void rebuildNeighborConnections(LevelContext ctx, IElnElectricalNode node) {
        BlockPos pos = node.getNodePos();
        for (Direction dir : Direction.values()) {
            if (!node.canConnectInDirection(dir)) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            IElnElectricalNode neighbor = ctx.nodes.get(neighborPos);
            if (neighbor == null || neighbor.isNodeRemoved() || !neighbor.canConnectInDirection(dir.getOpposite())) {
                continue;
            }
            EdgeKey key = EdgeKey.of(pos, neighborPos);
            if (ctx.edges.containsKey(key)) {
                continue;
            }

            ElectricalLoad loadA = node.getElectricalLoadForDirection(dir);
            ElectricalLoad loadB = neighbor.getElectricalLoadForDirection(dir.getOpposite());
            ElectricalConnection eConn = null;
            if (loadA != null && loadB != null) {
                eConn = new ElectricalConnection(loadA, loadB);
                ctx.simulator.addElectricalComponent(eConn);
            }

            ThermalConnection tConn = null;
            ThermalLoad thermalA = node.getThermalLoadForDirection(dir);
            ThermalLoad thermalB = neighbor.getThermalLoadForDirection(dir.getOpposite());
            if (thermalA != null && thermalB != null && thermalA.isSlow() == thermalB.isSlow()) {
                tConn = new ThermalConnection(thermalA, thermalB);
                ctx.simulator.addThermalConnection(tConn);
            }

            if (eConn != null || tConn != null) {
                ctx.edges.put(key, new EdgePair(eConn, tConn));
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        LevelContext ctx = LEVELS.remove(event.getLevel());
        if (ctx != null) {
            ctx.edges.clear();
            ctx.nodes.clear();
            ctx.simulator.stop();
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide()) {
            return;
        }
        LevelContext ctx = LEVELS.get(event.level);
        if (ctx == null || ctx.nodes.isEmpty()) {
            return;
        }

        List<IElnElectricalNode> snapshot = new ArrayList<>(ctx.nodes.values());
        for (IElnElectricalNode node : snapshot) {
            if (!node.isNodeRemoved()) {
                node.preSimulatorStep(TICK_DT_SECONDS);
            }
        }

        ctx.simulator.step();

        for (IElnElectricalNode node : snapshot) {
            if (!node.isNodeRemoved()) {
                node.postSimulatorStep(TICK_DT_SECONDS);
            }
        }
    }
}
