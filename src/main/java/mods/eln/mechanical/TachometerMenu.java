package mods.eln.mechanical;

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
 * ContainerMenu for {@link TachometerBlockEntity} synchronizing {@code minRads}, {@code maxRads},
 * current shaft speed, and output voltage.
 */
public class TachometerMenu extends AbstractContainerMenu {
    public static final int IDX_MIN_LO = 0;
    public static final int IDX_MIN_HI = 1;
    public static final int IDX_MAX_LO = 2;
    public static final int IDX_MAX_HI = 3;
    public static final int IDX_RADS_LO = 4;
    public static final int IDX_RADS_HI = 5;
    public static final int IDX_VOLT_LO = 6;
    public static final int IDX_VOLT_HI = 7;
    public static final int DATA_COUNT = 8;

    private final BlockPos blockPos;
    private final ContainerData data;

    public TachometerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(), new SimpleContainerData(DATA_COUNT));
    }

    public TachometerMenu(int containerId, Inventory playerInventory, TachometerBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData());
    }

    private TachometerMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data) {
        super(MechanicalRegistries.TACHOMETER_MENU.get(), containerId);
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

    public float getMinRads() {
        return unpackFloat(data.get(IDX_MIN_LO), data.get(IDX_MIN_HI));
    }

    public float getMaxRads() {
        return unpackFloat(data.get(IDX_MAX_LO), data.get(IDX_MAX_HI));
    }

    public float getRads() {
        return unpackFloat(data.get(IDX_RADS_LO), data.get(IDX_RADS_HI));
    }

    public float getOutputVoltage() {
        return unpackFloat(data.get(IDX_VOLT_LO), data.get(IDX_VOLT_HI));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = player.level().getBlockEntity(blockPos);
        if (be == null || be.isRemoved()) {
            return false;
        }
        return player.distanceToSqr(
                blockPos.getX() + 0.5,
                blockPos.getY() + 0.5,
                blockPos.getZ() + 0.5
        ) <= 64.0;
    }
}
