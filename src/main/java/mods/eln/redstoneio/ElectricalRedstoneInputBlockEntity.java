package mods.eln.redstoneio;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link ElectricalRedstoneInputBlock}, bridging {@link ElectricalRedstoneInputCore}
 * with {@link WorldCircuitManager}, world redstone signal reading, and NBT persistence.
 */
public class ElectricalRedstoneInputBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_REDSTONE_LEVEL = "ElnRedstoneLevel";
    private static final String TAG_OUTPUT_VOLTAGE = "ElnOutputVoltage";

    private final ElectricalRedstoneInputCore core = new ElectricalRedstoneInputCore();

    public ElectricalRedstoneInputBlockEntity(BlockPos pos, BlockState state) {
        super(RedstoneIoRegistries.ELECTRICAL_REDSTONE_INPUT_BLOCK_ENTITY.get(), pos, state);
        this.core.setOnSignalChanged(this::onSignalChanged);
    }

    public ElectricalRedstoneInputCore getCore() {
        return core;
    }

    public void refreshInputSignal() {
        if (level == null || level.isClientSide()) {
            return;
        }
        int signal = level.getBestNeighborSignal(worldPosition);
        core.setRedstoneLevel(signal);
    }

    private void onSignalChanged() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        int power = core.getRedstoneLevel();
        if (state.hasProperty(ElectricalRedstoneInputBlock.POWER)
                && state.getValue(ElectricalRedstoneInputBlock.POWER) != power) {
            level.setBlock(worldPosition, state.setValue(ElectricalRedstoneInputBlock.POWER, power), Block.UPDATE_CLIENTS);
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
        return direction == SurfaceMountHelper.getPortDirection(getBlockState(), SurfaceMountHelper.LocalDir.FORWARD);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (direction == SurfaceMountHelper.getPortDirection(getBlockState(), SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getOutputLoad();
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
        refreshInputSignal();
        core.preSimulatorStep(dtSeconds);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        core.postSimulatorStep(dtSeconds);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            refreshInputSignal();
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_REDSTONE_LEVEL, core.getRedstoneLevel());
        tag.putDouble(TAG_OUTPUT_VOLTAGE, core.getOutputVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        int redstoneLevel = tag.getInt(TAG_REDSTONE_LEVEL);
        double outputVoltage = tag.contains(TAG_OUTPUT_VOLTAGE) ? tag.getDouble(TAG_OUTPUT_VOLTAGE) : 0.0;
        core.loadState(redstoneLevel, outputVoltage);
    }
}
