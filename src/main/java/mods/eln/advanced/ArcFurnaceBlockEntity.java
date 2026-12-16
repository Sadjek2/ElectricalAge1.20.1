package mods.eln.advanced;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.ore.OreRegistries;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
 * {@link BlockEntity} for {@link ArcFurnaceBlock}.
 */
public class ArcFurnaceBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_INV = "Inv";
    private static final String TAG_TEMP = "Temp";

    private final ArcFurnaceCore core = new ArcFurnaceCore();
    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> inventory);

    public ArcFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.ARC_FURNACE_BLOCK_ENTITY.get(), pos, state);
    }

    public ArcFurnaceCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArcFurnaceBlockEntity be) {
        if (level.isClientSide() || be.core.isDestroyed()) {
            return;
        }
        ItemStack input = be.inventory.getStackInSlot(0);
        ItemStack output = resolveRecipeOutput(input);
        boolean canRun = !output.isEmpty() && canFitOutput(be.inventory, output);
        be.core.setActive(canRun, 20_000.0);

        if (canRun && be.core.consumeCompletedRecipe()) {
            be.inventory.extractItem(0, 1, false);
            be.inventory.insertItem(1, output.copy(), false);
            be.setChanged();
        }

        boolean lit = canRun && be.core.getLastPowerW() > 50.0;
        if (state.hasProperty(ArcFurnaceBlock.LIT) && state.getValue(ArcFurnaceBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(ArcFurnaceBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private static ItemStack resolveRecipeOutput(ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (input.is(AdvancedRegistries.ARC_CLAY_BLOCK_ITEM.get())) {
            return new ItemStack(AdvancedRegistries.ARC_METAL_INGOT.get(), 1);
        }
        if (input.is(Items.CLAY)) {
            return new ItemStack(AdvancedRegistries.ARC_CLAY_INGOT.get(), 2);
        }
        if (input.is(OreRegistries.TUNGSTEN_DUST.get()) || input.is(OreRegistries.RAW_TUNGSTEN.get())) {
            return new ItemStack(OreRegistries.TUNGSTEN_INGOT.get(), 1);
        }
        if (input.is(Items.RAW_IRON) || input.is(Items.IRON_ORE)) {
            return new ItemStack(Items.IRON_INGOT, 2);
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
        return state.getBlock() instanceof ArcFurnaceBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Arc Furnace").machineExplosion());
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
        tag.putDouble(TAG_TEMP, core.getRelativeTemperatureC());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INV)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INV));
        }
        if (tag.contains(TAG_TEMP)) {
            core.setRelativeTemperatureC(tag.getDouble(TAG_TEMP));
        }
    }
}
