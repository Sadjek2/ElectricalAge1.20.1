package mods.eln.integration;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for {@link FeConverterBlock}, bridging {@link FeConverterCore}
 * with {@link WorldCircuitManager} (ELN) and {@link ForgeCapabilities#ENERGY} (FE).
 */
public class FeConverterBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_MODE = "Mode";
    private static final String TAG_STORED_FE = "StoredFe";
    private static final String TAG_TEMP = "Temp";

    private final FeConverterCore core = new FeConverterCore();

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = core.receiveEnergy(maxReceive, simulate);
            if (!simulate && accepted > 0) {
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int extracted = core.extractEnergy(maxExtract, simulate);
            if (!simulate && extracted > 0) {
                setChanged();
            }
            return extracted;
        }

        @Override
        public int getEnergyStored() {
            return core.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return core.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return core.canExtractFe();
        }

        @Override
        public boolean canReceive() {
            return core.canReceiveFe();
        }
    };

    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energyStorage);

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case FeConverterMenu.IDX_MODE -> core.getMode().getId();
                case FeConverterMenu.IDX_FE_LO -> core.getEnergyStored() & 0xFFFF;
                case FeConverterMenu.IDX_FE_HI -> (core.getEnergyStored() >>> 16) & 0xFFFF;
                case FeConverterMenu.IDX_MAX_FE_LO -> core.getMaxEnergyStored() & 0xFFFF;
                case FeConverterMenu.IDX_MAX_FE_HI -> (core.getMaxEnergyStored() >>> 16) & 0xFFFF;
                case FeConverterMenu.IDX_VOLTAGE_LO -> FeConverterMenu.packLow((float) core.getPortVoltageV());
                case FeConverterMenu.IDX_VOLTAGE_HI -> FeConverterMenu.packHigh((float) core.getPortVoltageV());
                case FeConverterMenu.IDX_POWER_LO -> FeConverterMenu.packLow((float) core.getLastPowerW());
                case FeConverterMenu.IDX_POWER_HI -> FeConverterMenu.packHigh((float) core.getLastPowerW());
                case FeConverterMenu.IDX_TEMP_LO -> FeConverterMenu.packLow((float) core.getTemperatureCelsius());
                case FeConverterMenu.IDX_TEMP_HI -> FeConverterMenu.packHigh((float) core.getTemperatureCelsius());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return FeConverterMenu.DATA_COUNT;
        }
    };

    public FeConverterBlockEntity(BlockPos pos, BlockState state) {
        super(IntegrationRegistries.FE_CONVERTER_BLOCK_ENTITY.get(), pos, state);
    }

    public FeConverterCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public void setMode(FeConverterMode mode) {
        if (mode != null && core.getMode() != mode) {
            core.setMode(mode);
            setChanged();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FeConverterBlockEntity be) {
        if (level.isClientSide() || be.core.isDestroyed()) {
            return;
        }
        if (be.core.getMode() == FeConverterMode.ELN_TO_FE && be.core.getEnergyStored() > 0) {
            be.pushFeToNeighbors(level, pos, state);
        }
    }

    private void pushFeToNeighbors(Level level, BlockPos pos, BlockState state) {
        Direction elnPort = state.hasProperty(FeConverterBlock.FACING)
                ? state.getValue(FeConverterBlock.FACING).getOpposite()
                : Direction.SOUTH;
        int remainingBudget = Math.min(core.getEnergyStored(), core.getMaxFeIoPerTick());
        if (remainingBudget <= 0) {
            return;
        }
        for (Direction dir : Direction.values()) {
            if (dir == elnPort) {
                continue;
            }
            BlockEntity neighbor = level.getBlockEntity(pos.relative(dir));
            if (neighbor == null) {
                continue;
            }
            LazyOptional<IEnergyStorage> cap = neighbor.getCapability(ForgeCapabilities.ENERGY, dir.getOpposite());
            if (!cap.isPresent()) {
                continue;
            }
            IEnergyStorage target = cap.orElse(null);
            if (target == null || !target.canReceive()) {
                continue;
            }
            int accepted = target.receiveEnergy(remainingBudget, false);
            if (accepted > 0) {
                core.extractEnergy(accepted, false);
                remainingBudget -= accepted;
                setChanged();
                if (remainingBudget <= 0) {
                    break;
                }
            }
        }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            BlockState state = getBlockState();
            Direction elnPort = state.hasProperty(FeConverterBlock.FACING)
                    ? state.getValue(FeConverterBlock.FACING).getOpposite()
                    : Direction.SOUTH;
            if (side == null || side != elnPort) {
                return energyCap.cast();
            }
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energyCap = LazyOptional.of(() -> energyStorage);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.fe_converter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FeConverterMenu(containerId, playerInventory, this);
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
        if (state.getBlock() instanceof FeConverterBlock block) {
            return block.canConnectOnFace(state, level, worldPosition, direction);
        }
        return false;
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
        if (level != null && !level.isClientSide()) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "FE Converter").machineExplosion());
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
        tag.putInt(TAG_MODE, core.getMode().getId());
        tag.putDouble(TAG_STORED_FE, core.getStoredFeExact());
        tag.putDouble(TAG_TEMP, core.getRelativeTemperatureC());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_MODE)) {
            core.setMode(FeConverterMode.fromId(tag.getInt(TAG_MODE)));
        }
        if (tag.contains(TAG_STORED_FE)) {
            core.setStoredFe(tag.getDouble(TAG_STORED_FE));
        }
        if (tag.contains(TAG_TEMP)) {
            core.setRelativeTemperatureC(tag.getDouble(TAG_TEMP));
        }
    }
}
