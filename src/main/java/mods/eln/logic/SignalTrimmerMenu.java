package mods.eln.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for {@link SignalTrimmerBlockEntity}.
 */
public class SignalTrimmerMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 1;

    private final BlockPos blockPos;
    private final double initialVoltage;
    private final ContainerData data;

    public SignalTrimmerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, buf.readBlockPos(), buf.readDouble(), new SimpleContainerData(DATA_COUNT));
    }

    public SignalTrimmerMenu(int containerId, Inventory playerInventory, SignalTrimmerBlockEntity be) {
        this(containerId, be.getBlockPos(), be.getCore().getTargetVoltage(), be.getContainerData());
    }

    private SignalTrimmerMenu(int containerId, BlockPos pos, double initialVoltage, ContainerData data) {
        super(LogicRegistries.SIGNAL_TRIMMER_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.initialVoltage = initialVoltage;
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public double getInitialVoltage() {
        return initialVoltage;
    }

    public double getVoltage() {
        return data.get(0) / 100.0;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(blockPos).getBlock() instanceof SignalTrimmerBlock
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
