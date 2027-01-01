package mods.eln.analog;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity bridging {@link AnalogDeviceCore} with {@link WorldCircuitManager}.
 */
public class AnalogDeviceBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_TOGGLED = "ElnAnalogToggled";
    private static final String TAG_GAIN = "ElnAnalogGain";
    private static final String TAG_SETPOINT = "ElnAnalogSetpoint";

    private final AnalogDeviceType type;
    private final AnalogDeviceCore core;

    public AnalogDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(AnalogRegistries.getBlockEntityType(
                state.getBlock() instanceof AnalogDeviceBlock b ? b.getDeviceType() : AnalogDeviceType.OP_AMP), pos, state);
        this.type = state.getBlock() instanceof AnalogDeviceBlock b ? b.getDeviceType() : AnalogDeviceType.OP_AMP;
        this.core = new AnalogDeviceCore(this.type);
    }

    public AnalogDeviceCore getCore() {
        return core;
    }

    public AnalogDeviceType getDeviceType() {
        return type;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(AnalogDeviceBlock.FACING) ? state.getValue(AnalogDeviceBlock.FACING) : Direction.NORTH;
    }

    @Override
    public BlockPos getNodePos() {
        return worldPosition;
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        return direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (!direction.getAxis().isHorizontal()) {
            return null;
        }
        Direction facing = getFacing();
        if (direction == facing) {
            return core.getOutputLoad();
        }
        if (type.isTwoInput() && direction == facing.getCounterClockWise()) {
            return core.getInputBLoad();
        }
        return core.getInputALoad();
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
        core.step(dtSeconds);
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
        tag.putBoolean(TAG_TOGGLED, core.isToggledOn());
        tag.putDouble(TAG_GAIN, core.getGain());
        tag.putDouble(TAG_SETPOINT, core.getSetpointV());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TOGGLED)) {
            core.setToggledOn(tag.getBoolean(TAG_TOGGLED));
        }
        if (tag.contains(TAG_GAIN)) {
            core.setGain(tag.getDouble(TAG_GAIN));
        }
        if (tag.contains(TAG_SETPOINT)) {
            core.setSetpointV(tag.getDouble(TAG_SETPOINT));
        }
    }
}
