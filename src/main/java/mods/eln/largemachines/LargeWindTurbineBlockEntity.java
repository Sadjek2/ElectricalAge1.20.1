package mods.eln.largemachines;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link LargeWindTurbineBlock}.
 */
public class LargeWindTurbineBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_WIND_FACTOR = "ElnLargeWindFactor";
    private final LargeWindTurbineCore core = new LargeWindTurbineCore();
    private double lastSyncedWindFactor = -1.0;

    public LargeWindTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(LargeMachinesRegistries.LARGE_WIND_TURBINE_BLOCK_ENTITY.get(), pos, state);
    }

    public LargeWindTurbineCore getCore() {
        return core;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LargeWindTurbineBlockEntity be) {
        if (!level.isClientSide() && level.getGameTime() % 20 == 0) {
            be.core.setEnvironment(pos.getY(), level.isRaining(), level.isThundering());
            double factor = be.core.getWindFactor();
            if (Math.abs(factor - be.lastSyncedWindFactor) >= 0.02) {
                be.lastSyncedWindFactor = factor;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_WIND_FACTOR, core.getWindFactor());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_WIND_FACTOR)) {
            core.setWindFactor(tag.getDouble(TAG_WIND_FACTOR));
            lastSyncedWindFactor = core.getWindFactor();
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putDouble(TAG_WIND_FACTOR, core.getWindFactor());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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
        return state.getBlock() instanceof LargeWindTurbineBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Large Wind Turbine").machineExplosion());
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
}
