package mods.eln.transformer;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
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
 * BlockEntity for {@link TransformerBlock}, bridging {@link TransformerCore}
 * with {@link WorldCircuitManager}, {@link MenuProvider}, {@link mods.eln.sim.destruct.DestructionQueue},
 * and NBT persistence.
 */
public class TransformerBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_RATIO = "ElnTransformerRatio";
    private static final String TAG_TEMP_REL = "ElnTransformerTempRel";

    private final TransformerCore core;
    private final ContainerData containerData;

    public TransformerBlockEntity(BlockPos pos, BlockState state) {
        super(TransformerRegistries.VOLTAGE_TRANSFORMER_BLOCK_ENTITY.get(), pos, state);
        this.core = new TransformerCore();
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "VoltageTransformer@" + worldPosition.toShortString();
            }
        });
        this.containerData = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> core.getRatioPreset().ordinal();
                    case 1 -> clampShort(core.getPrimaryVoltage() * 10.0);
                    case 2 -> clampShort(core.getSecondaryVoltage() * 10.0);
                    case 3 -> clampShort(core.getPrimaryCurrent() * 100.0);
                    case 4 -> clampShort(core.getSecondaryCurrent() * 100.0);
                    case 5 -> clampShort(core.getTemperatureCelsius() * 10.0);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Server -> client sync via ContainerData
            }

            @Override
            public int getCount() {
                return TransformerMenu.DATA_COUNT;
            }
        };
    }

    private static int clampShort(double value) {
        if (!Double.isFinite(value)) {
            return 0;
        }
        return (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value)));
    }

    private void onOverloadDestruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        level.explode(
                null,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5,
                2.0f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public TransformerCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public void setRatioPreset(TransformerCore.RatioPreset preset) {
        core.setRatioPreset(preset);
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.voltage_transformer");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TransformerMenu(containerId, playerInventory, this);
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
        Direction facing = getFacing();
        if (direction == facing.getOpposite()) {
            return core.getPrimaryPortLoad();
        }
        if (direction == facing) {
            return core.getSecondaryPortLoad();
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
        if (state.hasProperty(TransformerBlock.FACING)) {
            return state.getValue(TransformerBlock.FACING);
        }
        return Direction.NORTH;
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
        tag.putDouble(TAG_RATIO, core.getRatio());
        tag.putDouble(TAG_TEMP_REL, core.getRelativeTemperatureCelsius());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_RATIO)) {
            core.setRatio(tag.getDouble(TAG_RATIO));
        }
        if (tag.contains(TAG_TEMP_REL)) {
            core.restoreRelativeTemperatureCelsius(tag.getDouble(TAG_TEMP_REL));
        }
    }
}
