package mods.eln.mechanical;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link WaterTurbineBlock}, sampling flowing water at {@code pos.relative(facing).below()}
 * and bridging {@link WaterTurbineCore} with {@link WorldCircuitManager}.
 */
public class WaterTurbineBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final double REFRESH_PERIOD_S = 0.2;
    private static final String TAG_FILTERED_POWER = "ElnWaterFilteredW";

    private final WaterTurbineCore core = new WaterTurbineCore();
    private double refreshTimer = 0.0;
    private double lastSavedPowerW = 0.0;

    public WaterTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.WATER_TURBINE_BLOCK_ENTITY.get(), pos, state);
    }

    public WaterTurbineCore getCore() {
        return core;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(WaterTurbineBlock.FACING) ? state.getValue(WaterTurbineBlock.FACING) : Direction.NORTH;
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
        Direction facing = getFacing();
        return direction == facing || direction == facing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        Direction facing = getFacing();
        if (direction == facing || direction == facing.getOpposite()) {
            return core.getPositiveLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        if (level == null || level.isClientSide()) {
            return;
        }
        refreshTimer -= dtSeconds;
        if (refreshTimer <= 0.0) {
            refreshTimer = REFRESH_PERIOD_S;
            BlockPos wheelPos = worldPosition.relative(getFacing().getOpposite()).below();
            double waterFactor = -1.0;
            if (level.isLoaded(wheelPos)) {
                FluidState fluid = level.getFluidState(wheelPos);
                boolean isWater = fluid.is(FluidTags.WATER);
                boolean isFlowing = isWater && !fluid.isSource();
                waterFactor = WaterTurbineCore.computeWaterFactor(
                        isWater,
                        isFlowing,
                        level.getDayTime(),
                        level.isRaining(),
                        level.isThundering()
                );
            }
            core.stepSlow(REFRESH_PERIOD_S, waterFactor);
        }
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        double p = core.getFilteredPowerW();
        if (Math.abs(p - lastSavedPowerW) >= 0.5) {
            lastSavedPowerW = p;
            setChanged();
            if (level != null && !level.isClientSide()) {
                BlockState state = getBlockState();
                level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putDouble(TAG_FILTERED_POWER, core.getFilteredPowerW());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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
        tag.putDouble(TAG_FILTERED_POWER, core.getFilteredPowerW());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_FILTERED_POWER)) {
            core.setFilteredPowerW(tag.getDouble(TAG_FILTERED_POWER));
        }
        lastSavedPowerW = core.getFilteredPowerW();
    }
}
