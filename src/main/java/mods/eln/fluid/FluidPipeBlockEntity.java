package mods.eln.fluid;

import mods.eln.perf.TickPerformanceMonitor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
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

/**
 * BlockEntity for {@link FluidPipeBlock}, transferring fluids to adjacent {@link IFluidHandler}s.
 */
public class FluidPipeBlockEntity extends BlockEntity {
    private static final String TAG_FLUID_ID = "PipeFluidId";
    private static final String TAG_AMOUNT_MB = "PipeAmountMb";

    private final FluidPipeCore core = new FluidPipeCore();
    private final IFluidHandler fluidHandler = new PipeFluidHandler();
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> fluidHandler);
    private String cachedFluidId;
    private Fluid cachedFluid;

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) {
        super(FluidRegistries.FLUID_PIPE_BLOCK_ENTITY.get(), pos, state);
    }

    public FluidPipeCore getCore() {
        return core;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidPipeBlockEntity pipe) {
        if (level.isClientSide()) {
            return;
        }
        long startNs = System.nanoTime();

        // Pull from output-only neighbor ports (e.g. Heat Exchanger top output where fill() returns 0)
        if (pipe.core.getBuffer().getAmountMb() < FluidPipeCore.PIPE_CAPACITY_MB) {
            for (Direction dir : Direction.values()) {
                int space = FluidPipeCore.PIPE_CAPACITY_MB - pipe.core.getBuffer().getAmountMb();
                if (space <= 0) {
                    break;
                }
                BlockEntity neighborBe = level.getBlockEntity(pos.relative(dir));
                if (neighborBe == null || neighborBe instanceof FluidPipeBlockEntity || neighborBe instanceof FluidTankBlockEntity) {
                    continue;
                }
                neighborBe.getCapability(ForgeCapabilities.FLUID_HANDLER, dir.getOpposite()).ifPresent(target -> {
                    FluidStack available = target.drain(
                            Math.min(FluidPipeCore.MAX_TRANSFER_MB_PER_TICK, space),
                            IFluidHandler.FluidAction.SIMULATE
                    );
                    if (available.isEmpty()) {
                        return;
                    }
                    // Only auto-pull from output-only ports (cannot push that fluid back in)
                    if (target.fill(new FluidStack(available.getFluid(), 1), IFluidHandler.FluidAction.SIMULATE) > 0) {
                        return;
                    }
                    ResourceLocation key = ForgeRegistries.FLUIDS.getKey(available.getFluid());
                    if (key == null) {
                        return;
                    }
                    int accepted = pipe.core.getBuffer().fill(key.toString(), available.getAmount(), true);
                    if (accepted <= 0) {
                        return;
                    }
                    FluidStack drained = target.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        pipe.core.getBuffer().fill(key.toString(), drained.getAmount(), false);
                        pipe.setChanged();
                    }
                });
            }
        }

        if (pipe.core.getBuffer().getAmountMb() <= 0) {
            return;
        }
        String fluidId = pipe.core.getBuffer().getFluidId();
        if (fluidId == null) {
            return;
        }
        Fluid fluid = pipe.resolveFluid(fluidId);
        if (fluid == null) {
            return;
        }
        try {

        for (Direction dir : Direction.values()) {
            if (pipe.core.getBuffer().getAmountMb() <= 0) {
                break;
            }
            BlockEntity neighborBe = level.getBlockEntity(pos.relative(dir));
            if (neighborBe == null) {
                continue;
            }
            boolean isAutoOutputTank = neighborBe instanceof FluidTankBlockEntity tankBe
                    && tankBe.isAutoOutput(dir.getOpposite());
            if (isAutoOutputTank && pipe.core.getBuffer().getAmountMb() < FluidPipeCore.PIPE_PUSH_TO_AUTO_TANK_MIN_MB) {
                continue;
            }
            boolean isPipe = neighborBe instanceof FluidPipeBlockEntity;
            neighborBe.getCapability(ForgeCapabilities.FLUID_HANDLER, dir.getOpposite()).ifPresent(target -> {
                if (target.getTanks() <= 0) {
                    return;
                }
                FluidStack neighborStack = target.getFluidInTank(0);
                int neighborAmount = neighborStack.isEmpty() ? 0 : neighborStack.getAmount();
                if (!neighborStack.isEmpty() && !neighborStack.getFluid().equals(fluid)) {
                    return;
                }
                int pushMb = pipe.core.computeEqualizePushMb(neighborAmount, target.getTankCapacity(0), isPipe);
                if (isAutoOutputTank) {
                    pushMb = Math.min(pushMb, pipe.core.getBuffer().getAmountMb() - FluidPipeCore.PIPE_PUSH_TO_AUTO_TANK_FLOOR_MB);
                }
                if (pushMb <= 0) {
                    return;
                }
                int filled = target.fill(new FluidStack(fluid, pushMb), IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    pipe.core.getBuffer().drain(filled, false);
                    pipe.setChanged();
                }
            });
        }
        } finally {
            TickPerformanceMonitor.recordNanos("FluidPipe", System.nanoTime() - startNs);
        }
    }

    @Nullable
    private Fluid resolveFluid(String fluidId) {
        if (fluidId.equals(cachedFluidId) && cachedFluid != null) {
            return cachedFluid;
        }
        Fluid resolved = ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(fluidId));
        this.cachedFluidId = fluidId;
        this.cachedFluid = resolved;
        return resolved;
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

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        String fluidId = core.getBuffer().getFluidId();
        if (fluidId != null) {
            tag.putString(TAG_FLUID_ID, fluidId);
            tag.putInt(TAG_AMOUNT_MB, core.getBuffer().getAmountMb());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        String fluidId = tag.contains(TAG_FLUID_ID) ? tag.getString(TAG_FLUID_ID) : null;
        int amount = tag.getInt(TAG_AMOUNT_MB);
        core.getBuffer().setState(fluidId, amount, 0.0);
    }

    private final class PipeFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            String fluidId = core.getBuffer().getFluidId();
            if (fluidId == null || core.getBuffer().getAmountMb() <= 0) {
                return FluidStack.EMPTY;
            }
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(fluidId));
            return fluid == null ? FluidStack.EMPTY : new FluidStack(fluid, core.getBuffer().getAmountMb());
        }

        @Override
        public int getTankCapacity(int tank) {
            return FluidPipeCore.PIPE_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return !stack.isEmpty();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(resource.getFluid());
            if (key == null) {
                return 0;
            }
            int filled = core.getBuffer().fill(key.toString(), resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChanged();
            }
            return filled;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            ResourceLocation key = ForgeRegistries.FLUIDS.getKey(resource.getFluid());
            String currentId = core.getBuffer().getFluidId();
            if (key == null || currentId == null || !currentId.equals(key.toString())) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            String currentId = core.getBuffer().getFluidId();
            if (currentId == null) {
                return FluidStack.EMPTY;
            }
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(currentId));
            if (fluid == null) {
                return FluidStack.EMPTY;
            }
            int drained = core.getBuffer().drain(maxDrain, action.simulate());
            if (drained > 0 && action.execute()) {
                setChanged();
            }
            return drained > 0 ? new FluidStack(fluid, drained) : FluidStack.EMPTY;
        }
    }
}
