package mods.eln.advanced;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link FloodlightBlock}.
 */
public class FloodlightBlockEntity extends BlockEntity implements IElnElectricalNode {
    private final FloodlightCore core;

    public FloodlightBlockEntity(BlockPos pos, BlockState state) {
        this(resolveSpec(state), pos, state);
    }

    private FloodlightBlockEntity(FloodlightCore.LightSpec spec, BlockPos pos, BlockState state) {
        super(AdvancedRegistries.getLightBlockEntityType(spec), pos, state);
        this.core = new FloodlightCore(spec);
    }

    private static FloodlightCore.LightSpec resolveSpec(BlockState state) {
        if (state != null && state.getBlock() instanceof FloodlightBlock block) {
            return block.getSpec();
        }
        return FloodlightCore.LightSpec.BASIC_FLOODLIGHT;
    }

    public FloodlightCore getCore() {
        return core;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FloodlightBlockEntity be) {
        if (level.isClientSide()) {
            return;
        }
        boolean lit = be.core.isLit();
        if (state.hasProperty(FloodlightBlock.LIT) && state.getValue(FloodlightBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(FloodlightBlock.LIT, lit), Block.UPDATE_ALL);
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
        return state.getBlock() instanceof FloodlightBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, core.getSpec().id()).machineExplosion());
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
