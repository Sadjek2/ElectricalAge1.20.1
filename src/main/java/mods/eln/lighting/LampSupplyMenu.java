package mods.eln.lighting;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for {@link LampSupplyBlockEntity} (3 wireless lighting power channels).
 */
public class LampSupplyMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 5;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final String[] initialChannelNames = new String[LampSupplyCore.CHANNEL_COUNT];
    private final boolean[] initialChannelStates = new boolean[LampSupplyCore.CHANNEL_COUNT];

    public LampSupplyMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(
                containerId,
                playerInventory,
                buf.readBlockPos(),
                readNames(buf),
                readStates(buf),
                new SimpleContainerData(DATA_COUNT)
        );
    }

    public LampSupplyMenu(int containerId, Inventory playerInventory, LampSupplyBlockEntity be) {
        this(
                containerId,
                playerInventory,
                be.getBlockPos(),
                extractNames(be),
                extractStates(be),
                be.getContainerData()
        );
    }

    private LampSupplyMenu(
            int containerId,
            Inventory playerInventory,
            BlockPos pos,
            String[] names,
            boolean[] states,
            ContainerData data
    ) {
        super(LightingRegistries.LAMP_SUPPLY_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        System.arraycopy(names, 0, this.initialChannelNames, 0, LampSupplyCore.CHANNEL_COUNT);
        System.arraycopy(states, 0, this.initialChannelStates, 0, LampSupplyCore.CHANNEL_COUNT);
        addDataSlots(data);
    }

    private static String[] readNames(FriendlyByteBuf buf) {
        String[] arr = new String[LampSupplyCore.CHANNEL_COUNT];
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            arr[i] = buf.readUtf(48);
            // state follows immediately in buffer; read below via separate helper? Wait: interleaved!
        }
        return arr;
    }

    private static boolean[] readStates(FriendlyByteBuf buf) {
        boolean[] arr = new boolean[LampSupplyCore.CHANNEL_COUNT];
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            arr[i] = buf.readBoolean();
        }
        return arr;
    }

    private static String[] extractNames(LampSupplyBlockEntity be) {
        String[] arr = new String[LampSupplyCore.CHANNEL_COUNT];
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            arr[i] = be.getCore().getChannelName(i);
        }
        return arr;
    }

    private static boolean[] extractStates(LampSupplyBlockEntity be) {
        boolean[] arr = new boolean[LampSupplyCore.CHANNEL_COUNT];
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            arr[i] = be.getCore().isChannelEnabled(i);
        }
        return arr;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public double getVoltage() {
        return data.get(0) / 10.0;
    }

    public double getPower() {
        return data.get(1);
    }

    public boolean isChannelEnabled(int index) {
        if (index < 0 || index >= LampSupplyCore.CHANNEL_COUNT) {
            return false;
        }
        return data.get(2 + index) != 0;
    }

    public String getInitialChannelName(int index) {
        return (index >= 0 && index < LampSupplyCore.CHANNEL_COUNT) ? initialChannelNames[index] : "";
    }

    public boolean getInitialChannelState(int index) {
        return index >= 0 && index < LampSupplyCore.CHANNEL_COUNT && initialChannelStates[index];
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, LightingRegistries.LAMP_SUPPLY_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
