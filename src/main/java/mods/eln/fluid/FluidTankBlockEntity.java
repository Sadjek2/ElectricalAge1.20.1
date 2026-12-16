package mods.eln.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link FluidTankBlock}, exposing a 16,000 mB Forge {@link FluidTank}.
 */
public class FluidTankBlockEntity extends BlockEntity {
    public static final int CAPACITY_MB = 16_000;
    private static final String TAG_TANK = "FluidTank";
    private static final String TAG_AUTO_OUTPUT = "AutoOutput";
    private static final String TAG_AUTO_OUTPUT_MASK = "AutoOutputMask";

    private int autoOutputMask = 0;

    private final FluidTank tank = new FluidTank(CAPACITY_MB) {
        @Override
        protected void onContentsChanged() {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    };

    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> tank);

    public FluidTankBlockEntity(BlockPos pos, BlockState state) {
        super(FluidRegistries.FLUID_TANK_BLOCK_ENTITY.get(), pos, state);
    }

    public FluidTank getTank() {
        return tank;
    }

    public boolean isAutoOutput() {
        return autoOutputMask != 0;
    }

    public boolean isAutoOutput(Direction face) {
        return face != null && (autoOutputMask & (1 << face.ordinal())) != 0;
    }

    public boolean toggleAutoOutput(Direction face) {
        int bit = 1 << face.ordinal();
        this.autoOutputMask ^= bit;
        setChanged();
        return (this.autoOutputMask & bit) != 0;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidTankBlockEntity tankBe) {
        if (level.isClientSide() || tankBe.autoOutputMask == 0 || tankBe.tank.getFluidAmount() <= 0) {
            return;
        }
        for (Direction dir : Direction.values()) {
            if (!tankBe.isAutoOutput(dir)) {
                continue;
            }
            if (tankBe.tank.getFluidAmount() <= 0) {
                break;
            }
            BlockEntity neighborBe = level.getBlockEntity(pos.relative(dir));
            if (neighborBe == null || neighborBe instanceof FluidTankBlockEntity) {
                continue;
            }
            neighborBe.getCapability(ForgeCapabilities.FLUID_HANDLER, dir.getOpposite()).ifPresent(target -> {
                int maxPush = FluidPipeCore.MAX_TRANSFER_MB_PER_TICK;
                if (neighborBe instanceof FluidPipeBlockEntity pipeBe) {
                    int pipeCapMargin = FluidPipeCore.AUTO_OUTPUT_PIPE_CAP_MB - pipeBe.getCore().getBuffer().getAmountMb();
                    if (pipeCapMargin <= 0) {
                        return;
                    }
                    maxPush = Math.min(maxPush, pipeCapMargin);
                }
                FluidStack toPush = tankBe.tank.drain(maxPush, IFluidHandler.FluidAction.SIMULATE);
                if (toPush.isEmpty()) {
                    return;
                }
                int filled = target.fill(toPush, IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    tankBe.tank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                    tankBe.setChanged();
                }
            });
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
        fluidCap = LazyOptional.of(() -> tank);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCap.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        CompoundTag tankTag = new CompoundTag();
        tank.writeToNBT(tankTag);
        tag.put(TAG_TANK, tankTag);
        tag.putInt(TAG_AUTO_OUTPUT_MASK, autoOutputMask);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TANK)) {
            tank.readFromNBT(tag.getCompound(TAG_TANK));
        }
        if (tag.contains(TAG_AUTO_OUTPUT_MASK)) {
            this.autoOutputMask = tag.getInt(TAG_AUTO_OUTPUT_MASK);
        } else if (tag.getBoolean(TAG_AUTO_OUTPUT)) {
            this.autoOutputMask = 0b111111;
        } else {
            this.autoOutputMask = 0;
        }
    }
}
