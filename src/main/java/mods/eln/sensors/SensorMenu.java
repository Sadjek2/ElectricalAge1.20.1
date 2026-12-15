package mods.eln.sensors;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * ContainerMenu for configurable sensors ({@code voltage_sensor}, {@code electrical_sensor},
 * {@code temperature_sensor}, {@code thermal_sensor}).
 * <p>
 * Float values are split into two 16-bit ints in {@link ContainerData} because Minecraft's
 * {@code ContainerData} network sync truncates each slot to a signed 16-bit {@code short}.
 */
public class SensorMenu extends AbstractContainerMenu {
    public static final int IDX_VARIANT = 0;
    public static final int IDX_MODE = 1;
    public static final int IDX_DIR = 2;
    public static final int IDX_LOW_LO = 3;
    public static final int IDX_LOW_HI = 4;
    public static final int IDX_HIGH_LO = 5;
    public static final int IDX_HIGH_HI = 6;
    public static final int IDX_MEASURED_LO = 7;
    public static final int IDX_MEASURED_HI = 8;
    public static final int IDX_OUTPUT_V_LO = 9;
    public static final int IDX_OUTPUT_V_HI = 10;
    public static final int DATA_COUNT = 11;

    private final BlockPos blockPos;
    private final ContainerData data;

    public SensorMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public SensorMenu(int containerId, Inventory playerInventory, SensorBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private SensorMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(SensorRegistries.SENSOR_MENU.get(), containerId);
        this.blockPos = pos;
        this.data = data;
        checkContainerDataCount(data, DATA_COUNT);
        addDataSlots(data);
    }

    public static int packLow(float value) {
        return Float.floatToRawIntBits(value) & 0xFFFF;
    }

    public static int packHigh(float value) {
        return (Float.floatToRawIntBits(value) >>> 16) & 0xFFFF;
    }

    public static float unpackFloat(int lo, int hi) {
        int bits = (lo & 0xFFFF) | ((hi & 0xFFFF) << 16);
        float val = Float.intBitsToFloat(bits);
        return Float.isFinite(val) ? val : 0.0f;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public SensorVariant getVariant() {
        int ord = data.get(IDX_VARIANT);
        SensorVariant[] values = SensorVariant.values();
        return ord >= 0 && ord < values.length ? values[ord] : SensorVariant.VOLTAGE_SENSOR;
    }

    public int getModeOrdinal() {
        return data.get(IDX_MODE);
    }

    public int getDirectionOrdinal() {
        return data.get(IDX_DIR);
    }

    public float getLowValue() {
        return unpackFloat(data.get(IDX_LOW_LO), data.get(IDX_LOW_HI));
    }

    public float getHighValue() {
        return unpackFloat(data.get(IDX_HIGH_LO), data.get(IDX_HIGH_HI));
    }

    public float getMeasuredValue() {
        return unpackFloat(data.get(IDX_MEASURED_LO), data.get(IDX_MEASURED_HI));
    }

    public float getOutputVoltage() {
        return unpackFloat(data.get(IDX_OUTPUT_V_LO), data.get(IDX_OUTPUT_V_HI));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level() == null) {
            return false;
        }
        BlockEntity be = player.level().getBlockEntity(blockPos);
        return be instanceof SensorBlockEntity
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
