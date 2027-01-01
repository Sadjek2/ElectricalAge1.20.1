package mods.eln.gridnode;

import mods.eln.cable.CableRegistries;
import mods.eln.cable.HvCableBlock;
import mods.eln.cable.HvCableTier;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Coordinates long-range overhead {@link ElectricalConnection}s between loaded
 * {@link GridPoleBlockEntity} instances and player cable-linking interactions.
 */
public final class GridWorldRegistry {
    private record PendingStart(BlockPos pos, HvCableTier tier) {
    }

    private record LinkKey(BlockPos minPos, BlockPos maxPos) {
        static LinkKey of(BlockPos a, BlockPos b) {
            return a.compareTo(b) <= 0 ? new LinkKey(a, b) : new LinkKey(b, a);
        }
    }

    private static final Map<Level, Map<BlockPos, GridPoleBlockEntity>> ACTIVE_POLES = new WeakHashMap<>();
    private static final Map<Level, Map<LinkKey, ElectricalConnection>> ACTIVE_SIM_LINKS = new WeakHashMap<>();
    private static final Map<UUID, PendingStart> PENDING_STARTS = new HashMap<>();

    private GridWorldRegistry() {
    }

    public static synchronized void registerPole(Level level, GridPoleBlockEntity be, Simulator sim) {
        if (level == null || level.isClientSide()) {
            return;
        }
        ACTIVE_POLES.computeIfAbsent(level, l -> new HashMap<>()).put(be.getBlockPos().immutable(), be);
        syncPoleLinksToSimulator(level, be, sim);
    }

    public static synchronized void unregisterPole(Level level, GridPoleBlockEntity be, Simulator sim) {
        if (level == null || level.isClientSide()) {
            return;
        }
        Map<BlockPos, GridPoleBlockEntity> poles = ACTIVE_POLES.get(level);
        if (poles != null) {
            poles.remove(be.getBlockPos(), be);
        }
        Map<LinkKey, ElectricalConnection> simLinks = ACTIVE_SIM_LINKS.get(level);
        if (simLinks != null) {
            for (GridLinkRecord link : be.getLinks()) {
                LinkKey key = LinkKey.of(be.getBlockPos(), link.targetPos());
                ElectricalConnection conn = simLinks.remove(key);
                if (conn != null && sim != null) {
                    sim.removeElectricalComponent(conn);
                }
            }
        }
    }

    private static void syncPoleLinksToSimulator(Level level, GridPoleBlockEntity be, Simulator sim) {
        if (sim == null) {
            return;
        }
        Map<BlockPos, GridPoleBlockEntity> poles = ACTIVE_POLES.get(level);
        if (poles == null) {
            return;
        }
        Map<LinkKey, ElectricalConnection> simLinks = ACTIVE_SIM_LINKS.computeIfAbsent(level, l -> new HashMap<>());
        for (GridLinkRecord link : be.getLinks()) {
            GridPoleBlockEntity other = poles.get(link.targetPos());
            if (other == null || other.isRemoved()) {
                continue;
            }
            LinkKey key = LinkKey.of(be.getBlockPos(), link.targetPos());
            if (!simLinks.containsKey(key)) {
                ElectricalConnection conn = new ElectricalConnection(
                        be.getCore().getElectricalLoad(),
                        other.getCore().getElectricalLoad()
                );
                conn.setResistance(link.resistanceOhm());
                sim.addElectricalComponent(conn);
                simLinks.put(key, conn);
            }
        }
    }

