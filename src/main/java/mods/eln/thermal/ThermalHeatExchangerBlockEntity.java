package mods.eln.thermal;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link ThermalHeatExchangerBlock}, bridging {@link ThermalHeatExchangerCore}
 * with {@link WorldCircuitManager}, Forge {@link IFluidHandler} (Bottom = input, Top = output),
 * and NBT persistence.
 */
public class ThermalHeatExchangerBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_TEMP_REL = "ElnExchangerTempRel";
    private static final String TAG_IN_FLUID = "ElnExchangerInFluid";
    private static final String TAG_IN_MB = "ElnExchangerInMb";
    private static final String TAG_OUT_FLUID = "ElnExchangerOutFluid";
    private static final String TAG_OUT_MB = "ElnExchangerOutMb";
    private static final String TAG_CTRL_EXT = "ElnExchangerCtrlExt";

    private final ThermalHeatExchangerCore core;
    private double lastSavedTempRel = 0.0;
    private int lastSavedInputMb = 0;
    private int lastSavedOutputMb = 0;

    private final IFluidHandler inputFluidHandler = new SidedFluidHandler(true);
    private final IFluidHandler outputFluidHandler = new SidedFluidHandler(false);
    private LazyOptional<IFluidHandler> inputFluidCap = LazyOptional.of(() -> inputFluidHandler);
    private LazyOptional<IFluidHandler> outputFluidCap = LazyOptional.of(() -> outputFluidHandler);

    public ThermalHeatExchangerBlockEntity(BlockPos pos, BlockState state) {
        super(ThermalRegistries.THERMAL_HEAT_EXCHANGER_BLOCK_ENTITY.get(), pos, state);
        this.core = new ThermalHeatExchangerCore();
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onOverloadDestruct();
            }

            @Override
            public String describe() {
                return "ThermalHeatExchanger@" + worldPosition.toShortString();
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
                2.0f,
                Level.ExplosionInteraction.BLOCK
        );
        level.removeBlock(worldPosition, false);
    }

    public ThermalHeatExchangerCore getCore() {
        return core;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(ThermalHeatExchangerBlock.FACING)) {
            return state.getValue(ThermalHeatExchangerBlock.FACING);
        }
        return Direction.NORTH;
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
        return direction == facing || direction == facing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return direction == getFacing() ? core.getElectricalControlLoad() : null;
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
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        double tempRel = core.getTemperatureRelC();
        int inMb = core.getInputMb();
        int outMb = core.getOutputMb();
        if (Math.abs(tempRel - lastSavedTempRel) >= 0.25 || inMb != lastSavedInputMb || outMb != lastSavedOutputMb) {
            lastSavedTempRel = tempRel;
            lastSavedInputMb = inMb;
            lastSavedOutputMb = outMb;
            setChanged();
        }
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
        inputFluidCap.invalidate();
        outputFluidCap.invalidate();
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
        inputFluidCap.invalidate();
        outputFluidCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        inputFluidCap = LazyOptional.of(() -> inputFluidHandler);
        outputFluidCap = LazyOptional.of(() -> outputFluidHandler);
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            if (side == Direction.UP) {
                return outputFluidCap.cast();
            }
            if (side == Direction.DOWN || side == null) {
                return inputFluidCap.cast();
            }
            return LazyOptional.empty();
        }
        return super.getCapability(cap, side);
    }

    // --- NBT Persistence ---

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_TEMP_REL, core.getTemperatureRelC());
        if (core.getInputFluidId() != null) {
            tag.putString(TAG_IN_FLUID, core.getInputFluidId());
        }
        tag.putInt(TAG_IN_MB, core.getInputMb());
        if (core.getOutputFluidId() != null) {
            tag.putString(TAG_OUT_FLUID, core.getOutputFluidId());
        }
        tag.putInt(TAG_OUT_MB, core.getOutputMb());
        tag.putBoolean(TAG_CTRL_EXT, core.isControlExternal());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TEMP_REL)) {
            core.setTemperatureRelC(tag.getDouble(TAG_TEMP_REL));
        }
        String inFluid = tag.contains(TAG_IN_FLUID) ? tag.getString(TAG_IN_FLUID) : null;
        core.setInputTankState(inFluid, tag.getInt(TAG_IN_MB));
        String outFluid = tag.contains(TAG_OUT_FLUID) ? tag.getString(TAG_OUT_FLUID) : null;
        core.setOutputTankState(outFluid, tag.getInt(TAG_OUT_MB));
        core.setControlExternal(tag.getBoolean(TAG_CTRL_EXT));
        lastSavedTempRel = core.getTemperatureRelC();
        lastSavedInputMb = core.getInputMb();
    }

    // --- Forge IFluidHandler bridge ---

    private final class SidedFluidHandler implements IFluidHandler {
        private final boolean isInput;

        private SidedFluidHandler(boolean isInput) {
            this.isInput = isInput;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            String id = isInput ? core.getInputFluidId() : core.getOutputFluidId();
            int amount = isInput ? core.getInputMb() : core.getOutputMb();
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
        public int getTankCapacity(int tank) {
            return ThermalHeatExchangerCore.TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            if (!isInput || stack.isEmpty()) {
                return false;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
            return key != null && core.acceptsInputFluid(key.toString());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!isInput || resource.isEmpty()) {
                return 0;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(resource.getFluid());
            if (key == null) {
                return 0;
            }
            int filled = core.fillInput(key.toString(), resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChanged();
            }
            return filled;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (isInput || resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(resource.getFluid());
            if (key == null || !key.toString().equals(core.getOutputFluidId())) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            if (isInput || maxDrain <= 0 || core.getOutputFluidId() == null) {
                return FluidStack.EMPTY;
            }
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(core.getOutputFluidId()));
            if (fluid == null || fluid == Fluids.EMPTY) {
                return FluidStack.EMPTY;
            }
            int drained = core.drainOutput(maxDrain, action.simulate());
            if (drained <= 0) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                setChanged();
            }
            return new FluidStack(fluid, drained);
        }
    }
}
