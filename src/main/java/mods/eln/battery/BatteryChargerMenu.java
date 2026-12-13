package mods.eln.battery;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

/**
 * Container menu for {@link BatteryChargerBlock}, syncing live electrical telemetry,
 * power toggle state, and 4 battery charging slots.
 */
public class BatteryChargerMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 15;

    public static final int[] SLOT_X = {116, 138, 116, 138};
    public static final int[] SLOT_Y = {20, 20, 44, 44};

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public BatteryChargerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public BatteryChargerMenu(int containerId, Inventory playerInventory, BatteryChargerBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData(), be.getInventory());
    }

    private BatteryChargerMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        this(containerId, playerInventory, pos, data, resolveInventory(playerInventory, pos));
    }

    private BatteryChargerMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            ContainerData data,
            IItemHandler handler
    ) {
        super(BatteryRegistries.BATTERY_CHARGER_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;

        for (int i = 0; i < BatteryChargerBlockEntity.SLOT_COUNT; i++) {
            addSlot(new SlotItemHandler(handler, i, SLOT_X[i], SLOT_Y[i]));
        }

        // Player inventory (3x9)
        IItemHandler playerInv = new InvWrapper(playerInventory);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new SlotItemHandler(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Player hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            addSlot(new SlotItemHandler(playerInv, col, 8 + col * 18, 142));
        }

        addDataSlots(data);
    }

    private static IItemHandler resolveInventory(Inventory playerInventory, BlockPos pos) {
        BlockEntity be = playerInventory.player.level().getBlockEntity(pos);
        if (be instanceof BatteryChargerBlockEntity charger) {
            return charger.getInventory();
        }
        return BatteryChargerBlockEntity.createClientInventory();
    }

    private double getFloat(int loIndex) {
        int lo = data.get(loIndex) & 0xFFFF;
        int hi = data.get(loIndex + 1) & 0xFFFF;
        int bits = lo | (hi << 16);
        float val = Float.intBitsToFloat(bits);
        return Float.isFinite(val) ? val : 0.0;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public double getVoltage() {
        return getFloat(0);
    }

    public double getCurrent() {
        return getFloat(2);
    }

    public double getPower() {
        return getFloat(4);
    }

    public boolean isPowerOn() {
        return data.get(6) != 0;
    }

    /**
     * Returns charge percentage in {@code [0.0, 100.0]} for {@code slot}, or {@code -1.0} if empty.
     */
    public double getSlotChargePercent(int slot) {
        if (slot < 0 || slot >= BatteryChargerBlockEntity.SLOT_COUNT) {
            return -1.0;
        }
        int raw = data.get(7 + slot);
        if (raw < 0) {
            return -1.0;
        }
        return raw / 10.0;
    }

    public double getNominalVoltage() {
        return getFloat(11);
    }

    public double getNominalPower() {
        return getFloat(13);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, BatteryRegistries.BATTERY_CHARGER_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int machineSlots = BatteryChargerBlockEntity.SLOT_COUNT;
            if (index < machineSlots) {
                if (!this.moveItemStackTo(stack, machineSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!this.moveItemStackTo(stack, 0, machineSlots, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }
}
