package mods.eln.meters;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity bridging {@link MeterDeviceCore} with {@link WorldCircuitManager} and NBT persistence.
 */
public class MeterDeviceBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_ENERGY = "ElnMeterEnergyJ";
    private static final String TAG_THRESHOLD = "ElnAlarmThresholdV";
    private static final String TAG_SCALE = "ElnDisplayScale";

    private final MeterDeviceType type;
    private final MeterDeviceCore core;
    private double alarmSoundCooldown = 0.0;

    public MeterDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(MetersRegistries.getBlockEntityType(
                state.getBlock() instanceof MeterDeviceBlock b ? b.getType() : MeterDeviceType.ENERGY_METER), pos, state);
        this.type = state.getBlock() instanceof MeterDeviceBlock b ? b.getType() : MeterDeviceType.ENERGY_METER;
        this.core = new MeterDeviceCore(this.type);
    }

    public MeterDeviceCore getCore() {
        return core;
    }

    public MeterDeviceType getDeviceType() {
        return type;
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
        return direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return direction.getAxis().isHorizontal() ? core.getPortLoad() : null;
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
        core.stepSlow(dtSeconds);
        boolean active = type == MeterDeviceType.ALARM ? core.isAlarmActive() : Math.abs(core.getVoltage()) > 1.0;
        BlockState state = getBlockState();
        if (state.hasProperty(MeterDeviceBlock.ACTIVE) && state.getValue(MeterDeviceBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(MeterDeviceBlock.ACTIVE, active), 3);
        }
        if (type == MeterDeviceType.ALARM && core.isAlarmActive()) {
            alarmSoundCooldown -= dtSeconds;
            if (alarmSoundCooldown <= 0.0) {
                alarmSoundCooldown = 1.0;
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.get(),
                        SoundSource.BLOCKS, 1.0f, 1.6f);
            }
        } else {
            alarmSoundCooldown = 0.0;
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
        tag.putDouble(TAG_ENERGY, core.getCumulativeEnergyJ());
        tag.putDouble(TAG_THRESHOLD, core.getAlarmThresholdV());
        tag.putDouble(TAG_SCALE, core.getDisplayScale());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_ENERGY)) {
            core.setCumulativeEnergyJ(tag.getDouble(TAG_ENERGY));
        }
        if (tag.contains(TAG_THRESHOLD)) {
            core.setAlarmThresholdV(tag.getDouble(TAG_THRESHOLD));
        }
        if (tag.contains(TAG_SCALE)) {
            core.setDisplayScale(tag.getDouble(TAG_SCALE));
        }
    }
}
