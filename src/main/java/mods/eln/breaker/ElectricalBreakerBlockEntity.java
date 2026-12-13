package mods.eln.breaker;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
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
 * BlockEntity for {@link ElectricalBreakerBlock}, bridging {@link ElectricalBreakerCore}
 * with {@link WorldCircuitManager}, {@link MenuProvider}, sound effects, and NBT persistence.
 */
public class ElectricalBreakerBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private final ElectricalBreakerCore core;
    private final ContainerData containerData;

    public ElectricalBreakerBlockEntity(BlockPos pos, BlockState state) {
        super(BreakerRegistries.ELECTRICAL_BREAKER_BLOCK_ENTITY.get(), pos, state);
        this.core = new ElectricalBreakerCore();
        this.core.setOnSwitchStateChanged(this::onSwitchStateChanged);
        this.containerData = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> core.isSwitchState() ? 1 : 0;
                    case 1 -> clampShort(core.getVoltageMin() * 10.0);
                    case 2 -> clampShort(core.getVoltageMax() * 10.0);
                    case 3 -> clampShort(core.getAVoltage() * 10.0);
                    case 4 -> clampShort(core.getBVoltage() * 10.0);
                    case 5 -> clampShort(core.getCurrent() * 100.0);
                    case 6 -> clampShort(core.getThermalAccumulator() * 10.0);
                    case 7 -> clampShort(core.getThermalTripThreshold() * 10.0);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Synced server -> client via ContainerData
            }

            @Override
            public int getCount() {
                return ElectricalBreakerMenu.DATA_COUNT;
            }
        };
    }

    private static int clampShort(double value) {
        if (!Double.isFinite(value)) {
            return 0;
        }
        return (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value)));
    }

    public ElectricalBreakerCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public void toggleSwitch() {
        core.toggleSwitch();
        setChanged();
    }

    public void setVoltageMin(double voltageMin) {
        core.setVoltageMin(voltageMin);
        setChanged();
    }

    public void setVoltageMax(double voltageMax) {
        core.setVoltageMax(voltageMax);
        setChanged();
    }

    private void onSwitchStateChanged() {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(ElectricalBreakerBlock.CLOSED)
                && state.getValue(ElectricalBreakerBlock.CLOSED) != core.isSwitchState()) {
            level.setBlock(worldPosition, state.setValue(ElectricalBreakerBlock.CLOSED, core.isSwitchState()), Block.UPDATE_ALL);
        }
        level.playSound(
                null,
                worldPosition,
                SoundEvents.LEVER_CLICK,
                SoundSource.BLOCKS,
                0.3f,
                core.isSwitchState() ? 1.2f : 0.9f
        );
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.electrical_breaker");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectricalBreakerMenu(containerId, playerInventory, this);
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
                || direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getALoad();
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK)) {
            return core.getBLoad();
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
                && oldState.hasProperty(ElectricalBreakerBlock.FACING)
                && newState.hasProperty(ElectricalBreakerBlock.FACING)
                && oldState.getValue(ElectricalBreakerBlock.FACING) != newState.getValue(ElectricalBreakerBlock.FACING)) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        core.saveNbt(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        core.loadNbt(tag);
    }
}
