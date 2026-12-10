package mods.eln.relaydiode;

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
 * Container menu for {@link ElectricalRelayBlock}, syncing switch state, NO/NC mode, and live telemetry.
 */
public class ElectricalRelayMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 6;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public ElectricalRelayMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public ElectricalRelayMenu(int containerId, Inventory playerInventory, ElectricalRelayBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private ElectricalRelayMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(RelayDiodeRegistries.ELECTRICAL_RELAY_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public boolean isSwitchClosed() {
        return data.get(0) != 0;
    }

    public boolean isDefaultClosed() {
        return data.get(1) != 0;
    }

    public double getGateVoltage() {
        return data.get(2) / 100.0;
    }

    public double getAVoltage() {
        return data.get(3) / 10.0;
    }

    public double getBVoltage() {
        return data.get(4) / 10.0;
    }

    public double getCurrent() {
        return data.get(5) / 100.0;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, RelayDiodeRegistries.ELECTRICAL_RELAY_BLOCK.get())
                || stillValid(access, player, RelayDiodeRegistries.ELECTRICAL_RELAY_SIGNAL_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
