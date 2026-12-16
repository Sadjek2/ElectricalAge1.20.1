package mods.eln.largemachines;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link GridTransformerBlock}.
 */
public class GridTransformerBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_RATIO = "Ratio";

    private final GridTransformerCore core = new GridTransformerCore();

    public GridTransformerBlockEntity(BlockPos pos, BlockState state) {
        super(LargeMachinesRegistries.GRID_TRANSFORMER_BLOCK_ENTITY.get(), pos, state);
    }

    public GridTransformerCore getCore() {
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
        return state.getBlock() instanceof GridTransformerBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (!state.hasProperty(GridTransformerBlock.FACING)) {
            return null;
        }
        Direction facing = state.getValue(GridTransformerBlock.FACING);
        if (direction == facing.getOpposite()) {
            return core.getPrimaryLoad();
        }
        if (direction == facing) {
            return core.getSecondaryLoad();
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Grid Transformer").machineExplosion());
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
        tag.putDouble(TAG_RATIO, core.getRatio());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_RATIO)) {
            core.setRatio(tag.getDouble(TAG_RATIO));
        }
    }
}
