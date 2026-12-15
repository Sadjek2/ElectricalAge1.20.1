package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * ContainerMenu for {@link RollingShaftMachineBlockEntity} (1 input slot, 1 output slot,
 * plus player inventory).
 */
public class RollingShaftMachineMenu extends AbstractContainerMenu {
    public static final int IDX_PROGRESS_PCT = 0;
    public static final int IDX_RADS_TENTHS = 1;
    public static final int IDX_POWER_W = 2;
    public static final int DATA_COUNT = 3;

    private final BlockPos blockPos;
    private final ContainerData data;

    public RollingShaftMachineMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(),
                new ItemStackHandler(RollingShaftMachineBlockEntity.SLOT_COUNT),
                new SimpleContainerData(DATA_COUNT));
    }

    public RollingShaftMachineMenu(int containerId, Inventory playerInventory, RollingShaftMachineBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getInventory(), be.getContainerData());
    }

    private RollingShaftMachineMenu(int containerId, Inventory playerInventory, BlockPos pos,
                                    IItemHandler machineInv, ContainerData data) {
        super(MechanicalRegistries.ROLLING_SHAFT_MACHINE_MENU.get(), containerId);
        this.blockPos = pos;
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);

        addSlot(new SlotItemHandler(machineInv, RollingShaftMachineBlockEntity.SLOT_INPUT, 56, 35));
        addSlot(new SlotItemHandler(machineInv, RollingShaftMachineBlockEntity.SLOT_OUTPUT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    public int getProgressPercent() {
        return Math.max(0, Math.min(100, data.get(IDX_PROGRESS_PCT)));
    }

    public double getRads() {
        return data.get(IDX_RADS_TENTHS) / 10.0;
    }

    public int getPowerW() {
        return data.get(IDX_POWER_W);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < RollingShaftMachineBlockEntity.SLOT_COUNT) {
            if (!moveItemStackTo(stack, RollingShaftMachineBlockEntity.SLOT_COUNT, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, RollingShaftMachineBlockEntity.SLOT_INPUT, RollingShaftMachineBlockEntity.SLOT_INPUT + 1, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = player.level().getBlockEntity(blockPos);
        if (be == null || be.isRemoved()) {
            return false;
        }
        return player.distanceToSqr(
                blockPos.getX() + 0.5,
                blockPos.getY() + 0.5,
                blockPos.getZ() + 0.5
        ) <= 64.0;
    }
}
