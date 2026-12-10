package mods.eln.capacitor;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link PowerCapacitorBlock}, bridging {@link PowerCapacitorCore}
 * with {@link WorldCircuitManager}, {@link MenuProvider}, inventory slots, and NBT persistence.
 */
public class PowerCapacitorBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final int SLOT_REDSTONE = 0;
    public static final int SLOT_DIELECTRIC = 1;
    public static final int SLOT_COUNT = 2;

    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_POS_VOLTAGE = "ElnPosVoltage";
    private static final String TAG_NEG_VOLTAGE = "ElnNegVoltage";
    private static final String TAG_PUNK_E_LEFT = "ElnPunkELeft";

    private final PowerCapacitorCore core = new PowerCapacitorCore();
    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_REDSTONE -> stack.is(Items.REDSTONE);
                case SLOT_DIELECTRIC -> stack.getItem() instanceof DielectricItem;
                default -> false;
            };
        }

        @Override
        protected void onContentsChanged(int slot) {
            syncCoreConfiguration();
            setChanged();
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            int pair = index / 2;
            float value = switch (pair) {
                case 0 -> (float) core.getCapacitance();
                case 1 -> (float) core.getNominalVoltage();
                case 2 -> (float) core.getVoltage();
                case 3 -> (float) core.getCurrent();
                case 4 -> (float) core.getEnergy();
                case 5 -> (float) core.getMaxEnergy();
                default -> 0.0f;
            };
            int bits = Float.floatToRawIntBits(Float.isFinite(value) ? value : 0.0f);
            return (index % 2 == 0) ? (bits & 0xFFFF) : ((bits >>> 16) & 0xFFFF);
        }

        @Override
        public void set(int index, int value) {
            // Synced server -> client via ContainerData
        }

        @Override
        public int getCount() {
            return PowerCapacitorMenu.DATA_COUNT;
        }
    };

    public PowerCapacitorBlockEntity(BlockPos pos, BlockState state) {
        super(CapacitorRegistries.POWER_CAPACITOR_BLOCK_ENTITY.get(), pos, state);
    }

    public static ItemStackHandler createClientInventory() {
        return new ItemStackHandler(SLOT_COUNT);
    }

    public PowerCapacitorCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    private void syncCoreConfiguration() {
        int redstoneCount = inventory.getStackInSlot(SLOT_REDSTONE).getCount();
        int dielectricCount = inventory.getStackInSlot(SLOT_DIELECTRIC).getCount();
        core.updateConfiguration(redstoneCount, dielectricCount);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.power_capacitor");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new PowerCapacitorMenu(containerId, playerInventory, this);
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
        Direction facing = getBlockState().getValue(PowerCapacitorBlock.FACING);
        return direction == facing || direction == facing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        Direction facing = getBlockState().getValue(PowerCapacitorBlock.FACING);
        if (direction == facing) {
            return core.getPositiveLoad();
        }
        if (direction == facing.getOpposite()) {
            return core.getNegativeLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        syncCoreConfiguration();
        core.attachToSimulator(
                simulator,
                new WorldExplosion(level, worldPosition, "Power Capacitor").machineExplosion()
        );
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        core.preSimulatorStep(dtSeconds);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        core.postSimulatorStep(dtSeconds);
        setChanged();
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
        tag.put(TAG_INVENTORY, inventory.serializeNBT());
        tag.putDouble(TAG_POS_VOLTAGE, core.getPositiveVoltage());
        tag.putDouble(TAG_NEG_VOLTAGE, core.getNegativeVoltage());
        tag.putDouble(TAG_PUNK_E_LEFT, core.getPunkELeft());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INVENTORY)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INVENTORY));
        }
        core.setStoredState(
                tag.getDouble(TAG_POS_VOLTAGE),
                tag.getDouble(TAG_NEG_VOLTAGE),
                tag.getDouble(TAG_PUNK_E_LEFT)
        );
        syncCoreConfiguration();
    }
}
