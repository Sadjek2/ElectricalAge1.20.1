package mods.eln.battery;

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
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link BatteryChargerBlock}, bridging {@link BatteryChargerCore}
 * with {@link WorldCircuitManager}, {@link MenuProvider}, 4 battery slots, and NBT persistence.
 */
public class BatteryChargerBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final int SLOT_COUNT = BatteryChargerCore.SLOT_COUNT;

    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_POWER_ON = "PowerOn";
    private static final String TAG_VOLTAGE = "ElnVoltage";

    private final BatteryChargerCore core = new BatteryChargerCore();
    private boolean syncingToInventory = false;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof PortableBatteryItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (!syncingToInventory) {
                syncSlotToCore(slot);
                setChanged();
            }
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0, 1 -> encodeFloat((float) core.getVoltage(), index);
                case 2, 3 -> encodeFloat((float) core.getCurrent(), index);
                case 4, 5 -> encodeFloat((float) core.getPower(), index);
                case 6 -> core.isPowerOn() ? 1 : 0;
                case 7, 8, 9, 10 -> encodeSlotPercent(index - 7);
                case 11, 12 -> encodeFloat((float) core.getNominalVoltage(), index - 1);
                case 13, 14 -> encodeFloat((float) core.getNominalPower(), index - 1);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Synced server -> client via ContainerData
        }

        @Override
        public int getCount() {
            return BatteryChargerMenu.DATA_COUNT;
        }
    };

    public BatteryChargerBlockEntity(BlockPos pos, BlockState state) {
        super(BatteryRegistries.BATTERY_CHARGER_BLOCK_ENTITY.get(), pos, state);
    }

    public static ItemStackHandler createClientInventory() {
        return new ItemStackHandler(SLOT_COUNT);
    }

    private static int encodeFloat(float value, int index) {
        int bits = Float.floatToRawIntBits(Float.isFinite(value) ? value : 0.0f);
        return (index % 2 == 0) ? (bits & 0xFFFF) : ((bits >>> 16) & 0xFFFF);
    }

    private int encodeSlotPercent(int slot) {
        if (!core.isSlotPresent(slot) || core.getSlotMaxEnergy(slot) <= 0.0) {
            return -1;
        }
        return (int) Math.round((core.getSlotEnergy(slot) / core.getSlotMaxEnergy(slot)) * 1000.0);
    }

    private void syncSlotToCore(int slot) {
        ItemStack stack = inventory.getStackInSlot(slot);
        if (stack.getItem() instanceof PortableBatteryItem battery) {
            core.setSlot(
                    slot,
                    true,
                    battery.getEnergy(stack),
                    battery.getMaxEnergy(stack),
                    battery.getMaxChargePower(stack)
            );
        } else {
            core.setSlot(slot, false, 0.0, 0.0, 0.0);
        }
    }

    private void syncAllSlotsToCore() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            syncSlotToCore(i);
        }
    }

    private void syncCoreEnergiesToInventory() {
        syncingToInventory = true;
        try {
            for (int i = 0; i < SLOT_COUNT; i++) {
                ItemStack stack = inventory.getStackInSlot(i);
                if (stack.getItem() instanceof PortableBatteryItem battery && core.isSlotPresent(i)) {
                    battery.setEnergy(stack, core.getSlotEnergy(i));
                }
            }
        } finally {
            syncingToInventory = false;
        }
    }

    public BatteryChargerCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public void togglePower() {
        core.togglePowerOn();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.battery_charger");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new BatteryChargerMenu(containerId, playerInventory, this);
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
        if (direction == SurfaceMountHelper.getPortDirection(getBlockState(), SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getElectricalLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        syncAllSlotsToCore();
        core.attachToSimulator(
                simulator,
                new WorldExplosion(level, worldPosition, "Battery Charger").machineExplosion()
        );
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        syncAllSlotsToCore();
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        if (core.consumeDirty()) {
            syncCoreEnergiesToInventory();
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
    public void setBlockState(BlockState newState) {
        BlockState oldState = getBlockState();
        super.setBlockState(newState);
        if (level != null && !level.isClientSide()
                && oldState != null
                && oldState.hasProperty(BatteryChargerBlock.FACING)
                && newState.hasProperty(BatteryChargerBlock.FACING)
                && oldState.getValue(BatteryChargerBlock.FACING) != newState.getValue(BatteryChargerBlock.FACING)) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_INVENTORY, inventory.serializeNBT());
        tag.putBoolean(TAG_POWER_ON, core.isPowerOn());
        tag.putDouble(TAG_VOLTAGE, core.getStoredVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INVENTORY)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INVENTORY));
        }
        if (tag.contains(TAG_POWER_ON)) {
            core.setPowerOn(tag.getBoolean(TAG_POWER_ON));
        }
        if (tag.contains(TAG_VOLTAGE)) {
            core.setStoredVoltage(tag.getDouble(TAG_VOLTAGE));
        }
        syncAllSlotsToCore();
    }
}
