package mods.eln.largemachines;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link GridSwitchBlock}.
 */
public class GridSwitchBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_MANUAL_CLOSED = "ManualClosed";
    private static final String TAG_SIGNAL_CTRL = "SignalControl";

    private final GridSwitchCore core = new GridSwitchCore();

    public GridSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(LargeMachinesRegistries.GRID_SWITCH_BLOCK_ENTITY.get(), pos, state);
    }

    public GridSwitchCore getCore() {
        return core;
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
        return state.getBlock() instanceof GridSwitchBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (!state.hasProperty(GridSwitchBlock.FACING)) {
            return null;
        }
        Direction facing = state.getValue(GridSwitchBlock.FACING);
        if (direction == facing.getClockWise()) {
            return core.getRightLoad();
        }
        if (direction == facing.getCounterClockWise()) {
            return core.getLeftLoad();
        }
        if (direction == facing.getOpposite()) {
            return core.getSignalLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Grid Switch").machineExplosion());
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

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(TAG_MANUAL_CLOSED, core.isManualClosed());
        tag.putBoolean(TAG_SIGNAL_CTRL, core.isSignalControlEnabled());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_MANUAL_CLOSED)) {
            core.setManualClosed(tag.getBoolean(TAG_MANUAL_CLOSED));
        }
        if (tag.contains(TAG_SIGNAL_CTRL)) {
            core.setSignalControlEnabled(tag.getBoolean(TAG_SIGNAL_CTRL));
        }
    }
}
