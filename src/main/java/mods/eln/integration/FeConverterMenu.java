package mods.eln.integration;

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
 * Container menu for {@link FeConverterBlockEntity}, syncing mode, FE buffer,
 * ELN port voltage/current/power, and temperature.
 */
public class FeConverterMenu extends AbstractContainerMenu {
    public static final int IDX_MODE = 0;
    public static final int IDX_FE_LO = 1;
    public static final int IDX_FE_HI = 2;
    public static final int IDX_MAX_FE_LO = 3;
    public static final int IDX_MAX_FE_HI = 4;
    public static final int IDX_VOLTAGE_LO = 5;
    public static final int IDX_VOLTAGE_HI = 6;
    public static final int IDX_POWER_LO = 7;
    public static final int IDX_POWER_HI = 8;
    public static final int IDX_TEMP_LO = 9;
    public static final int IDX_TEMP_HI = 10;
    public static final int DATA_COUNT = 11;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public FeConverterMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public FeConverterMenu(int containerId, Inventory playerInventory, FeConverterBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private FeConverterMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(IntegrationRegistries.FE_CONVERTER_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.data = data;
        addDataSlots(data);
    }

    public static int packLow(float value) {
        int bits = Float.floatToRawIntBits(Float.isFinite(value) ? value : 0.0f);
        return bits & 0xFFFF;
    }

    public static int packHigh(float value) {
        int bits = Float.floatToRawIntBits(Float.isFinite(value) ? value : 0.0f);
        return (bits >>> 16) & 0xFFFF;
    }

    private float getFloat(int lowIdx, int highIdx) {
        int low = data.get(lowIdx) & 0xFFFF;
        int high = data.get(highIdx) & 0xFFFF;
        float val = Float.intBitsToFloat(low | (high << 16));
        return Float.isFinite(val) ? val : 0.0f;
    }

    private int getInt(int lowIdx, int highIdx) {
        int low = data.get(lowIdx) & 0xFFFF;
        int high = data.get(highIdx) & 0xFFFF;
        return low | (high << 16);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public FeConverterMode getMode() {
        return FeConverterMode.fromId(data.get(IDX_MODE));
    }

    public int getStoredFe() {
        return getInt(IDX_FE_LO, IDX_FE_HI);
    }

    public int getMaxFe() {
        return Math.max(1, getInt(IDX_MAX_FE_LO, IDX_MAX_FE_HI));
    }

    public float getVoltageV() {
        return getFloat(IDX_VOLTAGE_LO, IDX_VOLTAGE_HI);
    }

    public float getPowerW() {
        return getFloat(IDX_POWER_LO, IDX_POWER_HI);
    }

    public float getTemperatureC() {
        return getFloat(IDX_TEMP_LO, IDX_TEMP_HI);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, IntegrationRegistries.FE_CONVERTER_BLOCK.get());
    }
}
