package mods.eln.furnace;

import mods.eln.sim.PhysicalConstant;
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
 * Container menu for the Electrical Furnace (5 machine slots + player inventory/hotbar).
 */
public class ElectricalFurnaceMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 10;

    public static final int INPUT_SLOT_X = 12;
    public static final int INPUT_SLOT_Y = 54;
    public static final int OUTPUT_SLOT_X = 72;
    public static final int OUTPUT_SLOT_Y = 54;
    public static final int HEATER_SLOT_X = 62;
    public static final int HEATER_SLOT_Y = 28;
    public static final int REGULATOR_SLOT_X = 82;
    public static final int REGULATOR_SLOT_Y = 28;
    public static final int INSULATION_SLOT_X = 102;
    public static final int INSULATION_SLOT_Y = 28;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public ElectricalFurnaceMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public ElectricalFurnaceMenu(int containerId, Inventory playerInventory, ElectricalFurnaceBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData(), be.getInventory());
    }

    private ElectricalFurnaceMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        this(containerId, playerInventory, pos, data, resolveInventory(playerInventory, pos));
    }

    private ElectricalFurnaceMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            ContainerData data,
            IItemHandler handler
    ) {
        super(FurnaceRegistries.ELECTRICAL_FURNACE_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;

        // 0: Input, 1: Output, 2: Heating Element, 3: Thermal Insulation, 4: Regulator
        addSlot(new SlotItemHandler(handler, ElectricalFurnaceBlockEntity.SLOT_INPUT, INPUT_SLOT_X, INPUT_SLOT_Y));
        addSlot(new SlotItemHandler(handler, ElectricalFurnaceBlockEntity.SLOT_OUTPUT, OUTPUT_SLOT_X, OUTPUT_SLOT_Y));
        addSlot(new SlotItemHandler(handler, ElectricalFurnaceBlockEntity.SLOT_HEATING_ELEMENT, HEATER_SLOT_X, HEATER_SLOT_Y));
        addSlot(new SlotItemHandler(handler, ElectricalFurnaceBlockEntity.SLOT_THERMAL_INSULATION, INSULATION_SLOT_X, INSULATION_SLOT_Y));
        addSlot(new SlotItemHandler(handler, ElectricalFurnaceBlockEntity.SLOT_REGULATOR, REGULATOR_SLOT_X, REGULATOR_SLOT_Y));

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
        if (be instanceof ElectricalFurnaceBlockEntity furnace) {
            return furnace.getInventory();
        }
        return ElectricalFurnaceBlockEntity.createClientInventory();
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public boolean isPowerOn() {
        return data.get(0) != 0;
    }

    public boolean isHeating() {
        return data.get(1) != 0;
    }

    public boolean isAutoShutDown() {
        return data.get(2) != 0;
    }

    public double getTargetTemperatureRel() {
        return data.get(3);
    }

    public double getTargetTemperatureAbs() {
        return data.get(3) + PhysicalConstant.ambientTemperatureCelsius;
    }

    public double getTemperatureRel() {
        return data.get(4) / 10.0;
    }

    public double getTemperatureAbs() {
        return getTemperatureRel() + PhysicalConstant.ambientTemperatureCelsius;
    }

    public double getHeaterPower() {
        return data.get(5);
    }

    public double getVoltage() {
        return data.get(6);
    }

    public double getSmeltProgress() {
        return data.get(7) / 1000.0;
    }

    public int getNominalVoltage() {
        return Math.max(1, data.get(8));
    }

    public boolean hasHeatingElement() {
        return data.get(9) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, FurnaceRegistries.ELECTRICAL_FURNACE_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        int machineSlots = ElectricalFurnaceBlockEntity.SLOT_COUNT;
        if (index < machineSlots) {
            if (!this.moveItemStackTo(stack, machineSlots, machineSlots + 36, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (stack.getItem() instanceof HeatingElementItem) {
                if (!this.moveItemStackTo(stack, ElectricalFurnaceBlockEntity.SLOT_HEATING_ELEMENT,
                        ElectricalFurnaceBlockEntity.SLOT_HEATING_ELEMENT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof ThermalInsulationItem) {
                if (!this.moveItemStackTo(stack, ElectricalFurnaceBlockEntity.SLOT_THERMAL_INSULATION,
                        ElectricalFurnaceBlockEntity.SLOT_THERMAL_INSULATION + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof RegulatorItem) {
                if (!this.moveItemStackTo(stack, ElectricalFurnaceBlockEntity.SLOT_REGULATOR,
                        ElectricalFurnaceBlockEntity.SLOT_REGULATOR + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, ElectricalFurnaceBlockEntity.SLOT_INPUT,
                    ElectricalFurnaceBlockEntity.SLOT_INPUT + 1, false)) {
                if (index < machineSlots + 27) {
                    if (!this.moveItemStackTo(stack, machineSlots + 27, machineSlots + 36, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, machineSlots, machineSlots + 27, false)) {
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
