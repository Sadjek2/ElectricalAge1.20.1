package mods.eln.transformer;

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
 * Container menu for {@link TransformerBlock}, syncing ratio preset and live electrical/thermal telemetry.
 */
public class TransformerMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 6;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public TransformerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public TransformerMenu(int containerId, Inventory playerInventory, TransformerBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private TransformerMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(TransformerRegistries.VOLTAGE_TRANSFORMER_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public TransformerCore.RatioPreset getRatioPreset() {
        int ordinal = data.get(0);
        TransformerCore.RatioPreset[] presets = TransformerCore.RatioPreset.values();
        if (ordinal < 0 || ordinal >= presets.length) {
            return TransformerCore.RatioPreset.STEP_DOWN_4_1;
        }
        return presets[ordinal];
    }

    public double getPrimaryVoltage() {
        return data.get(1) / 10.0;
    }

    public double getSecondaryVoltage() {
        return data.get(2) / 10.0;
    }

    public double getPrimaryCurrent() {
        return data.get(3) / 100.0;
    }

    public double getSecondaryCurrent() {
        return data.get(4) / 100.0;
    }

    public double getTemperatureCelsius() {
        return data.get(5) / 10.0;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, TransformerRegistries.VOLTAGE_TRANSFORMER_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
