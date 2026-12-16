package mods.eln.furnace;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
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

import java.util.Optional;

/**
 * BlockEntity for the Electrical Furnace.
 * <p>
 * Implements {@link IElnElectricalNode} to participate in {@link WorldCircuitManager}'s
 * {@link Simulator}, exposes directional {@link ForgeCapabilities#ITEM_HANDLER} (top = input,
 * other faces = output), and persists full thermal/smelting state to NBT.
 */
public class ElectricalFurnaceBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_HEATING_ELEMENT = 2;
    public static final int SLOT_THERMAL_INSULATION = 3;
    public static final int SLOT_REGULATOR = 4;
    public static final int SLOT_COUNT = 5;

    private static final String TAG_INV = "ElnFurnaceInv";
    private static final String TAG_POWER_ON = "ElnPowerOn";
    private static final String TAG_AUTO_SHUTDOWN = "ElnAutoShutDown";
    private static final String TAG_TARGET_TEMP = "ElnTargetTempRel";
    private static final String TAG_TEMP_REL = "ElnTempRel";
    private static final String TAG_ENERGY_COUNTER = "ElnEnergyCounter";
    private static final String TAG_SMELT_IN_PROCESS = "ElnSmeltInProcess";
    private static final String TAG_ERROR_INTEGRATED = "ElnErrorIntegrated";

    private final ElectricalFurnaceLogic logic = new ElectricalFurnaceLogic();
    private final ItemStackHandler inventory = createInventory();
    private final ContainerData containerData = createContainerData();

    private final LazyOptional<IItemHandler> internalHandler = LazyOptional.of(() -> inventory);
    private final LazyOptional<IItemHandler> topHandler = LazyOptional.of(() -> new SidedItemHandler(true));
    private final LazyOptional<IItemHandler> otherSideHandler = LazyOptional.of(() -> new SidedItemHandler(false));

    private Simulator attachedSimulator;
    private boolean watchdogsInitialized = false;
    private ItemStack cachedInput = ItemStack.EMPTY;
    private ItemStack cachedSmeltResult = ItemStack.EMPTY;
    private ItemStack lastObservedInput = ItemStack.EMPTY;

    public ElectricalFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(FurnaceRegistries.ELECTRICAL_FURNACE_BLOCK_ENTITY.get(), pos, state);
    }

    private ItemStackHandler createInventory() {
        return new ItemStackHandler(SLOT_COUNT) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return switch (slot) {
                    case SLOT_INPUT -> true;
                    case SLOT_OUTPUT -> false;
                    case SLOT_HEATING_ELEMENT -> stack.getItem() instanceof HeatingElementItem;
                    case SLOT_THERMAL_INSULATION -> stack.getItem() instanceof ThermalInsulationItem;
                    case SLOT_REGULATOR -> stack.getItem() instanceof RegulatorItem;
                    default -> false;
                };
            }

            @Override
            public int getSlotLimit(int slot) {
                return (slot >= SLOT_HEATING_ELEMENT) ? 1 : 64;
            }

            @Override
            protected void onContentsChanged(int slot) {
                if (slot == SLOT_HEATING_ELEMENT || slot == SLOT_THERMAL_INSULATION || slot == SLOT_REGULATOR) {
                    syncUpgradesToLogic();
                }
                setChanged();
            }
        };
    }

    public static ItemStackHandler createClientInventory() {
        return new ItemStackHandler(SLOT_COUNT) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return switch (slot) {
                    case SLOT_INPUT -> true;
                    case SLOT_OUTPUT -> false;
                    case SLOT_HEATING_ELEMENT -> stack.getItem() instanceof HeatingElementItem;
                    case SLOT_THERMAL_INSULATION -> stack.getItem() instanceof ThermalInsulationItem;
                    case SLOT_REGULATOR -> stack.getItem() instanceof RegulatorItem;
                    default -> false;
                };
            }

            @Override
            public int getSlotLimit(int slot) {
                return (slot >= SLOT_HEATING_ELEMENT) ? 1 : 64;
            }
        };
    }

    private ContainerData createContainerData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> logic.isPowerOn() ? 1 : 0;
                    case 1 -> logic.isHeating() ? 1 : 0;
                    case 2 -> logic.isAutoShutDown() ? 1 : 0;
                    case 3 -> (int) Math.round(logic.getTargetTemperatureRel());
                    case 4 -> (int) Math.round(logic.getTemperatureRel() * 10.0);
                    case 5 -> (int) Math.round(logic.getHeaterPower());
                    case 6 -> (int) Math.round(logic.getVoltage());
                    case 7 -> (int) Math.round(logic.getSmeltProgress() * 1000.0);
                    case 8 -> logic.getHeatingElement() != null
                            ? (int) Math.round(logic.getHeatingElement().nominalVoltage)
                            : 0;
                    case 9 -> logic.getHeatingElement() != null ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Synced from server via ContainerData
            }

            @Override
            public int getCount() {
                return ElectricalFurnaceMenu.DATA_COUNT;
            }
        };
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public ElectricalFurnaceLogic getLogic() {
        return logic;
    }

    public void togglePowerOn() {
        if (!logic.isAutoShutDown()) {
            logic.setPowerOn(!logic.isPowerOn());
            setChanged();
        }
    }

    public void toggleAutoShutDown() {
        logic.setAutoShutDown(!logic.isAutoShutDown());
        setChanged();
    }

    public void setTargetTemperatureRel(double targetTempRel) {
        logic.setTargetTemperatureRel(targetTempRel);
        setChanged();
    }

    public void dropInventory(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    private void syncUpgradesToLogic() {
        ItemStack heaterStack = inventory.getStackInSlot(SLOT_HEATING_ELEMENT);
        if (heaterStack.getItem() instanceof HeatingElementItem heaterItem) {
            logic.setHeatingElement(heaterItem.getSpec());
        } else {
            logic.setHeatingElement(null);
        }

        ItemStack insulationStack = inventory.getStackInSlot(SLOT_THERMAL_INSULATION);
        if (insulationStack.getItem() instanceof ThermalInsulationItem insulationItem) {
            logic.setThermalConductionFactor(insulationItem.getConductionFactor());
        } else {
            logic.setThermalConductionFactor(1.0);
        }

        ItemStack regulatorStack = inventory.getStackInSlot(SLOT_REGULATOR);
        if (regulatorStack.getItem() instanceof RegulatorItem regulatorItem) {
            logic.setRegulator(regulatorItem.getSpec());
        } else {
            logic.setRegulator(RegulatorSpec.NONE);
        }
    }

    private ItemStack getSmeltResult(ItemStack input) {
        if (input.isEmpty() || level == null) {
            return ItemStack.EMPTY;
        }
        if (ItemStack.isSameItemSameTags(input, cachedInput)) {
            return cachedSmeltResult;
        }
        cachedInput = input.copy();
        Optional<SmeltingRecipe> recipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(input), level);
        cachedSmeltResult = recipe
                .map(r -> r.getResultItem(level.registryAccess()).copy())
                .orElse(ItemStack.EMPTY);
        return cachedSmeltResult;
    }

    private boolean canSmelt() {
        ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        if (input.isEmpty()) {
            return false;
        }
        ItemStack result = getSmeltResult(input);
        if (result.isEmpty()) {
            return false;
        }
        ItemStack output = inventory.getStackInSlot(SLOT_OUTPUT);
        if (output.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameTags(output, result)) {
            return false;
        }
        int combined = output.getCount() + result.getCount();
        return combined <= inventory.getSlotLimit(SLOT_OUTPUT) && combined <= output.getMaxStackSize();
    }

    private boolean performSmelt() {
        if (!canSmelt()) {
            return false;
        }
        ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        ItemStack result = getSmeltResult(input);
        ItemStack output = inventory.getStackInSlot(SLOT_OUTPUT);

        if (output.isEmpty()) {
            inventory.setStackInSlot(SLOT_OUTPUT, result.copy());
        } else {
            output.grow(result.getCount());
            inventory.setStackInSlot(SLOT_OUTPUT, output);
        }
        input.shrink(1);
        inventory.setStackInSlot(SLOT_INPUT, input.isEmpty() ? ItemStack.EMPTY : input);
        setChanged();
        return canSmelt();
    }

    private void ensureWatchdogsInitialized() {
        if (watchdogsInitialized || level == null || level.isClientSide()) {
            return;
        }
        watchdogsInitialized = true;
        WorldExplosion explosion = new WorldExplosion(level, worldPosition, "ElectricalFurnace").machineExplosion();
        IDestructible deferred = new IDestructible() {
            @Override
            public void destruct() {
                WorldCircuitManager.queueDestruction(level, explosion);
            }

            @Override
            public String describe() {
                return explosion.describe();
            }
        };
        logic.setDestructionTarget(deferred);
    }

    // --- IElnElectricalNode ---

    @Override
    public BlockPos getNodePos() {
        return worldPosition;
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        BlockState state = getBlockState();
        if (state.hasProperty(ElectricalFurnaceBlock.FACING)) {
            return direction == state.getValue(ElectricalFurnaceBlock.FACING).getOpposite();
        }
        return false;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? logic.getElectricalLoad() : null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        this.attachedSimulator = simulator;
        syncUpgradesToLogic();
        ensureWatchdogsInitialized();
        logic.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        logic.detachFromSimulator(simulator);
        if (this.attachedSimulator == simulator) {
            this.attachedSimulator = null;
        }
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        logic.preSimulatorStep();
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        ItemStack currentInput = inventory.getStackInSlot(SLOT_INPUT);
        boolean inputChanged = !ItemStack.isSameItemSameTags(currentInput, lastObservedInput);
        if (inputChanged) {
            lastObservedInput = currentInput.isEmpty() ? ItemStack.EMPTY : currentInput.copy();
        }

        boolean canSmeltNow = canSmelt();
        logic.tickSlow(dtSeconds, canSmeltNow, inputChanged, this::performSmelt);

        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldBeLit = logic.isHeating();
            if (state.hasProperty(ElectricalFurnaceBlock.LIT)
                    && state.getValue(ElectricalFurnaceBlock.LIT) != shouldBeLit) {
                level.setBlock(worldPosition, state.setValue(ElectricalFurnaceBlock.LIT, shouldBeLit), Block.UPDATE_ALL);
            }
        }
    }

    // --- Lifecycle & BlockState ---

    @Override
    public void setBlockState(BlockState newState) {
        BlockState oldState = getBlockState();
        super.setBlockState(newState);
        if (level != null && !level.isClientSide() && attachedSimulator != null
                && oldState.hasProperty(ElectricalFurnaceBlock.FACING)
                && newState.hasProperty(ElectricalFurnaceBlock.FACING)
                && oldState.getValue(ElectricalFurnaceBlock.FACING) != newState.getValue(ElectricalFurnaceBlock.FACING)) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            syncUpgradesToLogic();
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
        internalHandler.invalidate();
        topHandler.invalidate();
        otherSideHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            if (side == null) {
                return internalHandler.cast();
            }
            return (side == Direction.UP ? topHandler : otherSideHandler).cast();
        }
        return super.getCapability(cap, side);
    }

    // --- MenuProvider ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.electrical_furnace");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectricalFurnaceMenu(containerId, playerInventory, this);
    }

    // --- NBT Persistence ---

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_INV, inventory.serializeNBT());
        tag.putBoolean(TAG_POWER_ON, logic.isPowerOn());
        tag.putBoolean(TAG_AUTO_SHUTDOWN, logic.isAutoShutDown());
        tag.putDouble(TAG_TARGET_TEMP, logic.getTargetTemperatureRel());
        tag.putDouble(TAG_TEMP_REL, logic.getTemperatureRel());
        tag.putDouble(TAG_ENERGY_COUNTER, logic.getEnergyCounter());
        tag.putBoolean(TAG_SMELT_IN_PROCESS, logic.isSmeltInProcess());
        tag.putDouble(TAG_ERROR_INTEGRATED, logic.getErrorIntegrated());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INV)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INV));
        }
        if (tag.contains(TAG_POWER_ON)) {
            logic.setPowerOn(tag.getBoolean(TAG_POWER_ON));
        }
        if (tag.contains(TAG_AUTO_SHUTDOWN)) {
            logic.setAutoShutDown(tag.getBoolean(TAG_AUTO_SHUTDOWN));
        }
        if (tag.contains(TAG_TARGET_TEMP)) {
            logic.setTargetTemperatureRel(tag.getDouble(TAG_TARGET_TEMP));
        }
        if (tag.contains(TAG_TEMP_REL)) {
            logic.setTemperatureRel(tag.getDouble(TAG_TEMP_REL));
        }
        if (tag.contains(TAG_ENERGY_COUNTER)) {
            logic.setEnergyCounter(tag.getDouble(TAG_ENERGY_COUNTER));
        }
        if (tag.contains(TAG_SMELT_IN_PROCESS)) {
            logic.setSmeltInProcess(tag.getBoolean(TAG_SMELT_IN_PROCESS));
        }
        if (tag.contains(TAG_ERROR_INTEGRATED)) {
            logic.setErrorIntegrated(tag.getDouble(TAG_ERROR_INTEGRATED));
        }
        syncUpgradesToLogic();
        ItemStack loadedInput = inventory.getStackInSlot(SLOT_INPUT);
        lastObservedInput = loadedInput.isEmpty() ? ItemStack.EMPTY : loadedInput.copy();
    }

    private final class SidedItemHandler implements IItemHandler {
        private final boolean topSide;

        private SidedItemHandler(boolean topSide) {
            this.topSide = topSide;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(topSide ? SLOT_INPUT : SLOT_OUTPUT);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!topSide) {
                return stack;
            }
            return inventory.insertItem(SLOT_INPUT, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (topSide) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(SLOT_OUTPUT, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(topSide ? SLOT_INPUT : SLOT_OUTPUT);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return topSide && inventory.isItemValid(SLOT_INPUT, stack);
        }
    }
}
