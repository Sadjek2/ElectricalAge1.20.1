package mods.eln.lighting;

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
 * Container menu for {@link LampSocketBlockEntity}.
 */
public class LampSocketMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 5;
    public static final int BULB_SLOT_X = 26;
    public static final int BULB_SLOT_Y = 20;
    public static final int CABLE_SLOT_X = 26;
    public static final int CABLE_SLOT_Y = 44;

    private final BlockPos blockPos;
    private final LampSocketVariant variant;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private boolean initialWireless;
    private String initialChannel;

    public LampSocketMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(
                containerId,
                playerInventory,
                buf.readBlockPos(),
                buf.readEnum(LampSocketVariant.class),
                buf.readBoolean(),
                buf.readUtf(48),
                new SimpleContainerData(DATA_COUNT)
        );
    }

    public LampSocketMenu(int containerId, Inventory playerInventory, LampSocketBlockEntity be) {
        this(
                containerId,
                playerInventory,
                be.getBlockPos(),
                be.getVariant(),
                be.getCore().isPoweredByLampSupply(),
                be.getCore().getChannelName(),
                be.getContainerData(),
                be.getBulbInventory()
        );
    }

    private LampSocketMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            LampSocketVariant variant,
            boolean wireless,
            String channel,
            ContainerData data
    ) {
        this(containerId, playerInventory, pos, variant, wireless, channel, data,
                resolveInventory(playerInventory, pos, variant));
    }

    private LampSocketMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            LampSocketVariant variant,
            boolean wireless,
            String channel,
            ContainerData data,
            IItemHandler bulbHandler
    ) {
        super(LightingRegistries.LAMP_SOCKET_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.variant = variant;
        this.initialWireless = wireless;
        this.initialChannel = channel;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;

        addSlot(new SlotItemHandler(bulbHandler, LampSocketBlockEntity.SLOT_BULB, BULB_SLOT_X, BULB_SLOT_Y));
        addSlot(new SlotItemHandler(bulbHandler, LampSocketBlockEntity.SLOT_CABLE, CABLE_SLOT_X, CABLE_SLOT_Y));

        IItemHandler playerInv = new InvWrapper(playerInventory);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new SlotItemHandler(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new SlotItemHandler(playerInv, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    private static IItemHandler resolveInventory(Inventory playerInventory, BlockPos pos, LampSocketVariant variant) {
        BlockEntity be = playerInventory.player.level().getBlockEntity(pos);
        if (be instanceof LampSocketBlockEntity socket) {
            return socket.getBulbInventory();
        }
        return LampSocketBlockEntity.createBulbInventory(variant, null);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public LampSocketVariant getVariant() {
        return variant;
    }

    public boolean isInitialWireless() {
        return initialWireless;
    }

    public String getInitialChannel() {
        return initialChannel;
    }

    public int getLightLevel() {
        return data.get(0);
    }

    public boolean isWireless() {
        return data.get(1) != 0;
    }

    public double getVoltage() {
        return data.get(2) / 10.0;
    }

    public double getBulbLifePercent() {
        return data.get(3) / 10.0;
    }

    public boolean hasCable() {
        return data.get(4) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(blockPos).getBlock() instanceof LampSocketBlock
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int containerSlots = LampSocketBlockEntity.INVENTORY_SIZE;
        int playerInvEnd = containerSlots + 36;
        int hotbarStart = containerSlots + 27;
        if (index < containerSlots) {
            if (!this.moveItemStackTo(stack, containerSlots, playerInvEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, 0, containerSlots, false)) {
            if (index < hotbarStart) {
                if (!this.moveItemStackTo(stack, hotbarStart, playerInvEnd, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, containerSlots, hotbarStart, false)) {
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
