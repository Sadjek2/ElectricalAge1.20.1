package mods.eln.machines;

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
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Container menu for all {@link ElectricalMachineBlock} variants:
 * 1 input slot, 4 output slots, 1 booster slot (max 5), and standard player inventory.
 */
public class ElectricalMachineMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 6;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public ElectricalMachineMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(
                containerId,
                playerInventory,
                extraData.readBlockPos(),
                new ItemStackHandler(ElectricalMachineBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(DATA_COUNT)
        );
    }

    public ElectricalMachineMenu(int containerId, Inventory playerInventory, ElectricalMachineBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getInventory(), be.getContainerData());
    }

    private ElectricalMachineMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            IItemHandler machineInv,
            ContainerData data
    ) {
        super(MachineRegistries.ELECTRICAL_MACHINE_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;

        // 0: Input
        this.addSlot(new SlotItemHandler(machineInv, ElectricalMachineBlockEntity.SLOT_INPUT, 44, 34));
        // 1..4: Outputs (2x2 grid)
        this.addSlot(new SlotItemHandler(machineInv, 1, 112, 25));
        this.addSlot(new SlotItemHandler(machineInv, 2, 130, 25));
        this.addSlot(new SlotItemHandler(machineInv, 3, 112, 43));
        this.addSlot(new SlotItemHandler(machineInv, 4, 130, 43));
        // 5: Booster
        this.addSlot(new SlotItemHandler(machineInv, ElectricalMachineBlockEntity.SLOT_BOOSTER, 16, 34));

        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        // Hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public MachineVariant getVariant() {
        int ordinal = data.get(0);
        MachineVariant[] values = MachineVariant.values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : MachineVariant.MACERATOR_50V;
    }

    public double getProgress() {
        return Math.max(0.0, Math.min(1.0, data.get(1) / 1000.0));
    }

    public double getVoltage() {
        return data.get(2) / 10.0;
    }

    public int getPowerW() {
        return data.get(3);
    }

    public boolean isProcessing() {
        return data.get(4) != 0;
    }

    public int getBoosterCount() {
        return data.get(5);
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, pos) ->
                level.getBlockState(pos).getBlock() instanceof ElectricalMachineBlock
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                true
        );
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        int machineSlots = ElectricalMachineBlockEntity.TOTAL_SLOTS;
        if (index < machineSlots) {
            if (!this.moveItemStackTo(stack, machineSlots, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (stack.getItem() instanceof MachineBoosterItem) {
                if (!this.moveItemStackTo(stack, ElectricalMachineBlockEntity.SLOT_BOOSTER,
                        ElectricalMachineBlockEntity.SLOT_BOOSTER + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, ElectricalMachineBlockEntity.SLOT_INPUT,
                    ElectricalMachineBlockEntity.SLOT_INPUT + 1, false)) {
                return ItemStack.EMPTY;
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
