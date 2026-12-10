package mods.eln.solar;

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
 * Container menu for rotating Solar Panels ({@link SolarPanelTier#SMALL_ROTATING} and
 * {@link SolarPanelTier#BIG_2X3_ROTATING}).
 * Exposes 1 Solar Tracker slot and 7 telemetry/control {@link ContainerData} slots.
 */
public class SolarPanelMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 7;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final SolarPanelTier tier;

    public SolarPanelMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(
                containerId,
                playerInventory,
                extraData.readBlockPos(),
                SolarPanelBlockEntity.createClientInventory(),
                new SimpleContainerData(DATA_COUNT),
                SolarPanelTier.values()[Math.max(0, Math.min(SolarPanelTier.values().length - 1, extraData.readVarInt()))]
        );
    }

    public SolarPanelMenu(int containerId, Inventory playerInventory, SolarPanelBlockEntity be) {
        this(
                containerId,
                playerInventory,
                be.getBlockPos(),
                be.getInventory(),
                be.getContainerData(),
                be.getTier()
        );
    }

    private SolarPanelMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            IItemHandler itemHandler,
            ContainerData data,
            SolarPanelTier tier
    ) {
        super(SolarRegistries.SOLAR_PANEL_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        this.tier = tier;

        // Solar Tracker slot (176 / 2 - 20 = 68, 35) matching 1.7.10 SolarPanelContainer
        addSlot(new SlotItemHandler(itemHandler, SolarPanelBlockEntity.SLOT_TRACKER, 68, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof SolarTrackerItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        // Hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public SolarPanelTier getTier() {
        return tier;
    }

    /**
     * @return panel tilt angle in degrees (90 = horizontal zenith).
     */
    public double getPanelAlphaDegrees() {
        return data.get(0) / 10.0;
    }

    /**
     * @return sun elevation angle in degrees (90 = noon zenith, <0 or >=180 = night).
     */
    public double getSolarAlphaDegrees() {
        return data.get(1) / 10.0;
    }

    public double getPower() {
        return data.get(2) / 10.0;
    }

    public double getVoltage() {
        return data.get(3) / 100.0;
    }

    public double getCurrent() {
        return data.get(4) / 100.0;
    }

    public boolean hasTracker() {
        return data.get(5) != 0;
    }

    public int getSkyLightPercent() {
        return data.get(6);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, SolarRegistries.SOLAR_PANEL_SMALL_ROTATING_BLOCK.get())
                || stillValid(access, player, SolarRegistries.SOLAR_PANEL_2X3_ROTATING_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == 0) {
            if (!moveItemStackTo(stack, 1, 37, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof SolarTrackerItem) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
