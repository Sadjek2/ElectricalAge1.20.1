package mods.eln.fuse;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link ElectricalFuseHolderBlock}, bridging {@link ElectricalFuseCore}
 * with {@link WorldCircuitManager}, block-state synchronization, sound feedback, and NBT persistence.
 */
public class ElectricalFuseHolderBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_FUSE_TIER = "ElnFuseTier";
    private static final String TAG_FUSE_BLOWN = "ElnFuseBlown";
    private static final String TAG_OVERLOAD_INTEGRAL = "ElnFuseOverloadIntegral";
    private static final String TAG_A_VOLTAGE = "ElnAVoltage";
    private static final String TAG_B_VOLTAGE = "ElnBVoltage";

    private final ElectricalFuseCore core;

    public ElectricalFuseHolderBlockEntity(BlockPos pos, BlockState state) {
        super(FuseRegistries.ELECTRICAL_FUSE_HOLDER_BLOCK_ENTITY.get(), pos, state);
        this.core = new ElectricalFuseCore();
        this.core.setOnStateChanged(this::onCoreStateChanged);
    }

    public ElectricalFuseCore getCore() {
        return core;
    }

    /**
     * Installs a new intact fuse of {@code newTier} and returns the previously installed cartridge
     * (intact or blown), or {@link ItemStack#EMPTY} if the holder was empty.
     */
    public ItemStack installFuse(FuseTier newTier) {
        ItemStack previous = getCurrentFuseStack();
        core.installFuse(newTier);
        setChanged();
        return previous;
    }

    /**
     * Removes the currently installed fuse (intact or blown) and returns it as an {@link ItemStack},
     * or {@link ItemStack#EMPTY} if empty.
     */
    public ItemStack removeFuse() {
        ItemStack previous = getCurrentFuseStack();
        if (!previous.isEmpty()) {
            core.removeFuse();
            setChanged();
        }
        return previous;
    }

    /**
     * Returns a copy of the currently installed fuse cartridge, or {@link ItemStack#EMPTY} if empty.
     */
    public ItemStack getCurrentFuseStack() {
        FuseTier tier = core.getInstalledTier();
        if (tier == null) {
            return ItemStack.EMPTY;
        }
        return FuseRegistries.createFuseStack(tier, core.isBlown());
    }

    private ElectricalFuseHolderBlock.FuseHolderState computeHolderState() {
        if (core.getInstalledTier() == null) {
            return ElectricalFuseHolderBlock.FuseHolderState.EMPTY;
        }
        return core.isBlown()
                ? ElectricalFuseHolderBlock.FuseHolderState.BLOWN
                : ElectricalFuseHolderBlock.FuseHolderState.OK;
    }

    private void onCoreStateChanged() {
        if (level == null || level.isClientSide()) {
            return;
        }
        ElectricalFuseHolderBlock.FuseHolderState target = computeHolderState();
        BlockState state = getBlockState();
        if (state.hasProperty(ElectricalFuseHolderBlock.FUSE_STATE)
                && state.getValue(ElectricalFuseHolderBlock.FUSE_STATE) != target) {
            level.setBlock(worldPosition, state.setValue(ElectricalFuseHolderBlock.FUSE_STATE, target), Block.UPDATE_ALL);
        }
        if (target == ElectricalFuseHolderBlock.FuseHolderState.BLOWN) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35f, 1.4f);
        } else {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, 1.1f);
        }
        setChanged();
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
        return direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)
                || direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getALoad();
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK)) {
            return core.getBLoad();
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
    public void postSimulatorStep(double dtSeconds) {
        core.postSimulatorStep(dtSeconds);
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
    public void setBlockState(BlockState newState) {
        BlockState oldState = getBlockState();
        super.setBlockState(newState);
        if (level != null && !level.isClientSide() && oldState != null) {
            boolean facingChanged = oldState.hasProperty(ElectricalFuseHolderBlock.FACING)
                    && newState.hasProperty(ElectricalFuseHolderBlock.FACING)
                    && oldState.getValue(ElectricalFuseHolderBlock.FACING) != newState.getValue(ElectricalFuseHolderBlock.FACING);
            boolean faceChanged = oldState.hasProperty(ElectricalFuseHolderBlock.FACE)
                    && newState.hasProperty(ElectricalFuseHolderBlock.FACE)
                    && oldState.getValue(ElectricalFuseHolderBlock.FACE) != newState.getValue(ElectricalFuseHolderBlock.FACE);
            if (facingChanged || faceChanged) {
                WorldCircuitManager.refreshConnections(level, this);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        FuseTier tier = core.getInstalledTier();
        if (tier != null) {
            tag.putString(TAG_FUSE_TIER, tier.getId());
        } else {
            tag.remove(TAG_FUSE_TIER);
        }
        tag.putBoolean(TAG_FUSE_BLOWN, core.isBlown());
        tag.putDouble(TAG_OVERLOAD_INTEGRAL, core.getOverloadIntegral());
        tag.putDouble(TAG_A_VOLTAGE, core.getAVoltage());
        tag.putDouble(TAG_B_VOLTAGE, core.getBVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        FuseTier tier = tag.contains(TAG_FUSE_TIER) ? FuseTier.fromId(tag.getString(TAG_FUSE_TIER)) : null;
        boolean blown = tag.getBoolean(TAG_FUSE_BLOWN);
        double integral = tag.getDouble(TAG_OVERLOAD_INTEGRAL);
        double aVoltage = tag.getDouble(TAG_A_VOLTAGE);
        double bVoltage = tag.getDouble(TAG_B_VOLTAGE);
        core.restoreState(tier, blown, integral, aVoltage, bVoltage);
    }
}
