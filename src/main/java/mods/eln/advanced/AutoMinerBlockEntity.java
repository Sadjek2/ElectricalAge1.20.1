package mods.eln.advanced;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * {@link BlockEntity} for {@link AutoMinerBlock}. Mines a vertical shaft below itself.
 */
public class AutoMinerBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_INV = "Inv";
    private static final String TAG_MINING_Y = "MiningY";
    private static final String TAG_ENABLED = "Enabled";

    private final AutoMinerCore core = new AutoMinerCore();
    private final ItemStackHandler inventory = new ItemStackHandler(9) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> inventory);
    private int currentMiningY = Integer.MIN_VALUE;

    public AutoMinerBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.AUTO_MINER_BLOCK_ENTITY.get(), pos, state);
    }

    public AutoMinerCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public int getCurrentMiningY() {
        return currentMiningY == Integer.MIN_VALUE ? worldPosition.getY() - 1 : currentMiningY;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutoMinerBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || be.core.isDestroyed()) {
            return;
        }
        if (be.currentMiningY == Integer.MIN_VALUE) {
            be.currentMiningY = pos.getY() - 1;
        }
        if (!be.core.isEnabled() || be.currentMiningY < serverLevel.getMinBuildHeight()) {
            return;
        }
        if (!be.core.tryConsumeMineEnergy()) {
            return;
        }

        while (be.currentMiningY >= serverLevel.getMinBuildHeight()) {
            BlockPos targetPos = new BlockPos(pos.getX(), be.currentMiningY, pos.getZ());
            BlockState targetState = serverLevel.getBlockState(targetPos);
            be.currentMiningY--;
            be.setChanged();

            if (targetState.isAir() || targetState.getDestroySpeed(serverLevel, targetPos) < 0.0F || !targetState.getFluidState().isEmpty()) {
                continue;
            }
            List<ItemStack> drops = Block.getDrops(targetState, serverLevel, targetPos, serverLevel.getBlockEntity(targetPos));
            serverLevel.destroyBlock(targetPos, false);
            for (ItemStack drop : drops) {
                ItemStack rem = ItemHandlerHelper.insertItemStacked(be.inventory, drop.copy(), false);
                if (!rem.isEmpty()) {
                    Block.popResource(serverLevel, pos.above(), rem);
                }
            }
            break;
        }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCap = LazyOptional.of(() -> inventory);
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
        return state.getBlock() instanceof AutoMinerBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "AutoMiner").machineExplosion());
        }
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
        tag.put(TAG_INV, inventory.serializeNBT());
        tag.putInt(TAG_MINING_Y, currentMiningY);
        tag.putBoolean(TAG_ENABLED, core.isEnabled());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INV)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INV));
        }
        if (tag.contains(TAG_MINING_Y)) {
            currentMiningY = tag.getInt(TAG_MINING_Y);
        }
        if (tag.contains(TAG_ENABLED)) {
            core.setEnabled(tag.getBoolean(TAG_ENABLED));
        }
    }
}
