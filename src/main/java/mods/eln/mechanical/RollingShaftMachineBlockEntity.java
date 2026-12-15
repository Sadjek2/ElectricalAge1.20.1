package mods.eln.mechanical;

import mods.eln.machines.ElectricalMachineType;
import mods.eln.machines.MachineRecipe;
import mods.eln.machines.MachineRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * BlockEntity for {@link RollingShaftMachineBlock}.
 * <p>
 * Slots: {@code 0} = input, {@code 1} = output.
 * Hopper automation: {@code UP} inserts into input, all other faces extract from output.
 */
public class RollingShaftMachineBlockEntity extends SimpleShaftBlockEntity implements MenuProvider {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_COUNT = 2;

    private static final String TAG_INVENTORY = "inventory";
    private static final String TAG_PROGRESS_J = "progressJ";

    private final RollingShaftMachineCore core = new RollingShaftMachineCore();
    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot == SLOT_INPUT;
        }
    };

    private final LazyOptional<IItemHandler> topHandler = LazyOptional.of(() -> new SidedItemHandler(true));
    private final LazyOptional<IItemHandler> otherHandler = LazyOptional.of(() -> new SidedItemHandler(false));

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case RollingShaftMachineMenu.IDX_PROGRESS_PCT -> (int) Math.round(core.getProgressNormalized() * 100.0);
                case RollingShaftMachineMenu.IDX_RADS_TENTHS -> (int) Math.round(getShaftNetwork().getRads() * 10.0);
                case RollingShaftMachineMenu.IDX_POWER_W -> (int) Math.round(core.getLastPowerW());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return RollingShaftMachineMenu.DATA_COUNT;
        }
    };

    public RollingShaftMachineBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.ROLLING_SHAFT_MACHINE_BLOCK_ENTITY.get(), pos, state);
    }

    public RollingShaftMachineCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(RollingShaftMachineBlock.FACING);
        return List.of(
                fromMcDirection(facing.getClockWise()),
                fromMcDirection(facing.getCounterClockWise())
        );
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RollingShaftMachineBlockEntity entity) {
        SimpleShaftBlockEntity.serverTick(level, pos, state, entity);
        if (level.isClientSide()) {
            return;
        }
        entity.tickMachine(0.05);
    }

    private void tickMachine(double dtSeconds) {
        ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        MachineRecipe recipe = input.isEmpty()
                ? null
                : MachineRecipes.findMatch(ElectricalMachineType.PLATE_MACHINE, input);
        boolean canProcess = recipe != null
                && input.getCount() >= recipe.inputCount()
                && canFitOutput(recipe.createOutput());
        double energyReq = recipe != null ? recipe.energyJ() : 0.0;

        boolean completed = core.step(dtSeconds, getShaftNetwork(), canProcess, energyReq);
        if (completed && recipe != null) {
            inventory.extractItem(SLOT_INPUT, recipe.inputCount(), false);
            insertOutputInternal(recipe.createOutput());
            setChanged();
        }
    }

    private boolean canFitOutput(ItemStack result) {
        if (result.isEmpty()) {
            return false;
        }
        ItemStack existing = inventory.getStackInSlot(SLOT_OUTPUT);
        if (existing.isEmpty()) {
            return result.getCount() <= inventory.getSlotLimit(SLOT_OUTPUT);
        }
        if (!ItemStack.isSameItemSameTags(existing, result)) {
            return false;
        }
        int maxStack = Math.min(existing.getMaxStackSize(), inventory.getSlotLimit(SLOT_OUTPUT));
        return existing.getCount() + result.getCount() <= maxStack;
    }

    private void insertOutputInternal(ItemStack result) {
        if (result.isEmpty()) {
            return;
        }
        ItemStack existing = inventory.getStackInSlot(SLOT_OUTPUT);
        if (existing.isEmpty()) {
            inventory.setStackInSlot(SLOT_OUTPUT, result.copy());
            return;
        }
        if (ItemStack.isSameItemSameTags(existing, result)) {
            int maxStack = Math.min(existing.getMaxStackSize(), inventory.getSlotLimit(SLOT_OUTPUT));
            int toAdd = Math.min(result.getCount(), maxStack - existing.getCount());
            if (toAdd > 0) {
                ItemStack merged = existing.copy();
                merged.grow(toAdd);
                inventory.setStackInSlot(SLOT_OUTPUT, merged);
            }
        }
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            if (side == Direction.UP) {
                return topHandler.cast();
            }
            return otherHandler.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        topHandler.invalidate();
        otherHandler.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_INVENTORY, inventory.serializeNBT());
        tag.putDouble(TAG_PROGRESS_J, core.getProgressJ());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INVENTORY)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INVENTORY));
        }
        if (tag.contains(TAG_PROGRESS_J)) {
            core.setProgressJ(tag.getDouble(TAG_PROGRESS_J));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.rolling_shaft_machine");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new RollingShaftMachineMenu(containerId, playerInventory, this);
    }

    private final class SidedItemHandler implements IItemHandler {
        private final boolean inputSide;

        private SidedItemHandler(boolean inputSide) {
            this.inputSide = inputSide;
        }

        @Override
        public int getSlots() {
            return SLOT_COUNT;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!inputSide || slot != SLOT_INPUT) {
                return stack;
            }
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (inputSide || slot != SLOT_OUTPUT) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return inputSide && slot == SLOT_INPUT;
        }
    }
}
