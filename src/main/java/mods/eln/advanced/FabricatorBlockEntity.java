package mods.eln.advanced;

import mods.eln.core.ModRegistries;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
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
 * {@link BlockEntity} for {@link FabricatorBlock}.
 */
public class FabricatorBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_INV = "Inv";

    private final FabricatorCore core = new FabricatorCore();
    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> inventory);

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.FABRICATOR_BLOCK_ENTITY.get(), pos, state);
    }

    public FabricatorCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FabricatorBlockEntity be) {
        if (level.isClientSide() || be.core.isDestroyed()) {
            return;
        }
        ItemStack input = be.inventory.getStackInSlot(0);
        ItemStack output = resolveRecipeOutput(input);
        boolean canRun = !output.isEmpty() && canFitOutput(be.inventory, output);
        be.core.setActive(canRun, 4000.0);

        if (canRun && be.core.consumeCompletedCraft()) {
            be.inventory.extractItem(0, 1, false);
            be.inventory.insertItem(1, output.copy(), false);
            be.setChanged();
        }
    }

    private static ItemStack resolveRecipeOutput(ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (input.is(Items.COPPER_INGOT)) {
            return new ItemStack(ModRegistries.COPPER_CABLE_ITEM.get(), 4);
        }
        if (input.is(AdvancedRegistries.ARC_CLAY_INGOT.get())) {
            return new ItemStack(AdvancedRegistries.ARC_CLAY_BLOCK_ITEM.get(), 1);
        }
        if (input.is(AdvancedRegistries.TREE_RESIN.get())) {
            return new ItemStack(Items.SLIME_BALL, 1);
        }
        return ItemStack.EMPTY;
    }

    private static boolean canFitOutput(ItemStackHandler handler, ItemStack out) {
        ItemStack existing = handler.getStackInSlot(1);
        if (existing.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameTags(existing, out)
                && existing.getCount() + out.getCount() <= existing.getMaxStackSize();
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
        return state.getBlock() instanceof FabricatorBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Fabricator").machineExplosion());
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
