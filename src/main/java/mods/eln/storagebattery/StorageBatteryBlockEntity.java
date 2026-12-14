package mods.eln.storagebattery;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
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
 * BlockEntity for {@link StorageBatteryBlock}, bridging {@link StorageBatteryCore}
 * with {@link WorldCircuitManager}, {@link MenuProvider}, {@link mods.eln.sim.destruct.DestructionQueue},
 * and NBT persistence ({@code charge}, {@code life}, {@code temp}).
 */
public class StorageBatteryBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final String TAG_CHARGE = "charge";
    public static final String TAG_LIFE = "life";
    public static final String TAG_TEMP = "temp";

    private final StorageBatteryCore core;
    private final ContainerData containerData;

    public StorageBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(StorageBatteryRegistries.STORAGE_BATTERY_BLOCK_ENTITY.get(), pos, state);
        StorageBatteryTier tier = state.getBlock() instanceof StorageBatteryBlock batteryBlock
                ? batteryBlock.getTier()
                : StorageBatteryTier.LV_50V;
        this.core = new StorageBatteryCore(tier);
        this.containerData = new ContainerData() {
            @Override
            public int get(int index) {
                if (index == 0) {
                    return core.getTier().ordinal();
                }
                int pair = (index - 1) / 2;
                float value = switch (pair) {
                    case 0 -> (float) core.getCharge();
                    case 1 -> (float) core.getTerminalVoltage();
                    case 2 -> (float) core.getCurrent();
                    case 3 -> (float) core.getTemperatureCelsius();
                    case 4 -> (float) core.getLife();
                    case 5 -> (float) core.getStoredEnergyJ();
                    case 6 -> (float) core.getMaxEnergyJ();
                    default -> 0.0f;
                };
                int bits = Float.floatToRawIntBits(Float.isFinite(value) ? value : 0.0f);
                return ((index - 1) % 2 == 0) ? (bits & 0xFFFF) : ((bits >>> 16) & 0xFFFF);
            }

            @Override
            public void set(int index, int value) {
                // Server -> client sync via ContainerData
            }

            @Override
            public int getCount() {
                return StorageBatteryMenu.DATA_COUNT;
            }
        };
    }

    public StorageBatteryCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln." + core.getTier().getRegistryName());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new StorageBatteryMenu(containerId, playerInventory, this);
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
        Direction facing = getFacing();
        return direction == facing || direction == facing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (canConnectInDirection(direction)) {
            return core.getPortLoad();
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(StorageBatteryBlock.FACING)) {
            return state.getValue(StorageBatteryBlock.FACING);
        }
        return Direction.NORTH;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Storage Battery").machineExplosion());
        }
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.register(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_CHARGE, core.getCharge());
        tag.putDouble(TAG_LIFE, core.getLife());
        tag.putDouble(TAG_TEMP, core.getRelativeTemperatureCelsius());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        double charge = tag.contains(TAG_CHARGE) ? tag.getDouble(TAG_CHARGE) : core.getTier().getDefaultCharge();
        double life = tag.contains(TAG_LIFE) ? tag.getDouble(TAG_LIFE) : 1.0;
        double temp = tag.contains(TAG_TEMP) ? tag.getDouble(TAG_TEMP) : 0.0;
        core.restoreState(charge, life, temp);
    }
}
