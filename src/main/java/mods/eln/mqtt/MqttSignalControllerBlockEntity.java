package mods.eln.mqtt;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.core.ElnConfig;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link MqttSignalControllerBlock}.
 */
public class MqttSignalControllerBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_NAME = "ControllerName";
    private static final String TAG_MODE_PREFIX = "PortMode";
    private static final String TAG_OUT_PREFIX = "PortOut";

    private final MqttSignalControllerCore core = new MqttSignalControllerCore();
    private final String listenerId;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            if (index >= 0 && index < 4) {
                return (int) Math.round(core.getMeasuredVoltage(index) * 100.0);
            }
            if (index == 4) {
                return MqttClientService.isConnected() ? 1 : 0;
            }
            return 0;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return MqttSignalControllerMenu.DATA_COUNT;
        }
    };

    public MqttSignalControllerBlockEntity(BlockPos pos, BlockState state) {
        super(MqttRegistries.MQTT_SIGNAL_CONTROLLER_BLOCK_ENTITY.get(), pos, state);
        this.listenerId = "signal_" + pos.asLong();
    }

    public MqttSignalControllerCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.register(level, this);
            MqttClientService.registerListener(listenerId, (topic, payload) -> {
                String prefix = MqttClientService.getTopicPrefix() + "/" + core.getPortCommandTopicPrefix();
                if (topic.startsWith(prefix) && level != null && level.getServer() != null) {
                    try {
                        int port = Integer.parseInt(topic.substring(prefix.length()));
                        level.getServer().execute(() -> {
                            core.handlePortCommand(port, payload);
                            setChanged();
                        });
                    } catch (NumberFormatException ignored) {
                    }
                }
            });
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            MqttClientService.unregisterListener(listenerId);
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            MqttClientService.unregisterListener(listenerId);
            WorldCircuitManager.unregister(level, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    public BlockPos getNodePos() {
        return getBlockPos();
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        return getElectricalLoadForDirection(direction) != null;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getPortLoad(0);
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT)) {
            return core.getPortLoad(1);
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK)) {
            return core.getPortLoad(2);
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT)) {
            return core.getPortLoad(3);
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        if (level == null || level.isClientSide()) {
            return;
        }
        core.step();
        if (core.shouldPublish(dtSeconds, ElnConfig.getMqttPublishIntervalSeconds())) {
            MqttClientService.publish(core.getTelemetryTopic(), core.buildTelemetryJson(), false);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.mqtt_signal_controller");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MqttSignalControllerMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(TAG_NAME, core.getControllerName());
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            tag.putBoolean(TAG_MODE_PREFIX + i, core.getPortMode(i) == MqttSignalControllerCore.PortMode.OUTPUT);
            tag.putDouble(TAG_OUT_PREFIX + i, core.getOutputTarget(i));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_NAME)) {
            core.setControllerName(tag.getString(TAG_NAME));
        }
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            if (tag.contains(TAG_MODE_PREFIX + i)) {
                core.setPortMode(i, tag.getBoolean(TAG_MODE_PREFIX + i)
                        ? MqttSignalControllerCore.PortMode.OUTPUT
                        : MqttSignalControllerCore.PortMode.INPUT);
            }
            if (tag.contains(TAG_OUT_PREFIX + i)) {
                core.setOutputTarget(i, tag.getDouble(TAG_OUT_PREFIX + i));
            }
        }
    }
}
