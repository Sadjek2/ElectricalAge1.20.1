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
 * BlockEntity for {@link ElectricalRedstoneOutputBlock}, bridging {@link ElectricalRedstoneOutputCore}
 * with {@link WorldCircuitManager}, neighbor redstone updates, and NBT persistence.
 */
public class ElectricalRedstoneOutputBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_REDSTONE_LEVEL = "ElnRedstoneLevel";
    private static final String TAG_INPUT_VOLTAGE = "ElnInputVoltage";

    private final ElectricalRedstoneOutputCore core = new ElectricalRedstoneOutputCore();

    public ElectricalRedstoneOutputBlockEntity(BlockPos pos, BlockState state) {
        super(RedstoneIoRegistries.ELECTRICAL_REDSTONE_OUTPUT_BLOCK_ENTITY.get(), pos, state);
        this.core.setOnRedstoneChanged(this::onRedstoneChanged);
    }

    public ElectricalRedstoneOutputCore getCore() {
        return core;
    }

    private void onRedstoneChanged() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        int power = core.getRedstoneLevel();
        if (state.hasProperty(ElectricalRedstoneOutputBlock.POWER)
                && state.getValue(ElectricalRedstoneOutputBlock.POWER) != power) {
            level.setBlock(worldPosition, state.setValue(ElectricalRedstoneOutputBlock.POWER, power), Block.UPDATE_ALL);
        }
        level.updateNeighborsAt(worldPosition, state.getBlock());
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
            return core.getInputLoad();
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_REDSTONE_LEVEL, core.getRedstoneLevel());
        tag.putDouble(TAG_INPUT_VOLTAGE, core.getInputVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        int redstoneLevel = tag.getInt(TAG_REDSTONE_LEVEL);
        double inputVoltage = tag.contains(TAG_INPUT_VOLTAGE) ? tag.getDouble(TAG_INPUT_VOLTAGE) : 0.0;
        core.loadState(redstoneLevel, inputVoltage);
    }
}
