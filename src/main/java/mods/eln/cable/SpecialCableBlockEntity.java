package mods.eln.cable;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link SpecialCableBlock}.
 */
public class SpecialCableBlockEntity extends BlockEntity implements IElnElectricalNode, IDestructible {
    private final SpecialCableTier tier;
    private final SpecialCableCore core;

    public SpecialCableBlockEntity(BlockPos pos, BlockState state) {
        this(resolveTier(state), pos, state);
    }

    private SpecialCableBlockEntity(SpecialCableTier tier, BlockPos pos, BlockState state) {
        super(CableRegistries.getSpecialCableBlockEntityType(tier), pos, state);
        this.tier = tier;
        this.core = new SpecialCableCore(tier);
        this.core.setDestructible(this);
    }

    private static SpecialCableTier resolveTier(BlockState state) {
        if (state != null && state.getBlock() instanceof SpecialCableBlock block) {
            return block.getTier();
        }
        return SpecialCableTier.SIGNAL;
    }

    public SpecialCableCore getCore() {
        return core;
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
    public BlockPos getNodePos() {
        return getBlockPos();
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        return direction != null;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return core.getElectricalLoad();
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
    }

    @Override
    public void destruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                1.0f, Level.ExplosionInteraction.BLOCK);
        level.removeBlock(worldPosition, false);
    }

    @Override
    public String describe() {
        return "SpecialCable(" + tier.getId() + ")@" + worldPosition.toShortString();
    }
}
