package mods.eln.thermal;

import mods.eln.furnace.RegulatorItem;
import mods.eln.furnace.RegulatorSpec;
import mods.eln.furnace.ThermalInsulationItem;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link HeatFurnaceBlock}, bridging {@link HeatFurnaceCore}
 * with {@link WorldCircuitManager}, Forge {@link IItemHandler}, GUI {@link ContainerData},
 * and NBT persistence.
 */
public class HeatFurnaceBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_COMBUSTION_CHAMBER = 1;
    public static final int SLOT_INSULATION = 2;
    public static final int SLOT_REGULATOR = 3;
    public static final int SLOT_COUNT = 4;

    public static final int DATA_TEMP_ABS_X10 = 0;
    public static final int DATA_POWER_W = 1;
    public static final int DATA_NOMINAL_POWER_W = 2;
    public static final int DATA_GAIN_PCT = 3;
    public static final int DATA_TARGET_TEMP_ABS = 4;
    public static final int DATA_FUEL_PCT = 5;
    public static final int DATA_TAKE_FUEL = 6;
    public static final int DATA_CONTROL_EXTERNAL = 7;
    public static final int DATA_HAS_REGULATOR = 8;
    public static final int DATA_COUNT = 9;

    private static final String TAG_INVENTORY = "ElnHeatFurnaceInv";
    private static final String TAG_TEMP_REL = "ElnHeatFurnaceTempRel";
    private static final String TAG_COMBUSTIBLE_ENERGY = "ElnHeatFurnaceCombustibleJ";
    private static final String TAG_COMBUSTIBLE_BUFFER = "ElnHeatFurnaceBufferJ";
    private static final String TAG_GAIN = "ElnHeatFurnaceGain";
    private static final String TAG_TARGET_TEMP_REL = "ElnHeatFurnaceTargetTempRel";
    private static final String TAG_TAKE_FUEL = "ElnHeatFurnaceTakeFuel";
    private static final String TAG_CONTROL_EXTERNAL = "ElnHeatFurnaceControlExternal";
    private static final String TAG_ERR_INTEGRATED = "ElnHeatFurnaceErrInt";
    private static final String TAG_HIT_LAST = "ElnHeatFurnaceHitLast";

    private final HeatFurnaceCore core;
    private double lastSavedTempRel = 0.0;
    private double lastSavedCombustibleJ = 0.0;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            syncUpgradesToCore();
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_FUEL -> ForgeHooks.getBurnTime(stack, RecipeType.SMELTING) > 0;
                case SLOT_COMBUSTION_CHAMBER -> stack.getItem() instanceof CombustionChamberItem;
                case SLOT_INSULATION -> stack.getItem() instanceof ThermalInsulationItem;
                case SLOT_REGULATOR -> stack.getItem() instanceof RegulatorItem;
                default -> false;
            };
        }

        @Override
        public int getSlotLimit(int slot) {
            return switch (slot) {
                case SLOT_COMBUSTION_CHAMBER -> HeatFurnaceCore.MAX_COMBUSTION_CHAMBERS;
                case SLOT_INSULATION, SLOT_REGULATOR -> 1;
                default -> 64;
            };
        }
    };

    private LazyOptional<IItemHandler> itemHandlerCap = LazyOptional.of(() -> inventory);

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_TEMP_ABS_X10 -> (int) Math.round(core.getTemperatureAbsC() * 10.0);
                case DATA_POWER_W -> (int) Math.round(core.getLastPowerW());
                case DATA_NOMINAL_POWER_W -> (int) Math.round(core.getNominalPowerW());
                case DATA_GAIN_PCT -> (int) Math.round(core.getGain() * 100.0);
                case DATA_TARGET_TEMP_ABS -> (int) Math.round(core.getTargetTempRelC() + 20.0);
                case DATA_FUEL_PCT -> (int) Math.round(
                        Math.min(1.0, core.getCombustibleEnergyJ() / HeatFurnaceCore.NOMINAL_COMBUSTIBLE_ENERGY_J) * 100.0
                );
                case DATA_TAKE_FUEL -> core.isTakeFuel() ? 1 : 0;
                case DATA_CONTROL_EXTERNAL -> core.isControlExternal() ? 1 : 0;
                case DATA_HAS_REGULATOR -> core.getRegulatorSpec() != RegulatorSpec.NONE ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Read-only on server; synced via ContainerData to client.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public HeatFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ThermalRegistries.HEAT_FURNACE_BLOCK_ENTITY.get(), pos, state);
        this.core = new HeatFurnaceCore();
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "HeatFurnace@" + worldPosition.toShortString();
            }
        });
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
                2.5f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public HeatFurnaceCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(HeatFurnaceBlock.FACING)) {
            return state.getValue(HeatFurnaceBlock.FACING);
        }
        return Direction.NORTH;
    }

    private void syncUpgradesToCore() {
        // Combustion chambers
        ItemStack chamberStack = inventory.getStackInSlot(SLOT_COMBUSTION_CHAMBER);
        int chambers = chamberStack.getItem() instanceof CombustionChamberItem ? chamberStack.getCount() : 0;
        core.setCombustionChamberCount(chambers);

        // Regulator
        ItemStack regStack = inventory.getStackInSlot(SLOT_REGULATOR);
        if (!core.isControlExternal() && regStack.getItem() instanceof RegulatorItem regItem) {
            core.setRegulatorSpec(regItem.getSpec());
        } else {
            core.setRegulatorSpec(RegulatorSpec.NONE);
        }

        // Thermal insulation
        ItemStack isoStack = inventory.getStackInSlot(SLOT_INSULATION);
        if (isoStack.getItem() instanceof ThermalInsulationItem isoItem) {
            boolean melted = core.applyThermalInsulation(
                    isoItem.getConductionFactor(),
                    isoItem.getMaxTemperature()
            );
            if (melted) {
                inventory.setStackInSlot(SLOT_INSULATION, ItemStack.EMPTY);
                setChanged();
            }
        } else {
            core.clearThermalInsulation();
        }
    }

    // --- IElnElectricalNode ---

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
        return direction == facing.getOpposite()
                || direction == facing.getClockWise()
                || direction == facing.getCounterClockWise();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        Direction facing = getFacing();
        if (direction == facing.getClockWise() || direction == facing.getCounterClockWise()) {
            return core.getElectricalCmdLoad();
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoadForDirection(Direction direction) {
        return direction == getFacing().getOpposite() ? core.getThermalLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        syncUpgradesToCore();
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        syncUpgradesToCore();

        // Fuel consumption from slot 0 when fuel intake is enabled
        if (core.canAcceptFuel()) {
            ItemStack fuelStack = inventory.getStackInSlot(SLOT_FUEL);
            if (!fuelStack.isEmpty()) {
                int burnTicks = ForgeHooks.getBurnTime(fuelStack, RecipeType.SMELTING);
                double energyJ = HeatFurnaceCore.getFuelEnergyJ(burnTicks);
                if (energyJ > 0.0 && core.feedFuelEnergyJ(energyJ)) {
                    boolean wasLavaBucket = fuelStack.is(Items.LAVA_BUCKET);
                    ItemStack remainder = fuelStack.getCraftingRemainingItem();
                    fuelStack.shrink(1);
                    if (fuelStack.isEmpty()) {
                        if (!remainder.isEmpty()) {
                            inventory.setStackInSlot(SLOT_FUEL, remainder);
                        } else if (wasLavaBucket) {
                            inventory.setStackInSlot(SLOT_FUEL, new ItemStack(Items.BUCKET));
                        }
                    }
                    setChanged();
                }
            }
        }
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        boolean dirty = false;
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldBeLit = core.isLit();
            if (state.hasProperty(HeatFurnaceBlock.LIT) && state.getValue(HeatFurnaceBlock.LIT) != shouldBeLit) {
                level.setBlock(worldPosition, state.setValue(HeatFurnaceBlock.LIT, shouldBeLit), Block.UPDATE_ALL);
                dirty = true;
            }
        }
        double tempRel = core.getTemperatureRelC();
        double fuelJ = core.getCombustibleEnergyJ();
        if (Math.abs(tempRel - lastSavedTempRel) >= 0.25 || Math.abs(fuelJ - lastSavedCombustibleJ) >= 10.0) {
            lastSavedTempRel = tempRel;
            lastSavedCombustibleJ = fuelJ;
            dirty = true;
        }
        if (dirty) {
            setChanged();
        }
    }

    // --- GUI Packet Actions ---

    public void applyGuiAction(UpdateHeatFurnacePacket.Action action, double value) {
        switch (action) {
            case TOGGLE_TAKE_FUEL -> core.setTakeFuel(!core.isTakeFuel());
            case TOGGLE_CONTROL_EXTERNAL -> {
                core.setControlExternal(!core.isControlExternal());
                syncUpgradesToCore();
            }
            case SET_GAIN -> {
                if (!core.isControlExternal() && core.getRegulatorSpec() == RegulatorSpec.NONE) {
                    core.setGain(value);
                }
            }
            case SET_TARGET_TEMP_REL -> {
                if (!core.isControlExternal()) {
                    core.setTargetTempRelC(value);
                }
            }
        }
        setChanged();
    }

    // --- MenuProvider ---

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.heat_furnace");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new HeatFurnaceMenu(containerId, playerInventory, this, containerData);
    }

    // --- Lifecycle & Capabilities ---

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
        itemHandlerCap.invalidate();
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
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandlerCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandlerCap = LazyOptional.of(() -> inventory);
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandlerCap.cast();
        }
        return super.getCapability(cap, side);
    }

    // --- NBT Persistence ---

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_INVENTORY, inventory.serializeNBT());
        tag.putDouble(TAG_TEMP_REL, core.getTemperatureRelC());
        tag.putDouble(TAG_COMBUSTIBLE_ENERGY, core.getCombustibleEnergyJ());
        tag.putDouble(TAG_COMBUSTIBLE_BUFFER, core.getCombustibleBufferJ());
        tag.putDouble(TAG_GAIN, core.getGain());
        tag.putDouble(TAG_TARGET_TEMP_REL, core.getTargetTempRelC());
        tag.putBoolean(TAG_TAKE_FUEL, core.isTakeFuel());
        tag.putBoolean(TAG_CONTROL_EXTERNAL, core.isControlExternal());
        tag.putDouble(TAG_ERR_INTEGRATED, core.getErrorIntegrated());
        tag.putDouble(TAG_HIT_LAST, core.getHitLast());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INVENTORY)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INVENTORY));
        }
        if (tag.contains(TAG_TEMP_REL)) {
            core.setTemperatureRelC(tag.getDouble(TAG_TEMP_REL));
        }
        if (tag.contains(TAG_COMBUSTIBLE_ENERGY)) {
            core.setCombustibleEnergyJ(tag.getDouble(TAG_COMBUSTIBLE_ENERGY));
        }
        if (tag.contains(TAG_COMBUSTIBLE_BUFFER)) {
            core.setCombustibleBufferJ(tag.getDouble(TAG_COMBUSTIBLE_BUFFER));
        }
        if (tag.contains(TAG_GAIN)) {
            core.setGain(tag.getDouble(TAG_GAIN));
        }
        if (tag.contains(TAG_TARGET_TEMP_REL)) {
            core.setTargetTempRelC(tag.getDouble(TAG_TARGET_TEMP_REL));
        }
        core.setTakeFuel(tag.getBoolean(TAG_TAKE_FUEL));
        core.setControlExternal(tag.getBoolean(TAG_CONTROL_EXTERNAL));
        syncUpgradesToCore();
        if (tag.contains(TAG_ERR_INTEGRATED)) {
            core.setErrorIntegrated(tag.getDouble(TAG_ERR_INTEGRATED));
        }
        if (tag.contains(TAG_HIT_LAST)) {
            core.setHitLast(tag.getDouble(TAG_HIT_LAST));
        }
        lastSavedTempRel = core.getTemperatureRelC();
        lastSavedCombustibleJ = core.getCombustibleEnergyJ();
    }
}
