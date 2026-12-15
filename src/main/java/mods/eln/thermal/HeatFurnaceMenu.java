package mods.eln.thermal;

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
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Container menu for {@link HeatFurnaceBlockEntity}.
 */
public class HeatFurnaceMenu extends AbstractContainerMenu {
    private static final int PLAYER_INV_START = HeatFurnaceBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public HeatFurnaceMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, resolveBlockEntity(playerInv, extraData.readBlockPos()),
                new SimpleContainerData(HeatFurnaceBlockEntity.DATA_COUNT));
    }

    public HeatFurnaceMenu(int containerId, Inventory playerInv, HeatFurnaceBlockEntity be, ContainerData data) {
        super(ThermalRegistries.HEAT_FURNACE_MENU.get(), containerId);
        this.blockPos = be != null ? be.getBlockPos() : BlockPos.ZERO;
        this.access = be != null && be.getLevel() != null
                ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos())
                : ContainerLevelAccess.NULL;
        this.data = data;

        IItemHandler handler = be != null ? be.getInventory() : new ItemStackHandler(HeatFurnaceBlockEntity.SLOT_COUNT);

        // 4 furnace slots: Fuel, Combustion Chamber, Insulation, Regulator
        addSlot(new SlotItemHandler(handler, HeatFurnaceBlockEntity.SLOT_FUEL, 26, 22));
        addSlot(new SlotItemHandler(handler, HeatFurnaceBlockEntity.SLOT_COMBUSTION_CHAMBER, 62, 22));
        addSlot(new SlotItemHandler(handler, HeatFurnaceBlockEntity.SLOT_INSULATION, 98, 22));
        addSlot(new SlotItemHandler(handler, HeatFurnaceBlockEntity.SLOT_REGULATOR, 134, 22));

        // Player inventory (3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 108 + row * 18));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 8 + col * 18, 166));
        }

        addDataSlots(data);
    }

    private static HeatFurnaceBlockEntity resolveBlockEntity(Inventory playerInv, BlockPos pos) {
        BlockEntity be = playerInv.player.level().getBlockEntity(pos);
        return be instanceof HeatFurnaceBlockEntity furnace ? furnace : null;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public double getTemperatureAbsC() {
        return data.get(HeatFurnaceBlockEntity.DATA_TEMP_ABS_X10) / 10.0;
    }

    public int getPowerW() {
        return data.get(HeatFurnaceBlockEntity.DATA_POWER_W);
    }

    public int getNominalPowerW() {
        return data.get(HeatFurnaceBlockEntity.DATA_NOMINAL_POWER_W);
    }

    public int getGainPct() {
        return data.get(HeatFurnaceBlockEntity.DATA_GAIN_PCT);
    }

    public int getTargetTempAbsC() {
        return data.get(HeatFurnaceBlockEntity.DATA_TARGET_TEMP_ABS);
    }

    public int getFuelPct() {
        return data.get(HeatFurnaceBlockEntity.DATA_FUEL_PCT);
    }

    public boolean isTakeFuel() {
        return data.get(HeatFurnaceBlockEntity.DATA_TAKE_FUEL) != 0;
    }

    public boolean isControlExternal() {
        return data.get(HeatFurnaceBlockEntity.DATA_CONTROL_EXTERNAL) != 0;
    }

    public boolean hasRegulator() {
        return data.get(HeatFurnaceBlockEntity.DATA_HAS_REGULATOR) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ThermalRegistries.HEAT_FURNACE_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();

        if (index < PLAYER_INV_START) {
            if (!moveItemStackTo(source, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(source, 0, PLAYER_INV_START, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (source.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
