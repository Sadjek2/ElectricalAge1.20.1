package mods.eln.solar;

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
 * BlockEntity for {@link SolarPanelGhostBlock}.
 * When marked as {@code isGroundPort}, exposes the master {@link SolarPanelBlockEntity}'s
 * negative electrical load on the rear face (away from the master block).
 */
public class SolarPanelGhostBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_MASTER_POS = "ElnMasterPos";
    private static final String TAG_FACING = "ElnMasterFacing";
    private static final String TAG_GROUND_PORT = "ElnGroundPort";

    private BlockPos masterPos;
    private Direction masterFacing = Direction.NORTH;
    private boolean groundPort = false;

    public SolarPanelGhostBlockEntity(BlockPos pos, BlockState state) {
        super(SolarRegistries.SOLAR_PANEL_GHOST_BLOCK_ENTITY.get(), pos, state);
    }

    public void configure(BlockPos masterPos, Direction masterFacing, boolean groundPort) {
        this.masterPos = masterPos.immutable();
        this.masterFacing = masterFacing;
        this.groundPort = groundPort;
        setChanged();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Nullable
    public BlockPos getMasterPos() {
        return masterPos;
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
        if (!groundPort || !direction.getAxis().isHorizontal()) {
            return false;
        }
        return direction == masterFacing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (!canConnectInDirection(direction) || level == null || masterPos == null) {
            return null;
        }
        if (level.getBlockEntity(masterPos) instanceof SolarPanelBlockEntity master) {
            return master.getNegativeLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        // Master SolarPanelBlockEntity owns the negativeLoad registration.
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        // Master SolarPanelBlockEntity owns the negativeLoad lifecycle.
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
        if (masterPos != null) {
            tag.putLong(TAG_MASTER_POS, masterPos.asLong());
        }
        tag.putString(TAG_FACING, masterFacing.getName());
        tag.putBoolean(TAG_GROUND_PORT, groundPort);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_MASTER_POS)) {
            masterPos = BlockPos.of(tag.getLong(TAG_MASTER_POS));
        }
        if (tag.contains(TAG_FACING)) {
            Direction parsed = Direction.byName(tag.getString(TAG_FACING));
            if (parsed != null && parsed.getAxis().isHorizontal()) {
                masterFacing = parsed;
            }
        }
        groundPort = tag.getBoolean(TAG_GROUND_PORT);
    }
}