    public static @Nullable HvCableTier extractCableTier(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof HvCableBlock hvBlock) {
            return hvBlock.getTier();
        }
        return null;
    }

    public static synchronized void handleCableUse(
            ServerPlayer player,
            Level level,
            BlockPos pos,
            GridPoleBlockEntity pole,
            ItemStack heldStack,
            HvCableTier tier
    ) {
        UUID uuid = player.getUUID();
        PendingStart pending = PENDING_STARTS.get(uuid);
        if (pending == null) {
            PENDING_STARTS.put(uuid, new PendingStart(pos.immutable(), tier));
            player.displayClientMessage(Component.translatable("message.eln.grid.start_point"), true);
            return;
        }

        PENDING_STARTS.remove(uuid);
        if (pending.pos().equals(pos)) {
            player.displayClientMessage(Component.translatable("message.eln.grid.cancelled"), true);
            return;
        }
        if (pending.tier() != tier) {
            player.displayClientMessage(Component.translatable("message.eln.grid.tier_mismatch"), true);
            return;
        }
        if (!(level.getBlockEntity(pending.pos()) instanceof GridPoleBlockEntity other)) {
            player.displayClientMessage(Component.translatable("message.eln.grid.missing_start"), true);
            return;
        }
        if (pole.hasLinkTo(pending.pos())) {
            player.displayClientMessage(Component.translatable("message.eln.grid.already_linked"), true);
            return;
        }

        double dist = Math.sqrt(pending.pos().distSqr(pos));
        int cableLen = Math.max(1, (int) Math.ceil(dist));
        int maxRange = Math.min(pole.getVariant().connectRange(), other.getVariant().connectRange());
        if (dist > maxRange) {
            player.displayClientMessage(
                    Component.translatable("message.eln.grid.out_of_range", cableLen, maxRange),
                    true
            );
            return;
        }

        if (!hasLineOfSight(level, pending.pos(), other.getVariant(), pos, pole.getVariant())) {
            player.displayClientMessage(Component.translatable("message.eln.grid.no_los"), true);
            return;
        }

        if (!player.getAbilities().instabuild) {
            int available = countItems(player, heldStack.getItem());
            if (available < cableLen) {
                player.displayClientMessage(
                        Component.translatable("message.eln.grid.need_cable", cableLen),
                        true
                );
                return;
            }
            consumeItems(player, heldStack.getItem(), cableLen);
        }

        double resistance = GridPoleCore.computeSpanResistance(tier, dist);
        pole.addLink(new GridLinkRecord(pending.pos(), tier, resistance, cableLen));
        other.addLink(new GridLinkRecord(pos.immutable(), tier, resistance, cableLen));

        Simulator sim = pole.getAttachedSimulator();
        if (sim != null) {
            syncPoleLinksToSimulator(level, pole, sim);
        }
        level.sendBlockUpdated(pos, pole.getBlockState(), pole.getBlockState(), 3);
        level.sendBlockUpdated(pending.pos(), other.getBlockState(), other.getBlockState(), 3);

        player.displayClientMessage(Component.translatable("message.eln.grid.connected", cableLen), true);
    }

    public static synchronized void disconnectAllLinks(Level level, BlockPos pos, GridPoleBlockEntity pole, boolean dropCables) {
        if (level == null || level.isClientSide()) {
            return;
        }
        List<GridLinkRecord> copy = new ArrayList<>(pole.getLinks());
        if (copy.isEmpty()) {
            return;
        }
        Map<LinkKey, ElectricalConnection> simLinks = ACTIVE_SIM_LINKS.get(level);
        Simulator sim = pole.getAttachedSimulator();

        for (GridLinkRecord link : copy) {
            if (simLinks != null) {
                ElectricalConnection conn = simLinks.remove(LinkKey.of(pos, link.targetPos()));
                if (conn != null && sim != null) {
                    sim.removeElectricalComponent(conn);
                }
            }
            if (level.isLoaded(link.targetPos()) && level.getBlockEntity(link.targetPos()) instanceof GridPoleBlockEntity other) {
                other.removeLinkTo(pos);
                level.sendBlockUpdated(link.targetPos(), other.getBlockState(), other.getBlockState(), 3);
            }
            if (dropCables) {
                Item cableItem = switch (link.tier()) {
                    case MV_200V -> CableRegistries.HV_CABLE_200V_ITEM.get();
                    case HV_800V -> CableRegistries.HV_CABLE_800V_ITEM.get();
                    case VHV_3200V -> CableRegistries.HV_CABLE_3200V_ITEM.get();
                };
                int remaining = link.cableLength();
                while (remaining > 0) {
                    int batch = Math.min(64, remaining);
                    Containers.dropItemStack(
                            level,
                            pos.getX() + 0.5,
                            pos.getY() + 0.8,
                            pos.getZ() + 0.5,
                            new ItemStack(cableItem, batch)
                    );
                    remaining -= batch;
                }
            }
        }
        pole.clearLinks();
        level.sendBlockUpdated(pos, pole.getBlockState(), pole.getBlockState(), 3);
    }

    private static boolean hasLineOfSight(
            Level level,
            BlockPos a,
            GridPoleVariant varA,
            BlockPos b,
            GridPoleVariant varB
    ) {
        Vec3 start = new Vec3(a.getX() + 0.5, a.getY() + varA.anchorP()[1], a.getZ() + 0.5);
        Vec3 end = new Vec3(b.getX() + 0.5, b.getY() + varB.anchorP()[1], b.getZ() + 0.5);
        HitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        if (hit.getType() == HitResult.Type.MISS) {
            return true;
        }
        if (hit instanceof net.minecraft.world.phys.BlockHitResult bhr) {
            BlockPos hitPos = bhr.getBlockPos();
            return hitPos.equals(a) || hitPos.equals(b);
        }
        return false;
    }

    private static int countItems(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) {
                total += st.getCount();
            }
        }
        return total;
    }

    private static void consumeItems(ServerPlayer player, Item item, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) {
                int take = Math.min(remaining, st.getCount());
                st.shrink(take);
                remaining -= take;
            }
        }
        player.getInventory().setChanged();
    }
}
