package mods.eln.mechanical;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link WindTurbineBlock}, scanning surrounding blocks for wind obstruction
 * and bridging {@link WindTurbineCore} with {@link WorldCircuitManager}.
 */
public class WindTurbineBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final int HUB_OFFSET_Y = 3;
    private static final int SCAN_RADIUS_X = 7;
    private static final int SCAN_RADIUS_Y = 2;
    private static final int SCAN_RADIUS_Z = 7;
    private static final int BLOCK_MALUS_FREE_COUNT = 2;
    private static final double BLOCK_MALUS = 0.05;
    private static final double ENV_RESCAN_PERIOD_S = 10.0;

    private static final String TAG_ROTOR_RADS = "ElnWindRotorRads";
    private static final String TAG_ENV_FACTOR = "ElnWindEnvFactor";
    private static final String TAG_FILTERED_V = "ElnWindFilteredV";

    private final WindTurbineCore core = new WindTurbineCore();
    private double envScanTimer = 0.0;
    private double lastSavedRads = 0.0;

    public WindTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.WIND_TURBINE_BLOCK_ENTITY.get(), pos, state);
    }

    public WindTurbineCore getCore() {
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
        return direction.getAxis().isHorizontal() ? core.getPositiveLoad() : null;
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
    public void preSimulatorStep(double dtSeconds) {
        if (level == null || level.isClientSide()) {
            return;
        }
        envScanTimer -= dtSeconds;
        if (envScanTimer <= 0.0) {
            envScanTimer = ENV_RESCAN_PERIOD_S;
            rescanEnvironmentFactor();
        }
        double ambientWind = WindTurbineCore.computeAmbientWindMs(
                worldPosition.getY() + HUB_OFFSET_Y,
                level.isRaining(),
                level.isThundering()
        );
        core.stepSlow(dtSeconds, ambientWind);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        double rads = core.getRotorRads();
        if (Math.abs(rads - lastSavedRads) >= 0.25) {
            lastSavedRads = rads;
            setChanged();
            if (level != null && !level.isClientSide()) {
                BlockState state = getBlockState();
                level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putDouble(TAG_ROTOR_RADS, core.getRotorRads());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void rescanEnvironmentFactor() {
        if (level == null) {
            return;
        }
        int cx = worldPosition.getX();
        int cy = worldPosition.getY() + HUB_OFFSET_Y;
        int cz = worldPosition.getZ();
        int busyCount = -BLOCK_MALUS_FREE_COUNT;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = cx - SCAN_RADIUS_X; x <= cx + SCAN_RADIUS_X; x++) {
            for (int y = cy - SCAN_RADIUS_Y; y <= cy + SCAN_RADIUS_Y; y++) {
                for (int z = cz - SCAN_RADIUS_Z; z <= cz + SCAN_RADIUS_Z; z++) {
                    cursor.set(x, y, z);
                    if (!level.isLoaded(cursor)) {
                        return;
                    }
                    if (!level.getBlockState(cursor).isAir()) {
                        busyCount++;
                    }
                }
            }
        }
        double factor = 1.0 - Math.max(0, busyCount) * BLOCK_MALUS;
        core.setEnvironmentWindFactor(factor);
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
        tag.putDouble(TAG_ROTOR_RADS, core.getRotorRads());
        tag.putDouble(TAG_ENV_FACTOR, core.getEnvironmentWindFactor());
        tag.putDouble(TAG_FILTERED_V, core.getFilteredOutputVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_ROTOR_RADS)) {
            core.setRotorRads(tag.getDouble(TAG_ROTOR_RADS));
        }
        if (tag.contains(TAG_ENV_FACTOR)) {
            core.setEnvironmentWindFactor(tag.getDouble(TAG_ENV_FACTOR));
        }
        if (tag.contains(TAG_FILTERED_V)) {
            core.setFilteredOutputVoltage(tag.getDouble(TAG_FILTERED_V));
        }
        lastSavedRads = core.getRotorRads();
    }
}
