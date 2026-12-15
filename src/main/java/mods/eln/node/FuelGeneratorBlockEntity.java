package mods.eln.node;

import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FuelRegistry;
import mods.eln.fluid.PreciseFluidTank;
import mods.eln.menu.FuelGeneratorMenu;
import mods.eln.sim.FuelGeneratorLogic;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.PowerSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidActionResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for the ported ElectricalAge Fuel Generator (50V / 200V).
 * Bridges {@link FuelGeneratorLogic} and {@link PreciseFluidTank} ({@link FuelRegistry.FuelCategory#GASOLINE})
 * with {@link WorldCircuitManager}, Forge {@link IFluidHandler}, GUI {@link MenuProvider}, and NBT persistence.
 */
public class FuelGeneratorBlockEntity extends ElnNodeBlockEntity implements MenuProvider {
    private static final String TAG_TANK_LEVEL = "ElnTankLevel";
    private static final String TAG_TANK_FLUID = "ElnTankFluid";
    private static final String TAG_TANK_AMOUNT_MB = "ElnTankAmountMb";
    private static final String TAG_TANK_FIXUP_MB = "ElnTankFixupMb";
    private static final String TAG_RUNNING = "ElnRunning";
    private static final String TAG_GRACE = "ElnGracePeriod";
    private static final String TAG_FUEL_INV = "ElnFuelInv";
    private static final int SOUND_INTERVAL_TICKS = 45;

    private final FuelGeneratorTankController tankController;
    private final FuelGeneratorLogic logic;
    private final ItemStackHandler fuelInventory;
    private final ContainerData containerData;
    private final IFluidHandler fluidHandler = new GeneratorFluidHandler();
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> fluidHandler);
    private int soundCooldownTicks = 0;
    private PowerSource powerSource;

    public FuelGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.FUEL_GENERATOR_BLOCK_ENTITY.get(), pos, state);
        FuelGeneratorLogic.Tier tier = state.getBlock() instanceof FuelGeneratorBlock block
                ? block.getTier()
                : FuelGeneratorLogic.Tier.LV_50V;
        this.tankController = new FuelGeneratorTankController(tier);
        this.logic = this.tankController.getLogic();
        this.fuelInventory = createFuelInventory(this::setChanged);
        this.containerData = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> (int) Math.round(logic.getTankLevel() * 1000.0);
                    case 1 -> logic.isRunning() ? 1 : 0;
                    case 2 -> (int) Math.round(getVoltage() * 10.0);
                    case 3 -> (int) Math.round(getCurrent() * 100.0);
                    case 4 -> (int) Math.round(getPower());
                    case 5 -> (int) Math.round(getTemperature() * 10.0);
                    case 6 -> (int) Math.round(logic.getTier().maxVoltage);
                    case 7 -> (int) Math.round(logic.getTier().nominalPower);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Client-side sync target handled by ContainerData
            }

            @Override
            public int getCount() {
                return FuelGeneratorMenu.DATA_COUNT;
            }
        };
    }

    public static ItemStackHandler createFuelInventory(@Nullable Runnable onChanged) {
        return new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return isFuelItem(stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                if (onChanged != null) {
                    onChanged.run();
                }
            }
        };
    }

    public static boolean isFuelItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return FluidUtil.getFluidContained(stack)
                .map(FuelGeneratorBlockEntity::isValidFuelFluid)
                .orElse(false);
    }

    public static boolean isValidFuelFluid(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
        if (key == null) {
            return false;
        }
        FuelRegistry.FuelEntry entry = FuelRegistry.getEntry(key.toString());
        return entry != null && entry.category() == FuelRegistry.FuelCategory.GASOLINE;
    }

    public IFluidHandler getFluidHandler() {
        return fluidHandler;
    }

    public ItemStackHandler getFuelInventory() {
        return fuelInventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public Component getDisplayName() {
        String key = logic.getTier() == FuelGeneratorLogic.Tier.MV_200V
                ? "block.eln.fuel_generator_200v"
                : "block.eln.fuel_generator_50v";
        return Component.translatable(key);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FuelGeneratorMenu(containerId, playerInventory, this);
    }

    public void dropInventory(Level level, BlockPos pos) {
        ItemStack stack = fuelInventory.getStackInSlot(0);
        if (!stack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            fuelInventory.setStackInSlot(0, ItemStack.EMPTY);
        }
    }

    public FuelGeneratorLogic.Tier getTier() {
        return logic.getTier();
    }

    public double getTankLevel() {
        return logic.getTankLevel();
    }

    public boolean isRunning() {
        return logic.isRunning();
    }

    public boolean toggleRunning() {
        boolean running = tankController.toggle();
        syncPoweredBlockState();
        setChanged();
        return running;
    }

    @Override
    public ElnNodeKind getNodeKind() {
        return ElnNodeKind.GENERATOR;
    }

    @Override
    public boolean isSourceActive() {
        return logic.isRunning();
    }

    @Override
    public double getSourceVoltage() {
        return logic.getOutputVoltage();
    }

    @Override
    public double getSourceInternalResistance() {
        return logic.getTier().internalResistance;
    }

    @Override
    public double getSourceMaxCurrent() {
        return logic.getMaxCurrent();
    }

    @Override
    public double getSourceTargetPower() {
        return logic.getTargetPower();
    }

    @Override
    public double getSourceMaxVoltage() {
        return logic.getTier().maxVoltage;
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        BlockState state = getBlockState();
        if (state.hasProperty(FuelGeneratorBlock.FACING)) {
            Direction front = state.getValue(FuelGeneratorBlock.FACING);
            return direction == front || direction == front.getOpposite();
        }
        return super.canConnectInDirection(direction);
    }

    @Override
    public boolean hasThermalLoad() {
        return false;
    }

    @Override
    protected void attachSourceToSimulator(Simulator sim) {
        powerSource = new PowerSource("fuel_gen", primaryLoad);
        sim.addElectricalComponent(powerSource);
    }

    @Override
    protected void detachSourceFromSimulator(Simulator sim) {
        if (powerSource != null) {
            sim.removeElectricalComponent(powerSource);
            powerSource = null;
        }
    }

    @Override
    protected void syncSourceParameters() {
        if (powerSource == null) {
            return;
        }
        if (logic.isRunning()) {
            powerSource.setPower(logic.getTargetPower());
            powerSource.setMaximums(logic.getTier().maxVoltage, logic.getMaxCurrent());
        } else {
            powerSource.setPower(0.0);
            powerSource.setMaximums(0.0, 0.0);
        }
    }

    @Override
    protected double readSourceCurrent() {
        return (logic.isRunning() && powerSource != null) ? Math.abs(powerSource.getCurrent()) : 0.0;
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        consumeFuelSlot();
        syncSourceParameters();
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        super.postSimulatorStep(dtSeconds);
        boolean wasRunning = logic.isRunning();
        double effectivePower = (logic.isRunning() && powerSource != null)
                ? Math.max(0.0, powerSource.getEffectivePower())
                : 0.0;
        tankController.tick(dtSeconds, effectivePower, getVoltage());

        if (wasRunning != logic.isRunning()) {
            syncPoweredBlockState();
            setChanged();
        }

        if (level != null && !level.isClientSide() && logic.isRunning()) {
            soundCooldownTicks++;
            if (soundCooldownTicks >= SOUND_INTERVAL_TICKS) {
                soundCooldownTicks = 0;
                float pitch = (float) (0.85 + 0.35 * Math.min(1.0, getVoltage() / logic.getTier().maxVoltage));
                level.playSound(
                        null,
                        worldPosition,
                        ModRegistries.FUEL_GENERATOR_SOUND.get(),
                        SoundSource.BLOCKS,
                        0.22f,
                        pitch
                );
            }
        } else {
            soundCooldownTicks = 0;
        }
    }

    private void consumeFuelSlot() {
        ItemStack stack = fuelInventory.getStackInSlot(0);
        if (stack.isEmpty()) {
            return;
        }
        ItemStack single = stack.copy();
        single.setCount(1);
        FluidActionResult result = FluidUtil.tryEmptyContainer(
                single,
                fluidHandler,
                FuelGeneratorTankController.TANK_CAPACITY_MB,
                null,
                true
        );
        if (result.isSuccess()) {
            if (stack.getCount() == 1) {
                fuelInventory.setStackInSlot(0, result.getResult());
            } else if (result.getResult().isEmpty()) {
                stack.shrink(1);
            }
            setChanged();
        }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            return fluidCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidCap = LazyOptional.of(() -> fluidHandler);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCap.invalidate();
    }

    private void syncPoweredBlockState() {
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            if (state.hasProperty(FuelGeneratorBlock.POWERED)
                    && state.getValue(FuelGeneratorBlock.POWERED) != logic.isRunning()) {
                level.setBlock(worldPosition, state.setValue(FuelGeneratorBlock.POWERED, logic.isRunning()), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        PreciseFluidTank tank = tankController.getTank();
        if (tank.getFluidId() != null) {
            tag.putString(TAG_TANK_FLUID, tank.getFluidId());
        }
        tag.putInt(TAG_TANK_AMOUNT_MB, tank.getAmountMb());
        tag.putDouble(TAG_TANK_FIXUP_MB, tank.getFixupMb());
        tag.putDouble(TAG_TANK_LEVEL, logic.getTankLevel());
        tag.putBoolean(TAG_RUNNING, logic.isRunning());
        tag.putDouble(TAG_GRACE, logic.getVoltageGracePeriod());
        tag.put(TAG_FUEL_INV, fuelInventory.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        String fluidId = tag.contains(TAG_TANK_FLUID) ? tag.getString(TAG_TANK_FLUID) : null;
        int amountMb = tag.getInt(TAG_TANK_AMOUNT_MB);
        double fixupMb = tag.getDouble(TAG_TANK_FIXUP_MB);
        double legacyLevel = tag.contains(TAG_TANK_LEVEL) ? tag.getDouble(TAG_TANK_LEVEL) : 0.0;
        tankController.restoreFromNbtState(fluidId, amountMb, fixupMb, legacyLevel);

        if (tag.contains(TAG_RUNNING)) {
            logic.setRunning(tag.getBoolean(TAG_RUNNING));
        }
        if (tag.contains(TAG_GRACE)) {
            logic.setVoltageGracePeriod(tag.getDouble(TAG_GRACE));
        }
        if (tag.contains(TAG_FUEL_INV)) {
            fuelInventory.deserializeNBT(tag.getCompound(TAG_FUEL_INV));
        }
    }

    private final class GeneratorFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tankIndex) {
            PreciseFluidTank tank = tankController.getTank();
            String id = tank.getFluidId();
            int amount = tank.getAmountMb();
            if (id == null || amount <= 0) {
                return FluidStack.EMPTY;
            }
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(id));
            if (fluid == null || fluid == Fluids.EMPTY) {
                return FluidStack.EMPTY;
            }
            return new FluidStack(fluid, amount);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            return FuelGeneratorTankController.TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tankIndex, @NotNull FluidStack stack) {
            return isValidFuelFluid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isValidFuelFluid(resource)) {
                return 0;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(resource.getFluid());
            if (key == null) {
                return 0;
            }
            int filled = tankController.fill(key.toString(), resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChanged();
            }
            return filled;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
