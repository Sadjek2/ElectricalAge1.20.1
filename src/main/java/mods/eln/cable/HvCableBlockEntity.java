package mods.eln.cable;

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
 * BlockEntity for {@link HvCableBlock}, bridging {@link HvCableCore}
 * with {@link WorldCircuitManager}, {@link mods.eln.sim.destruct.DestructionQueue},
 * and NBT temperature persistence.
 */
public class HvCableBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_TEMP_REL = "ElnHvCableTempRel";

    private final HvCableCore core;
    private double lastSavedTempRel = 0.0;

    public HvCableBlockEntity(BlockPos pos, BlockState state) {
        this(resolveTier(state), pos, state);
    }

    private HvCableBlockEntity(HvCableTier tier, BlockPos pos, BlockState state) {
        super(CableRegistries.getBlockEntityType(tier), pos, state);
        this.core = new HvCableCore(tier);
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "HvCable[" + tier.registryName() + "]@" + worldPosition.toShortString();
            }
        });
    }

    private static HvCableTier resolveTier(BlockState state) {
        if (state != null && state.getBlock() instanceof HvCableBlock cableBlock) {
            return cableBlock.getTier();
        }
        return HvCableTier.MV_200V;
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

    public HvCableCore getCore() {
        return core;
    }

    public HvCableTier getTier() {
        return core.getTier();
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
        return core.getElectricalLoad();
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
        core.postSimulatorStep(dtSeconds);
        double tempRel = core.getRelativeTemperatureCelsius();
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_TEMP_REL, core.getRelativeTemperatureCelsius());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TEMP_REL)) {
            double tempRel = tag.getDouble(TAG_TEMP_REL);
            core.restoreRelativeTemperatureCelsius(tempRel);
            lastSavedTempRel = tempRel;
        }
    }
}
