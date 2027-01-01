package mods.eln.wireless;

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
 * BlockEntity bridging {@link WirelessDeviceCore} with {@link WorldCircuitManager} and {@link WirelessNetwork}.
 */
public class WirelessDeviceBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_CHANNEL = "ElnWirelessChannel";
    private final WirelessDeviceType type;
    private final WirelessDeviceCore core;

    public WirelessDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(WirelessRegistries.getBlockEntityType(
                state.getBlock() instanceof WirelessDeviceBlock b ? b.getDeviceType() : WirelessDeviceType.WIRELESS_TX), pos, state);
        this.type = state.getBlock() instanceof WirelessDeviceBlock b ? b.getDeviceType() : WirelessDeviceType.WIRELESS_TX;
        this.core = new WirelessDeviceCore(this.type);
    }

    public WirelessDeviceCore getCore() {
        return core;
    }

    public WirelessDeviceType getDeviceType() {
        return type;
    }

    private WirelessNetwork.NodeKey nodeKey() {
        String dim = level != null ? level.dimension().location().toString() : "unknown";
        return new WirelessNetwork.NodeKey(dim, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
    }

    private int countStackedAntennas() {
        if (level == null) {
            return 0;
        }
        int count = 0;
        for (int dy = 1; dy <= 4; dy++) {
            BlockPos check = worldPosition.above(dy);
            if (level.getBlockState(check).getBlock() instanceof WirelessDeviceBlock b
                    && b.getDeviceType() == WirelessDeviceType.WIRELESS_ANTENNA) {
                count++;
            } else {
                break;
            }
        }
        return count;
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
        return type != WirelessDeviceType.WIRELESS_ANTENNA && direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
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
        if (level == null || level.isClientSide()) {
            return;
        }
        core.setAntennaCount(countStackedAntennas());
        core.stepWireless(nodeKey());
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
            WirelessNetwork.removeTransmitter(nodeKey());
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            WirelessNetwork.removeTransmitter(nodeKey());
            WorldCircuitManager.unregister(level, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_CHANNEL, core.getChannel());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_CHANNEL)) {
            core.setChannel(tag.getInt(TAG_CHANNEL));
        }
    }
}
