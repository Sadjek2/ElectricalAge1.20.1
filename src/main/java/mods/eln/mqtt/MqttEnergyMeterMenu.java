package mods.eln.mqtt;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for {@link MqttEnergyMeterBlockEntity}.
 */
public class MqttEnergyMeterMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 6;

    private final BlockPos blockPos;
    private final String initialName;
    private final boolean initialClosed;
    private final ContainerData data;

    public MqttEnergyMeterMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, buf.readBlockPos(), buf.readUtf(48), buf.readBoolean(), new SimpleContainerData(DATA_COUNT));
    }

    public MqttEnergyMeterMenu(int containerId, Inventory playerInventory, MqttEnergyMeterBlockEntity be) {
        this(containerId, be.getBlockPos(), be.getCore().getMeterName(), be.getCore().isClosed(), be.getContainerData());
    }

    private MqttEnergyMeterMenu(int containerId, BlockPos pos, String initialName, boolean initialClosed, ContainerData data) {
        super(MqttRegistries.MQTT_ENERGY_METER_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.initialName = initialName;
        this.initialClosed = initialClosed;
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public String getInitialName() {
        return initialName;
    }

    public boolean isInitialClosed() {
        return initialClosed;
    }

    public boolean isClosed() {
        return data.get(0) != 0;
    }

    public double getVoltageV() {
        return data.get(1) / 10.0;
    }

    public double getCurrentA() {
        return data.get(2) / 100.0;
    }

    public int getPowerW() {
        return data.get(3);
    }

    public double getEnergyWh() {
        return data.get(4) / 10.0;
    }

    public boolean isMqttConnected() {
        return data.get(5) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(blockPos).getBlock() instanceof MqttEnergyMeterBlock
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
