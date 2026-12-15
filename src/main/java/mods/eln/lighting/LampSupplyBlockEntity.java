package mods.eln.lighting;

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
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * BlockEntity for {@link LampSupplyBlock}, managing 3 wireless lighting power channels
 * and exposing its {@link ElectricalLoad} to {@link WorldCircuitManager}.
 */
public class LampSupplyBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider, IDestructible {
    private static final String TAG_CH_NAME = "ElnSupplyChName_";
    private static final String TAG_CH_EN = "ElnSupplyChEn_";

    private static final Map<Level, Set<LampSupplyBlockEntity>> LEVEL_SUPPLIES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final LampSupplyCore core = new LampSupplyCore();
    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) Math.round(core.getVoltage() * 10.0);
                case 1 -> (int) Math.round(core.getPower());
                case 2 -> core.isChannelEnabled(0) ? 1 : 0;
                case 3 -> core.isChannelEnabled(1) ? 1 : 0;
                case 4 -> core.isChannelEnabled(2) ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return LampSupplyMenu.DATA_COUNT;
        }
    };

    public LampSupplyBlockEntity(BlockPos pos, BlockState state) {
        super(LightingRegistries.LAMP_SUPPLY_BLOCK_ENTITY.get(), pos, state);
        core.setDestructible(this);
    }

    public static Set<LampSupplyBlockEntity> getSuppliesInLevel(@Nullable Level level) {
        if (level == null) {
            return Set.of();
        }
        Set<LampSupplyBlockEntity> set = LEVEL_SUPPLIES.get(level);
        return set != null ? set : Set.of();
    }

    @Nullable
    public static LampSupplyBlockEntity findActiveSupply(@Nullable Level level, @Nullable String channelName) {
        if (level == null || channelName == null || channelName.isBlank()) {
            return null;
        }
        for (LampSupplyBlockEntity supply : getSuppliesInLevel(level)) {
            if (!supply.isRemoved() && supply.core.isChannelActive(channelName)) {
                return supply;
            }
        }
        return null;
    }

    public LampSupplyCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            LEVEL_SUPPLIES.computeIfAbsent(level, ignored -> ConcurrentHashMap.newKeySet()).add(this);
            WorldCircuitManager.register(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            Set<LampSupplyBlockEntity> set = LEVEL_SUPPLIES.get(level);
            if (set != null) {
                set.remove(this);
            }
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            Set<LampSupplyBlockEntity> set = LEVEL_SUPPLIES.get(level);
            if (set != null) {
                set.remove(this);
            }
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
        BlockState state = getBlockState();
        if (state.hasProperty(LampSupplyBlock.FACE)) {
            AttachFace face = state.getValue(LampSupplyBlock.FACE);
            Direction facing = state.getValue(LampSupplyBlock.FACING);
            Direction mountFace = switch (face) {
                case FLOOR -> Direction.DOWN;
                case CEILING -> Direction.UP;
                case WALL -> facing.getOpposite();
            };
            return direction != mountFace && direction != mountFace.getOpposite();
        }
        return direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getElectricalLoad() : null;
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
        return "LampSupply@" + worldPosition.toShortString();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.lamp_supply");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new LampSupplyMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            tag.putString(TAG_CH_NAME + i, core.getChannelName(i));
            tag.putBoolean(TAG_CH_EN + i, core.isChannelEnabled(i));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            if (tag.contains(TAG_CH_NAME + i)) {
                core.setChannelName(i, tag.getString(TAG_CH_NAME + i));
            }
            if (tag.contains(TAG_CH_EN + i)) {
                core.setChannelEnabled(i, tag.getBoolean(TAG_CH_EN + i));
            }
        }
    }
}
