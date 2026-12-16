package mods.eln.capacitor;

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
 * Container menu for {@link PowerCapacitorBlock}, syncing 6 float telemetry channels (12 shorts)
 * and 2 configuration slots (Redstone for capacitance, Dielectric for nominal voltage).
 */
public class PowerCapacitorMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 12;

    public static final int REDSTONE_SLOT_X = 132;
    public static final int REDSTONE_SLOT_Y = 18;
    public static final int DIELECTRIC_SLOT_X = 152;
    public static final int DIELECTRIC_SLOT_Y = 18;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public PowerCapacitorMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public PowerCapacitorMenu(int containerId, Inventory playerInventory, PowerCapacitorBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData(), be.getInventory());
    }

    private PowerCapacitorMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        this(containerId, playerInventory, pos, data, resolveInventory(playerInventory, pos));
    }

    private PowerCapacitorMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            ContainerData data,
            IItemHandler handler
    ) {
        super(CapacitorRegistries.POWER_CAPACITOR_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;

        // 0: Redstone, 1: Dielectric
        addSlot(new SlotItemHandler(handler, PowerCapacitorBlockEntity.SLOT_REDSTONE, REDSTONE_SLOT_X, REDSTONE_SLOT_Y));
        addSlot(new SlotItemHandler(handler, PowerCapacitorBlockEntity.SLOT_DIELECTRIC, DIELECTRIC_SLOT_X, DIELECTRIC_SLOT_Y));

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
        if (be instanceof PowerCapacitorBlockEntity capacitor) {
            return capacitor.getInventory();
        }
        return PowerCapacitorBlockEntity.createClientInventory();
    }

    private double getFloat(int pairIndex) {
        int lo = data.get(pairIndex * 2) & 0xFFFF;
        int hi = data.get(pairIndex * 2 + 1) & 0xFFFF;
        int bits = lo | (hi << 16);
        float val = Float.intBitsToFloat(bits);
        return Float.isFinite(val) ? val : 0.0;
    }

    public double getCapacitance() {
        return getFloat(0);
    }

    public double getNominalVoltage() {
        return getFloat(1);
    }

    public double getVoltage() {
        return getFloat(2);
    }

    public double getCurrent() {
        return getFloat(3);
    }

    public double getPower() {
        return getVoltage() * getCurrent();
    }

    public double getEnergy() {
        return getFloat(4);
    }

    public double getMaxEnergy() {
        return getFloat(5);
    }

    public double getChargePercent() {
        double nom = getNominalVoltage();
        if (nom <= 0.0) {
            return 0.0;
        }
        return Math.min(100.0, Math.abs(getVoltage()) / nom * 100.0);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, CapacitorRegistries.POWER_CAPACITOR_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int machineSlots = PowerCapacitorBlockEntity.SLOT_COUNT;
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
