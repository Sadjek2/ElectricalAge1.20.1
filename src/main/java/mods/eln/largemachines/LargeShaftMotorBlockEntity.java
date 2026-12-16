package mods.eln.largemachines;

import mods.eln.mechanical.ShaftDirection;
import mods.eln.mechanical.SimpleShaftBlockEntity;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * {@link BlockEntity} for {@link LargeShaftMotorBlock}.
 */
public class LargeShaftMotorBlockEntity extends SimpleShaftBlockEntity implements IElnElectricalNode {
    private final LargeShaftMotorCore core = new LargeShaftMotorCore();

    public LargeShaftMotorBlockEntity(BlockPos pos, BlockState state) {
        super(LargeMachinesRegistries.LARGE_SHAFT_MOTOR_BLOCK_ENTITY.get(), pos, state);
        this.core.setShaft(this.shaft);
    }

    public LargeShaftMotorCore getCore() {
        return core;
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(LargeShaftMotorBlock.FACING);
        return List.of(fromMcDirection(facing.getClockWise()), fromMcDirection(facing.getCounterClockWise()));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LargeShaftMotorBlockEntity be) {
        if (!level.isClientSide()) {
            SimpleShaftBlockEntity.serverTick(level, pos, state, be);
            be.core.setShaft(be.shaft);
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
        return state.getBlock() instanceof LargeShaftMotorBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Large Shaft Motor").machineExplosion());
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
