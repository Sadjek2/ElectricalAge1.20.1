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
 * BlockEntity for {@link ThermalCableBlock}, bridging {@link ThermalCableCore}
 * with {@link WorldCircuitManager}, {@link mods.eln.sim.destruct.DestructionQueue},
 * and NBT temperature persistence.
 */
public class ThermalCableBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_TEMP_REL = "ElnThermalCableTempRel";

    private final ThermalCableCore core;
    private double lastSavedTempRel = 0.0;

    public ThermalCableBlockEntity(BlockPos pos, BlockState state) {
        super(ThermalRegistries.THERMAL_CABLE_BLOCK_ENTITY.get(), pos, state);
        this.core = new ThermalCableCore();
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "ThermalCable@" + worldPosition.toShortString();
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
                1.5f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public ThermalCableCore getCore() {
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
        return true;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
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
        double tempRel = core.getTemperatureRelC();
        if (Math.abs(tempRel - lastSavedTempRel) >= 0.25) {
            lastSavedTempRel = tempRel;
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
        tag.putDouble(TAG_TEMP_REL, core.getTemperatureRelC());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TEMP_REL)) {
            core.setTemperatureRelC(tag.getDouble(TAG_TEMP_REL));
            lastSavedTempRel = core.getTemperatureRelC();
        }
    }
}
