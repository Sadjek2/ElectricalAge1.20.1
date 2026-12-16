package mods.eln.machines;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sound.SoundRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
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
 * BlockEntity for all {@link ElectricalMachineBlock} variants, bridging
 * {@link ElectricalMachineCore} with {@link WorldCircuitManager}, inventory/hopper automation,
 * GUI {@link ContainerData}, and NBT persistence.
 */
public class ElectricalMachineBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUT_START = 1;
    public static final int OUTPUT_SLOTS = 4;
    public static final int SLOT_BOOSTER = 5;
    public static final int TOTAL_SLOTS = 6;

    private static final String TAG_INV = "Inventory";
    private static final String TAG_ENERGY = "EnergyCounterJ";

    private final ElectricalMachineCore core;
    private ItemStack lastInputStack = ItemStack.EMPTY;
    private int soundCooldownTicks = 0;
    private boolean wasProcessing = false;

    private final ItemStackHandler inventory = new ItemStackHandler(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            syncCoreFromInventory(false);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot == SLOT_BOOSTER) {
                return stack.getItem() instanceof MachineBoosterItem;
            }
            if (slot >= SLOT_OUT_START && slot < SLOT_OUT_START + OUTPUT_SLOTS) {
                return false;
            }
            return true;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == SLOT_BOOSTER ? ElectricalMachineCore.MAX_BOOSTERS : super.getSlotLimit(slot);
        }
    };

    private final LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> inventory);

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> core.getVariant().ordinal();
                case 1 -> (int) Math.round(core.getProgress() * 1000.0);
                case 2 -> (int) Math.round(core.getVoltage() * 10.0);
                case 3 -> (int) Math.round(core.getPowerW());
                case 4 -> core.isProcessing() ? 1 : 0;
                case 5 -> core.getBoosterCount();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return ElectricalMachineMenu.DATA_COUNT;
        }
    };

    public ElectricalMachineBlockEntity(BlockPos pos, BlockState state) {
        this(resolveVariant(state), pos, state);
    }

    private ElectricalMachineBlockEntity(MachineVariant variant, BlockPos pos, BlockState state) {
        super(MachineRegistries.getBlockEntityType(variant), pos, state);
        this.core = new ElectricalMachineCore(variant);
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "ElectricalMachine[" + variant.registryName() + "]@" + worldPosition.toShortString();
            }
        });
    }

    private static MachineVariant resolveVariant(BlockState state) {
        if (state != null && state.getBlock() instanceof ElectricalMachineBlock block) {
            return block.getVariant();
        }
        return MachineVariant.MACERATOR_50V;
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

    public ElectricalMachineCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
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
        if (!direction.getAxis().isHorizontal()) {
            return false;
        }
        BlockState state = getBlockState();
        return !state.hasProperty(ElectricalMachineBlock.FACING)
                || direction != state.getValue(ElectricalMachineBlock.FACING);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getElectricalLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        syncCoreFromInventory(false);
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        syncCoreFromInventory(false);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        int completed = core.postSimulatorStep(dtSeconds);
        if (completed > 0) {
            for (int i = 0; i < completed; i++) {
                if (!tryExecuteRecipeOnce()) {
                    break;
                }
            }
            syncCoreFromInventory(true);
            playCompletionSound();
            setChanged();
        }

        boolean activeNow = core.isProcessing() && core.getPowerW() > 1.0;
        if (activeNow) {
            if (soundCooldownTicks <= 0) {
                playRunningSound();
                soundCooldownTicks = 30;
            } else {
                soundCooldownTicks--;
            }
        } else {
            soundCooldownTicks = 0;
        }
        wasProcessing = activeNow;
    }

    private void syncCoreFromInventory(boolean forceReset) {
        ItemStack boosterStack = inventory.getStackInSlot(SLOT_BOOSTER);
        int boosters = boosterStack.getItem() instanceof MachineBoosterItem ? boosterStack.getCount() : 0;
        core.setBoosterCount(boosters);

        ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        boolean inputChanged = forceReset || !ItemStack.isSameItemSameTags(input, lastInputStack);
        lastInputStack = input.isEmpty() ? ItemStack.EMPTY : input.copy();

        MachineRecipe match = MachineRecipes.findMatch(core.getVariant().type(), input);
        if (match == null || !canFitOutput(match.createOutput())) {
            core.configureRecipe(false, 0.0, inputChanged);
        } else {
            core.configureRecipe(true, match.energyJ(), inputChanged);
        }
    }

    private boolean canFitOutput(ItemStack output) {
        int remaining = output.getCount();
        for (int slot = SLOT_OUT_START; slot < SLOT_OUT_START + OUTPUT_SLOTS; slot++) {
            ItemStack existing = inventory.getStackInSlot(slot);
            if (existing.isEmpty()) {
                remaining -= Math.min(remaining, output.getMaxStackSize());
            } else if (ItemStack.isSameItemSameTags(existing, output)) {
                int space = Math.min(inventory.getSlotLimit(slot), existing.getMaxStackSize()) - existing.getCount();
                if (space > 0) {
                    remaining -= Math.min(remaining, space);
                }
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }

    private boolean tryExecuteRecipeOnce() {
        ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        MachineRecipe match = MachineRecipes.findMatch(core.getVariant().type(), input);
        if (match == null) {
            return false;
        }
        ItemStack output = match.createOutput();
        if (!canFitOutput(output)) {
            return false;
        }
        input.shrink(match.inputCount());
        if (input.isEmpty()) {
            inventory.setStackInSlot(SLOT_INPUT, ItemStack.EMPTY);
        }
        int remaining = output.getCount();
        for (int slot = SLOT_OUT_START; slot < SLOT_OUT_START + OUTPUT_SLOTS && remaining > 0; slot++) {
            ItemStack existing = inventory.getStackInSlot(slot);
            if (existing.isEmpty()) {
                int toPlace = Math.min(remaining, output.getMaxStackSize());
                ItemStack placed = output.copy();
                placed.setCount(toPlace);
                inventory.setStackInSlot(slot, placed);
                remaining -= toPlace;
            } else if (ItemStack.isSameItemSameTags(existing, output)) {
                int space = Math.min(inventory.getSlotLimit(slot), existing.getMaxStackSize()) - existing.getCount();
                if (space > 0) {
                    int toAdd = Math.min(remaining, space);
                    existing.grow(toAdd);
                    inventory.setStackInSlot(slot, existing);
                    remaining -= toAdd;
                }
            }
        }
        return true;
    }

    private void playRunningSound() {
        if (level == null || level.isClientSide()) {
            return;
        }
        SoundRegistries.findByKey(core.getVariant().runningSound().getKey()).ifPresent(reg ->
                level.playSound(null, worldPosition, reg.get(), SoundSource.BLOCKS, 0.35f, 1.0f));
    }

    private void playCompletionSound() {
        if (level == null || level.isClientSide() || core.getVariant().endSound() == null) {
            return;
        }
        SoundRegistries.findByKey(core.getVariant().endSound().getKey()).ifPresent(reg ->
                level.playSound(null, worldPosition, reg.get(), SoundSource.BLOCKS, 0.45f, 1.0f));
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
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandler.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_INV, inventory.serializeNBT());
        tag.putDouble(TAG_ENERGY, core.getEnergyCounterJ());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INV)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INV));
        }
        if (tag.contains(TAG_ENERGY)) {
            core.restoreEnergyCounterJ(tag.getDouble(TAG_ENERGY));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln." + core.getVariant().registryName());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectricalMachineMenu(containerId, playerInventory, this);
    }
}
