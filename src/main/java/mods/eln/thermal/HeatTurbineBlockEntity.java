package mods.eln.thermal;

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
 * BlockEntity for {@link HeatTurbineBlock}, bridging {@link HeatTurbineCore}
 * with {@link WorldCircuitManager} and NBT persistence.
 */
public class HeatTurbineBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_WARM_TEMP_REL = "ElnTurbineWarmTempRel";
    private static final String TAG_COOL_TEMP_REL = "ElnTurbineCoolTempRel";

    private final HeatTurbineCore core;
    private double lastSavedWarmTempRel = 0.0;
    private double lastSavedCoolTempRel = 0.0;

    public HeatTurbineBlockEntity(HeatTurbineTier tier, BlockPos pos, BlockState state) {
        super(tier == HeatTurbineTier.MV_200V
                ? ThermalRegistries.HEAT_TURBINE_200V_BLOCK_ENTITY.get()
                : ThermalRegistries.HEAT_TURBINE_50V_BLOCK_ENTITY.get(), pos, state);
        this.core = new HeatTurbineCore(tier);
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "HeatTurbine[" + tier.registryName() + "]@" + worldPosition.toShortString();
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
                2.5f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public HeatTurbineCore getCore() {
        return core;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(HeatTurbineBlock.FACING)) {
            return state.getValue(HeatTurbineBlock.FACING);
        }
        return Direction.NORTH;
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
        Direction facing = getFacing();
        if (direction == facing || direction == facing.getOpposite()) {
            return core.getInputLoad();
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getWarmLoad();
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoadForDirection(Direction direction) {
        Direction facing = getFacing();
        if (direction == facing.getClockWise()) {
            return core.getWarmLoad();
        }
        if (direction == facing.getCounterClockWise()) {
            return core.getCoolLoad();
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
        double warm = core.getWarmTempRelC();
        double cool = core.getCoolTempRelC();
        if (Math.abs(warm - lastSavedWarmTempRel) >= 0.25 || Math.abs(cool - lastSavedCoolTempRel) >= 0.25) {
            lastSavedWarmTempRel = warm;
            lastSavedCoolTempRel = cool;
            setChanged();
        }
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
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_WARM_TEMP_REL, core.getWarmTempRelC());
        tag.putDouble(TAG_COOL_TEMP_REL, core.getCoolTempRelC());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_WARM_TEMP_REL)) {
            core.setWarmTempRelC(tag.getDouble(TAG_WARM_TEMP_REL));
        }
        if (tag.contains(TAG_COOL_TEMP_REL)) {
            core.setCoolTempRelC(tag.getDouble(TAG_COOL_TEMP_REL));
        }
        lastSavedWarmTempRel = core.getWarmTempRelC();
        lastSavedCoolTempRel = core.getCoolTempRelC();
    }
}
