package mods.eln.menu;

import mods.eln.core.ModRegistries;
import mods.eln.node.FuelGeneratorBlockEntity;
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
 * Container menu for the 50V / 200V Fuel Generator.
 * Syncs fuel tank, running state, voltage, current, power, and temperature via {@link ContainerData}.
 */
public class FuelGeneratorMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 8;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public FuelGeneratorMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public FuelGeneratorMenu(int containerId, Inventory playerInventory, FuelGeneratorBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData(), be.getFuelInventory());
    }

    private FuelGeneratorMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        this(containerId, playerInventory, pos, data, resolveInventory(playerInventory, pos));
    }

    private FuelGeneratorMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            ContainerData data,
            IItemHandler fuelHandler
    ) {
        super(ModRegistries.FUEL_GENERATOR_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;

        // Fuel input slot (left panel next to tank bar)
        addSlot(new SlotItemHandler(fuelHandler, 0, 34, 36));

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
        if (be instanceof FuelGeneratorBlockEntity gen) {
            return gen.getFuelInventory();
        }
        return FuelGeneratorBlockEntity.createFuelInventory(null);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public double getTankFraction() {
        return data.get(0) / 1000.0;
    }

    public boolean isRunning() {
        return data.get(1) != 0;
    }

    public double getVoltage() {
        return data.get(2) / 10.0;
    }

    public double getCurrent() {
        return data.get(3) / 100.0;
    }

    public double getPower() {
        return data.get(4);
    }

    public double getTemperature() {
        return data.get(5) / 10.0;
    }

    public int getMaxVoltage() {
        return Math.max(1, data.get(6));
    }

    public int getNominalPower() {
        return Math.max(1, data.get(7));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModRegistries.FUEL_GENERATOR_50V_BLOCK.get())
                || stillValid(access, player, ModRegistries.FUEL_GENERATOR_200V_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == 0) {
            if (!this.moveItemStackTo(stack, 1, 37, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!this.moveItemStackTo(stack, 0, 1, false)) {
                if (index < 28) {
                    if (!this.moveItemStackTo(stack, 28, 37, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, 1, 28, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
