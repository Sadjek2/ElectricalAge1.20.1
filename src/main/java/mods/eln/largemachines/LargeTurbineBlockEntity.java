package mods.eln.largemachines;

import mods.eln.fluid.FuelRegistry;
import mods.eln.mechanical.ShaftDirection;
import mods.eln.mechanical.SimpleShaftBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * {@link BlockEntity} for {@link LargeTurbineBlock}.
 */
public class LargeTurbineBlockEntity extends SimpleShaftBlockEntity {
    private static final String TAG_FLUID = "FluidId";
    private static final String TAG_AMOUNT = "FluidAmount";
    private static final String TAG_THROTTLE = "Throttle";

    private final LargeTurbineCore core;

    private final IFluidHandler fluidHandler = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            String id = core.getTank().getFluidId();
            if (id == null || core.getTank().getAmountMb() <= 0) {
                return FluidStack.EMPTY;
            }
            ResourceLocation rl = id.contains(":") ? ResourceLocation.tryParse(id) : new ResourceLocation("eln", id);
            Fluid fluid = rl != null ? ForgeRegistries.FLUIDS.getValue(rl) : null;
            return fluid != null ? new FluidStack(fluid, core.getTank().getAmountMb()) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return core.getTank().getCapacityMb();
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            if (stack.isEmpty()) {
                return false;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
            return key != null && core.getTank().isFluidValid(FuelRegistry.normalizeName(key.toString()));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isFluidValid(0, resource)) {
                return 0;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(resource.getFluid());
            if (key == null) {
                return 0;
            }
            int filled = core.getTank().fill(FuelRegistry.normalizeName(key.toString()), resource.getAmount(), action.simulate());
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
    };

    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> fluidHandler);

    public LargeTurbineBlockEntity(BlockPos pos, BlockState state) {
        this(resolveKind(state), pos, state);
    }

    private LargeTurbineBlockEntity(LargeTurbineCore.Kind kind, BlockPos pos, BlockState state) {
        super(LargeMachinesRegistries.getTurbineBlockEntityType(kind), pos, state);
        this.core = new LargeTurbineCore(kind);
    }

    private static LargeTurbineCore.Kind resolveKind(BlockState state) {
        if (state != null && state.getBlock() instanceof LargeTurbineBlock block) {
            return block.getKind();
        }
        return LargeTurbineCore.Kind.LARGE_STEAM_TURBINE;
    }

    public LargeTurbineCore getCore() {
        return core;
    }

    @Override
    public double getShaftMass() {
        return core.getKind().shaftMass();
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(LargeTurbineBlock.FACING);
        return List.of(fromMcDirection(facing.getClockWise()), fromMcDirection(facing.getCounterClockWise()));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LargeTurbineBlockEntity be) {
        if (level.isClientSide()) {
            return;
        }
        SimpleShaftBlockEntity.serverTick(level, pos, state, be);
        be.core.step(0.05, be.shaft);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            return fluidCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidCap = LazyOptional.of(() -> fluidHandler);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (core.getTank().getFluidId() != null) {
            tag.putString(TAG_FLUID, core.getTank().getFluidId());
        }
        tag.putInt(TAG_AMOUNT, core.getTank().getAmountMb());
        tag.putDouble(TAG_THROTTLE, core.getThrottle());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_FLUID) && tag.contains(TAG_AMOUNT)) {
            core.getTank().fill(tag.getString(TAG_FLUID), tag.getInt(TAG_AMOUNT), false);
        }
        if (tag.contains(TAG_THROTTLE)) {
            core.setThrottle(tag.getDouble(TAG_THROTTLE));
        }
    }
}
