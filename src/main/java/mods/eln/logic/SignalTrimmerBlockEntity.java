package mods.eln.logic;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link SignalTrimmerBlock}, driving a configurable {@code 0..5 V} signal.
 */
public class SignalTrimmerBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_TARGET_VOLTAGE = "TargetVoltage";

    private final SignalTrimmerCore core = new SignalTrimmerCore();
    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) {
                return (int) Math.round(core.getTargetVoltage() * 100.0);
            }
            return 0;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return SignalTrimmerMenu.DATA_COUNT;
        }
    };

    public SignalTrimmerBlockEntity(BlockPos pos, BlockState state) {
        super(LogicRegistries.SIGNAL_TRIMMER_BLOCK_ENTITY.get(), pos, state);
    }

    public SignalTrimmerCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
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
        return direction == SurfaceMountHelper.getPortDirection(getBlockState(), SurfaceMountHelper.LocalDir.FORWARD);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getOutputLoad() : null;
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
    }

    public String describe() {
        return "SignalTrimmer@" + worldPosition.toShortString();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.signal_trimmer");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SignalTrimmerMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_TARGET_VOLTAGE, core.getTargetVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TARGET_VOLTAGE)) {
            core.setTargetVoltage(tag.getDouble(TAG_TARGET_VOLTAGE));
        }
    }
}
