package mods.eln.menu;

import mods.eln.core.ModRegistries;
import mods.eln.node.ElnNodeBlockEntity;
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
 * Container menu for the configurable DC Generator block.
 */
public class DcGeneratorMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 6;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public DcGeneratorMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public DcGeneratorMenu(int containerId, Inventory playerInventory, ElnNodeBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private DcGeneratorMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(ModRegistries.DC_GENERATOR_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public double getConfiguredVoltage() {
        return data.get(0) / 10.0;
    }

    public boolean isPowered() {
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

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModRegistries.DC_GENERATOR_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
