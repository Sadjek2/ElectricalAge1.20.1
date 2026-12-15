package mods.eln.mqtt;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.core.ElnConfig;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link MqttEnergyMeterBlock}.
 */
public class MqttEnergyMeterBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider, IDestructible {
    private static final String TAG_METER_NAME = "MeterName";
    private static final String TAG_CLOSED = "Closed";
    private static final String TAG_ENERGY_WH = "EnergyWh";

    private final MqttEnergyMeterCore core = new MqttEnergyMeterCore();
    private final String listenerId;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> core.isClosed() ? 1 : 0;
                case 1 -> (int) Math.round(core.getVoltageV() * 10.0);
                case 2 -> (int) Math.round(core.getCurrentA() * 100.0);
                case 3 -> (int) Math.round(core.getPowerW());
                case 4 -> (int) Math.round(core.getEnergyWh() * 10.0);
                case 5 -> MqttClientService.isConnected() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return MqttEnergyMeterMenu.DATA_COUNT;
        }
    };

    public MqttEnergyMeterBlockEntity(BlockPos pos, BlockState state) {
        super(MqttRegistries.MQTT_ENERGY_METER_BLOCK_ENTITY.get(), pos, state);
        this.core.setDestructible(this);
        this.listenerId = "meter_" + pos.asLong();
    }

    public MqttEnergyMeterCore getCore() {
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
                String expected = MqttClientService.getTopicPrefix() + "/" + core.getCommandTopic();
                if (expected.equals(topic) && level != null && level.getServer() != null) {
                    level.getServer().execute(() -> {
                        core.handleCommand(payload);
                        setChanged();
                    });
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
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        Direction back = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
        if (direction == back) {
            return core.getALoad();
        }
        if (direction == forward) {
            return core.getBLoad();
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
        core.step(dtSeconds);
        if (core.shouldPublish(dtSeconds, ElnConfig.getMqttPublishIntervalSeconds())) {
            MqttClientService.publish(core.getTelemetryTopic(), core.buildTelemetryJson(), false);
        }
    }

    @Override
    public void destruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                1.5f, Level.ExplosionInteraction.BLOCK);
        level.removeBlock(worldPosition, false);
    }

    @Override
    public String describe() {
        return "MqttEnergyMeter(" + core.getMeterName() + ")@" + worldPosition.toShortString();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.mqtt_energy_meter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MqttEnergyMeterMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(TAG_METER_NAME, core.getMeterName());
        tag.putBoolean(TAG_CLOSED, core.isClosed());
        tag.putDouble(TAG_ENERGY_WH, core.getEnergyWh());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_METER_NAME)) {
            core.setMeterName(tag.getString(TAG_METER_NAME));
        }
        if (tag.contains(TAG_CLOSED)) {
            core.setClosed(tag.getBoolean(TAG_CLOSED));
        }
        if (tag.contains(TAG_ENERGY_WH)) {
            core.setEnergyWh(tag.getDouble(TAG_ENERGY_WH));
        }
    }
}
