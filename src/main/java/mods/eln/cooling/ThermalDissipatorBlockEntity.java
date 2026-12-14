package mods.eln.cooling;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link ThermalDissipatorBlock}, bridging {@link ThermalDissipatorCore}
 * with {@link WorldCircuitManager}, {@link mods.eln.sim.destruct.DestructionQueue}, and NBT persistence.
 */
public class ThermalDissipatorBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_TEMP_REL = "ElnDissipatorTempRel";

    private final ThermalDissipatorCore core;

    public ThermalDissipatorBlockEntity(ThermalDissipatorCore.Mode mode, BlockPos pos, BlockState state) {
        super(mode == ThermalDissipatorCore.Mode.ACTIVE
                ? CoolingRegistries.ACTIVE_THERMAL_DISSIPATOR_BLOCK_ENTITY.get()
                : CoolingRegistries.PASSIVE_THERMAL_DISSIPATOR_BLOCK_ENTITY.get(), pos, state);
        this.core = new ThermalDissipatorCore(mode);
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "ThermalDissipator(" + mode.name() + ")@" + worldPosition.toShortString();
            }
        });
    }

    private void onOverloadDestruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        level.explode(
                null,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5,
                2.0f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public ThermalDissipatorCore getCore() {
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
        return direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (core.getMode() == ThermalDissipatorCore.Mode.PASSIVE) {
            return null;
        }
        Direction facing = getFacing();
        if (direction == facing || direction == facing.getOpposite()) {
            return core.getElectricalLoad();
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoadForDirection(Direction direction) {
        if (!canConnectInDirection(direction)) {
            return null;
        }
        if (!acceptsThermalConnection(core.getMode(), getFacing(), direction)) {
            return null;
        }
        return core.getThermalLoad();
    }

    static boolean acceptsThermalConnection(ThermalDissipatorCore.Mode mode, Direction facing, Direction direction) {
        if (!direction.getAxis().isHorizontal()) {
            return false;
        }
        if (mode == ThermalDissipatorCore.Mode.ACTIVE) {
            return direction != facing && direction != facing.getOpposite();
        }
        return true;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(ThermalDissipatorBlock.FACING)) {
            return state.getValue(ThermalDissipatorBlock.FACING);
        }
        return Direction.NORTH;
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
        tag.putDouble(TAG_TEMP_REL, core.getTemperatureCelsius());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TEMP_REL)) {
            core.setTemperatureCelsius(tag.getDouble(TAG_TEMP_REL));
        }
    }
}
