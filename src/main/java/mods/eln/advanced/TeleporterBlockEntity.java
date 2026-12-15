package mods.eln.advanced;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link TeleporterBlock}.
 */
public class TeleporterBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_ENERGY = "BufferJ";
    private static final String TAG_CHANNEL = "Channel";

    private final TeleporterCore core = new TeleporterCore();
    private int channel = 0;

    public TeleporterBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.TELEPORTER_BLOCK_ENTITY.get(), pos, state);
    }

    public TeleporterCore getCore() {
        return core;
    }

    public int getChannel() {
        return channel;
    }

    public void setChannel(ServerLevel level, int newChannel) {
        int clamped = Math.max(0, Math.min(9, newChannel));
        if (this.channel != clamped) {
            TeleporterSavedData.get(level).unregister(this.channel, worldPosition);
            this.channel = clamped;
            TeleporterSavedData.get(level).register(this.channel, worldPosition);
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
        BlockState state = getBlockState();
        return state.getBlock() instanceof TeleporterBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Teleporter").machineExplosion());
        }
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            WorldCircuitManager.register(serverLevel, this);
            TeleporterSavedData.get(serverLevel).register(channel, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            WorldCircuitManager.unregister(serverLevel, this);
            TeleporterSavedData.get(serverLevel).unregister(channel, worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel serverLevel) {
            WorldCircuitManager.unregister(serverLevel, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_ENERGY, core.getBufferedEnergyJ());
        tag.putInt(TAG_CHANNEL, channel);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_ENERGY)) {
            core.setBufferedEnergyJ(tag.getDouble(TAG_ENERGY));
        }
        if (tag.contains(TAG_CHANNEL)) {
            channel = Math.max(0, Math.min(9, tag.getInt(TAG_CHANNEL)));
        }
    }
}
