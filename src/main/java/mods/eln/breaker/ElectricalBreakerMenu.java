package mods.eln.breaker;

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
 * Container menu for {@link ElectricalBreakerBlock}, syncing switch state,
 * min/max voltage thresholds, thermal accumulator, and live telemetry.
 */
public class ElectricalBreakerMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 8;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public ElectricalBreakerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public ElectricalBreakerMenu(int containerId, Inventory playerInventory, ElectricalBreakerBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private ElectricalBreakerMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(BreakerRegistries.ELECTRICAL_BREAKER_MENU.get(), containerId);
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

    public double getVoltageMin() {
        return data.get(1) / 10.0;
    }

    public double getVoltageMax() {
        return data.get(2) / 10.0;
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

    public double getThermalAccumulator() {
        return data.get(6) / 10.0;
    }

    public double getThermalTripThreshold() {
        return data.get(7) / 10.0;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, BreakerRegistries.ELECTRICAL_BREAKER_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
