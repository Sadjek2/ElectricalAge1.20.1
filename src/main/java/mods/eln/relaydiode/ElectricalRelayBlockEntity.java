package mods.eln.relaydiode;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link ElectricalRelayBlock}, bridging {@link ElectricalRelayCore}
 * with {@link WorldCircuitManager}, {@link MenuProvider}, sound effects, and NBT persistence.
 */
public class ElectricalRelayBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_SWITCH_STATE = "ElnSwitchState";
    private static final String TAG_DEFAULT_OUTPUT = "ElnDefaultOutput";
    private static final String TAG_GATE_STATE = "ElnGateState";
    private static final String TAG_A_VOLTAGE = "ElnAVoltage";
    private static final String TAG_B_VOLTAGE = "ElnBVoltage";
    private static final String TAG_GATE_VOLTAGE = "ElnGateVoltage";

    private final ElectricalRelayCore core;
    private final ContainerData containerData;

    public ElectricalRelayBlockEntity(BlockPos pos, BlockState state) {
        super(RelayDiodeRegistries.ELECTRICAL_RELAY_BLOCK_ENTITY.get(), pos, state);
        ElectricalRelayTier tier = state.getBlock() instanceof ElectricalRelayBlock block
                ? block.getTier()
                : ElectricalRelayTier.LV_50V;
        this.core = new ElectricalRelayCore(tier);
        this.core.setOnSwitchStateChanged(this::onSwitchStateChanged);
        this.containerData = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> core.isSwitchState() ? 1 : 0;
                    case 1 -> core.isDefaultOutput() ? 1 : 0;
                    case 2 -> clampShort(core.getGateVoltage() * 100.0);
                    case 3 -> clampShort(core.getAVoltage() * 10.0);
                    case 4 -> clampShort(core.getBVoltage() * 10.0);
                    case 5 -> clampShort(core.getCurrent() * 100.0);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Synced server -> client via ContainerData
            }

            @Override
            public int getCount() {
                return ElectricalRelayMenu.DATA_COUNT;
            }
        };
    }

    private static int clampShort(double value) {
        if (!Double.isFinite(value)) {
            return 0;
        }
        return (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value)));
    }

    public ElectricalRelayCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public void toggleDefaultOutput() {
        core.toggleDefaultOutput();
        setChanged();
    }

    private void onSwitchStateChanged() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(ElectricalRelayBlock.CLOSED)
                && state.getValue(ElectricalRelayBlock.CLOSED) != core.isSwitchState()) {
            level.setBlock(worldPosition, state.setValue(ElectricalRelayBlock.CLOSED, core.isSwitchState()), Block.UPDATE_ALL);
        }
        level.playSound(
                null,
                worldPosition,
                SoundEvents.LEVER_CLICK,
                SoundSource.BLOCKS,
                0.1f,
                core.isSwitchState() ? 2.0f : 1.7f
        );
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        String key = core.getTier() == ElectricalRelayTier.SIGNAL
                ? "block.eln.electrical_relay_signal"
                : "block.eln.electrical_relay";
        return Component.translatable(key);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectricalRelayMenu(containerId, playerInventory, this);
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
        BlockState state = getBlockState();
        return direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)
                || direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT)
                || direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getGateLoad();
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT)) {
            return core.getALoad();
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT)) {
            return core.getBLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        core.attachToSimulator(simulator, new mods.eln.sim.destruct.IDestructible() {
            @Override
            public void destruct() {
                if (level != null && !level.isClientSide()) {
                    WorldCircuitManager.queueDestruction(
                            level,
                            new WorldExplosion(level, worldPosition, "Electrical Relay").cableExplosion()
                    );
                }
            }

            @Override
            public String describe() {
                return "Electrical Relay at " + worldPosition;
            }
        });
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        core.postSimulatorStep(dtSeconds);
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
    public void setBlockState(BlockState newState) {
        BlockState oldState = getBlockState();
        super.setBlockState(newState);
        if (level != null && !level.isClientSide()
                && oldState != null
                && oldState.hasProperty(ElectricalRelayBlock.FACING)
                && newState.hasProperty(ElectricalRelayBlock.FACING)
                && oldState.getValue(ElectricalRelayBlock.FACING) != newState.getValue(ElectricalRelayBlock.FACING)) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(TAG_SWITCH_STATE, core.isSwitchState());
        tag.putBoolean(TAG_DEFAULT_OUTPUT, core.isDefaultOutput());
        tag.putBoolean(TAG_GATE_STATE, core.isGateState());
        tag.putDouble(TAG_A_VOLTAGE, core.getAVoltage());
        tag.putDouble(TAG_B_VOLTAGE, core.getBVoltage());
        tag.putDouble(TAG_GATE_VOLTAGE, core.getGateVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        boolean switchState = tag.getBoolean(TAG_SWITCH_STATE);
        boolean defaultOutput = tag.getBoolean(TAG_DEFAULT_OUTPUT);
        boolean gateState = tag.getBoolean(TAG_GATE_STATE);
        core.loadState(switchState, defaultOutput, gateState);
        if (tag.contains(TAG_A_VOLTAGE)) {
            core.setAVoltage(tag.getDouble(TAG_A_VOLTAGE));
        }
        if (tag.contains(TAG_B_VOLTAGE)) {
            core.setBVoltage(tag.getDouble(TAG_B_VOLTAGE));
        }
        if (tag.contains(TAG_GATE_VOLTAGE)) {
            core.setGateVoltage(tag.getDouble(TAG_GATE_VOLTAGE));
        }
    }
}
