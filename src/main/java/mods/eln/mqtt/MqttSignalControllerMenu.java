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
 * Container menu for {@link MqttSignalControllerBlockEntity}.
 */
public class MqttSignalControllerMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 5;

    private final BlockPos blockPos;
    private final String initialName;
    private final boolean[] initialOutputs;
    private final double[] initialTargets;
    private final ContainerData data;

    public MqttSignalControllerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, buf.readBlockPos(), buf.readUtf(48), readModes(buf), readTargets(buf),
                new SimpleContainerData(DATA_COUNT));
    }

    public MqttSignalControllerMenu(int containerId, Inventory playerInventory, MqttSignalControllerBlockEntity be) {
        this(containerId, be.getBlockPos(), be.getCore().getControllerName(),
                extractModes(be.getCore()), extractTargets(be.getCore()), be.getContainerData());
    }

    private MqttSignalControllerMenu(int containerId, BlockPos pos, String initialName,
                                     boolean[] initialOutputs, double[] initialTargets, ContainerData data) {
        super(MqttRegistries.MQTT_SIGNAL_CONTROLLER_MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockPos = pos;
        this.initialName = initialName;
        this.initialOutputs = initialOutputs;
        this.initialTargets = initialTargets;
        this.data = data;
        addDataSlots(data);
    }

    private static boolean[] readModes(FriendlyByteBuf buf) {
        boolean[] modes = new boolean[MqttSignalControllerCore.PORT_COUNT];
        for (int i = 0; i < modes.length; i++) {
            modes[i] = buf.readBoolean();
        }
        return modes;
    }

    private static double[] readTargets(FriendlyByteBuf buf) {
        double[] targets = new double[MqttSignalControllerCore.PORT_COUNT];
        for (int i = 0; i < targets.length; i++) {
            targets[i] = buf.readDouble();
        }
        return targets;
    }

    private static boolean[] extractModes(MqttSignalControllerCore core) {
        boolean[] modes = new boolean[MqttSignalControllerCore.PORT_COUNT];
        for (int i = 0; i < modes.length; i++) {
            modes[i] = core.getPortMode(i) == MqttSignalControllerCore.PortMode.OUTPUT;
        }
        return modes;
    }

    private static double[] extractTargets(MqttSignalControllerCore core) {
        double[] targets = new double[MqttSignalControllerCore.PORT_COUNT];
        for (int i = 0; i < targets.length; i++) {
            targets[i] = core.getOutputTarget(i);
        }
        return targets;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public String getInitialName() {
        return initialName;
    }

    public boolean isInitialOutput(int port) {
        return initialOutputs[port];
    }

    public double getInitialTarget(int port) {
        return initialTargets[port];
    }

    public double getMeasuredVoltage(int port) {
        return data.get(port) / 100.0;
    }

    public boolean isMqttConnected() {
        return data.get(4) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(blockPos).getBlock() instanceof MqttSignalControllerBlock
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
