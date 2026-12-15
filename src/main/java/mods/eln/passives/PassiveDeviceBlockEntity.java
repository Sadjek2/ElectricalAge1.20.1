package mods.eln.passives;

import mods.eln.blocks.SurfaceMountHelper;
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

import java.util.Locale;

/**
 * Shared {@link BlockEntity} for all {@link PassiveDeviceType} blocks.
 */
public class PassiveDeviceBlockEntity extends BlockEntity implements IElnElectricalNode, IDestructible {
    private static final String TAG_PARAM = "DeviceParam";
    private static final String TAG_ACTIVE = "DeviceActive";

    private final PassiveDeviceType deviceType;
    private final PassiveDeviceCore core;

    public PassiveDeviceBlockEntity(BlockPos pos, BlockState state) {
        this(resolveType(state), pos, state);
    }

    private PassiveDeviceBlockEntity(PassiveDeviceType type, BlockPos pos, BlockState state) {
        super(PassivesRegistries.getBlockEntityType(type), pos, state);
        this.deviceType = type;
        this.core = new PassiveDeviceCore(type);
        this.core.setDestructible(this);
    }

    private static PassiveDeviceType resolveType(BlockState state) {
        if (state != null && state.getBlock() instanceof PassiveDeviceBlock block) {
            return block.getDeviceType();
        }
        return PassiveDeviceType.CABLE_HUB;
    }

    public PassiveDeviceCore getCore() {
        return core;
    }

    public String formatStatus() {
        double v = Math.abs(core.getPrimaryLoad().getVoltage());
        return switch (deviceType.getCategory()) {
            case RESISTOR, RHEOSTAT, THERMISTOR ->
                    String.format(Locale.ROOT, "[ELN] R = %.1f Ohm | %.1f V", core.getParam(), v);
            case CURRENT_RELAY ->
                    String.format(Locale.ROOT, "[ELN] Trip >= %.1f A (%s)", core.getParam(), core.isStateActive() ? "ON" : "OFF");
            case SWITCH, RELAY ->
                    String.format(Locale.ROOT, "[ELN] %s | %.1f V", core.isStateActive() ? "CLOSED" : "OPEN", v);
            case CREATIVE_VOLTAGE ->
                    String.format(Locale.ROOT, "[ELN] Source: %.0f V", core.getParam());
            case CREATIVE_CURRENT ->
                    String.format(Locale.ROOT, "[ELN] Source: %.1f A", core.getParam());
            default -> String.format(Locale.ROOT, "[ELN] %.1f V", v);
        };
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
        return getElectricalLoadForDirection(direction) != null || getThermalLoadForDirection(direction) != null;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        Direction back = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
        Direction left = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT);
        Direction right = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT);

        return switch (deviceType.getCategory()) {
            case HUB, SOCKET, CREATIVE_VOLTAGE, CREATIVE_CURRENT ->
                    (direction == forward || direction == back || direction == left || direction == right)
                            ? core.getPrimaryLoad()
                            : null;
            case RESISTOR, INDUCTOR, SWITCH, THERMISTOR -> {
                if (direction == back) yield core.getPrimaryLoad();
                if (direction == forward) yield core.getSecondaryLoad();
                yield null;
            }
            case RHEOSTAT, RELAY, CURRENT_RELAY -> {
                if (direction == back) yield core.getPrimaryLoad();
                if (direction == forward) yield core.getSecondaryLoad();
                if (direction == left || direction == right) yield core.getControlLoad();
                yield null;
            }
        };
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoadForDirection(Direction direction) {
        if (core.getThermalLoad() == null) {
            return null;
        }
        BlockState state = getBlockState();
        Direction left = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT);
        Direction right = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT);
        return (direction == left || direction == right) ? core.getThermalLoad() : null;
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
        core.step();
    }

    @Override
    public void destruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                1.5f, Level.ExplosionInteraction.BLOCK);
        level.removeBlock(worldPosition, false);
    }

    @Override
    public String describe() {
        return "Passive(" + deviceType.getId() + ")@" + worldPosition.toShortString();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_PARAM, core.getParam());
        tag.putBoolean(TAG_ACTIVE, core.isStateActive());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_PARAM)) {
            core.setParam(tag.getDouble(TAG_PARAM));
        }
        if (tag.contains(TAG_ACTIVE)) {
            core.setStateActive(tag.getBoolean(TAG_ACTIVE));
        }
    }
}
