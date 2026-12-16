package mods.eln.gridnode;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * {@link BlockEntity} for all 4 {@link GridPoleVariant} blocks, implementing {@link IElnElectricalNode}
 * and syncing overhead {@link GridLinkRecord}s to clients for catenary rendering.
 */
public class GridPoleBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_LINKS = "GridLinks";

    private final GridPoleVariant variant;
    private final GridPoleCore core;
    private final List<GridLinkRecord> links = new ArrayList<>();
    private @Nullable Simulator attachedSimulator;

    public GridPoleBlockEntity(BlockPos pos, BlockState state) {
        this(resolveVariant(state), pos, state);
    }

    private GridPoleBlockEntity(GridPoleVariant variant, BlockPos pos, BlockState state) {
        super(GridRegistries.getBlockEntityType(variant), pos, state);
        this.variant = variant;
        this.core = new GridPoleCore(variant);
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "GridPole[" + variant.registryName() + "]@" + worldPosition.toShortString();
            }
        });
    }

    private static GridPoleVariant resolveVariant(BlockState state) {
        if (state != null && state.getBlock() instanceof GridPoleBlock block) {
            return block.getVariant();
        }
        return GridPoleVariant.UTILITY_POLE;
    }

    private void onOverloadDestruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        GridWorldRegistry.disconnectAllLinks(level, worldPosition, this, false);
        level.explode(
                null,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5,
                2.5f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public GridPoleVariant getVariant() {
        return variant;
    }

    public GridPoleCore getCore() {
        return core;
    }

    public @Nullable Simulator getAttachedSimulator() {
        return attachedSimulator;
    }

    public List<GridLinkRecord> getLinks() {
        return Collections.unmodifiableList(links);
    }

    public boolean hasLinkTo(BlockPos target) {
        for (GridLinkRecord link : links) {
            if (link.targetPos().equals(target)) {
                return true;
            }
        }
        return false;
    }

    public void addLink(GridLinkRecord link) {
        if (!hasLinkTo(link.targetPos())) {
            links.add(link);
            setChanged();
        }
    }

    public void removeLinkTo(BlockPos target) {
        if (links.removeIf(l -> l.targetPos().equals(target))) {
            setChanged();
        }
    }

    public void clearLinks() {
        if (!links.isEmpty()) {
            links.clear();
            setChanged();
        }
    }

    @Override
    public BlockPos getNodePos() {
        return getBlockPos();
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        return variant.exposesGroundPort() && direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (!canConnectInDirection(direction)) {
            return null;
        }
        return core.getGroundPortLoad();
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        this.attachedSimulator = simulator;
        core.attachToSimulator(simulator);
        if (level != null && !level.isClientSide()) {
            GridWorldRegistry.registerPole(level, this, simulator);
        }
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        if (level != null && !level.isClientSide()) {
            GridWorldRegistry.unregisterPole(level, this, simulator);
        }
        core.detachFromSimulator(simulator);
        if (this.attachedSimulator == simulator) {
            this.attachedSimulator = null;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.register(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (GridLinkRecord link : links) {
            list.add(link.toNbt());
        }
        tag.put(TAG_LINKS, list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        links.clear();
        if (tag.contains(TAG_LINKS, Tag.TAG_LIST)) {
            ListTag list = tag.getList(TAG_LINKS, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                links.add(GridLinkRecord.fromNbt(list.getCompound(i)));
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        double minX = worldPosition.getX() - 2.0;
        double minY = worldPosition.getY() - 1.0;
        double minZ = worldPosition.getZ() - 2.0;
        double maxX = worldPosition.getX() + 3.0;
        double maxY = worldPosition.getY() + variant.structureHeight() + 2.0;
        double maxZ = worldPosition.getZ() + 3.0;
        for (GridLinkRecord link : links) {
            BlockPos t = link.targetPos();
            minX = Math.min(minX, t.getX() - 2.0);
            minY = Math.min(minY, t.getY() - 2.0);
            minZ = Math.min(minZ, t.getZ() - 2.0);
            maxX = Math.max(maxX, t.getX() + 3.0);
            maxY = Math.max(maxY, t.getY() + 10.0);
            maxZ = Math.max(maxZ, t.getZ() + 3.0);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
