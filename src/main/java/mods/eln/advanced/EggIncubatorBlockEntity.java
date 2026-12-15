package mods.eln.advanced;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link EggIncubatorBlock}.
 */
public class EggIncubatorBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_INV = "Inv";

    private final EggIncubatorCore core = new EggIncubatorCore();
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.is(Items.EGG);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> inventory);

    public EggIncubatorBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.EGG_INCUBATOR_BLOCK_ENTITY.get(), pos, state);
    }

    public EggIncubatorCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EggIncubatorBlockEntity be) {
        if (level.isClientSide() || be.core.isDestroyed()) {
            return;
        }
        boolean hasEggs = !be.inventory.getStackInSlot(0).isEmpty();
        be.core.setHasEggs(hasEggs);
        if (hasEggs && be.core.tryConsumeHatchedEgg()) {
            be.inventory.extractItem(0, 1, false);
            Chicken chick = EntityType.CHICKEN.create(level);
            if (chick != null) {
                chick.setBaby(true);
                chick.moveTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0.0F, 0.0F);
                level.addFreshEntity(chick);
            }
            be.setChanged();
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
        return state.getBlock() instanceof EggIncubatorBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Egg Incubator").machineExplosion());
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
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INV)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INV));
        }
    }
}
