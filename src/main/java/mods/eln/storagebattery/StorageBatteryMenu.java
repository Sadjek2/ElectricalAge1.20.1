package mods.eln.storagebattery;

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
 * Container menu for {@link StorageBatteryBlock}, syncing state of charge, voltage,
 * current, temperature, life, and stored energy.
 */
public class StorageBatteryMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 15;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public StorageBatteryMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public StorageBatteryMenu(int containerId, Inventory playerInventory, StorageBatteryBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private StorageBatteryMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(StorageBatteryRegistries.STORAGE_BATTERY_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        addDataSlots(data);
    }

    private float getFloat(int pairIndex) {
        int base = 1 + pairIndex * 2;
        int low = data.get(base) & 0xFFFF;
        int high = data.get(base + 1) & 0xFFFF;
        float val = Float.intBitsToFloat(low | (high << 16));
        return Float.isFinite(val) ? val : 0.0f;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public StorageBatteryTier getTier() {
        int ordinal = data.get(0);
        StorageBatteryTier[] tiers = StorageBatteryTier.values();
        if (ordinal < 0 || ordinal >= tiers.length) {
            return StorageBatteryTier.LV_50V;
        }
        return tiers[ordinal];
    }

    public double getCharge() {
        return getFloat(0);
    }

    public double getTerminalVoltage() {
        return getFloat(1);
    }

    public double getCurrent() {
        return getFloat(2);
    }

    public double getTemperatureCelsius() {
        return getFloat(3);
    }

    public double getLife() {
        return getFloat(4);
    }

    public double getStoredEnergyJ() {
        return getFloat(5);
    }

    public double getMaxEnergyJ() {
        return getFloat(6);
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, pos) ->
                level.getBlockState(pos).getBlock() instanceof StorageBatteryBlock
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                true
        );
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
