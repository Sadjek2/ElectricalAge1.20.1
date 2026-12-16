package mods.eln.mechanical;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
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
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * BlockEntity for {@link TachometerBlock}, measuring shaft angular velocity and outputting
 * a {@code 0–5 V} signal to {@link WorldCircuitManager} ({@link IElnElectricalNode}).
 */
public class TachometerBlockEntity extends SimpleShaftBlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_MIN_RADS = "minRads";
    private static final String TAG_MAX_RADS = "maxRads";

    private final TachometerCore core = new TachometerCore();

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case TachometerMenu.IDX_MIN_LO -> TachometerMenu.packLow((float) core.getMinRads());
                case TachometerMenu.IDX_MIN_HI -> TachometerMenu.packHigh((float) core.getMinRads());
                case TachometerMenu.IDX_MAX_LO -> TachometerMenu.packLow((float) core.getMaxRads());
                case TachometerMenu.IDX_MAX_HI -> TachometerMenu.packHigh((float) core.getMaxRads());
                case TachometerMenu.IDX_RADS_LO -> TachometerMenu.packLow((float) getShaftNetwork().getRads());
                case TachometerMenu.IDX_RADS_HI -> TachometerMenu.packHigh((float) getShaftNetwork().getRads());
                case TachometerMenu.IDX_VOLT_LO -> TachometerMenu.packLow((float) core.getLastOutputVoltage());
                case TachometerMenu.IDX_VOLT_HI -> TachometerMenu.packHigh((float) core.getLastOutputVoltage());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return TachometerMenu.DATA_COUNT;
        }
    };

    public TachometerBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.TACHOMETER_BLOCK_ENTITY.get(), pos, state);
        this.core.setShaft(this.shaft);
    }

    public TachometerCore getCore() {
        return core;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public double getShaftMass() {
        return TachometerCore.DEFAULT_SHAFT_MASS;
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(TachometerBlock.FACING);
        return List.of(
                fromMcDirection(facing.getClockWise()),
                fromMcDirection(facing.getCounterClockWise())
        );
    }

    @Override
    public void setShaft(ShaftDirection dir, ShaftNetwork net) {
        super.setShaft(dir, net);
        if (core != null && net != null) {
            core.setShaft(net);
        }
    }

    @Override
    protected void initializeShaftNetwork() {
        super.initializeShaftNetwork();
        core.setShaft(this.shaft);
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
        Direction facing = getBlockState().getValue(TachometerBlock.FACING);
        return direction == facing || direction == facing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getOutputLoad() : null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return null;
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
        core.updateOutput();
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
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_MIN_RADS, core.getMinRads());
        tag.putDouble(TAG_MAX_RADS, core.getMaxRads());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_MIN_RADS) || tag.contains(TAG_MAX_RADS)) {
            double min = tag.contains(TAG_MIN_RADS) ? tag.getDouble(TAG_MIN_RADS) : TachometerCore.DEFAULT_MIN_RADS;
            double max = tag.contains(TAG_MAX_RADS) ? tag.getDouble(TAG_MAX_RADS) : TachometerCore.DEFAULT_MAX_RADS;
            core.setRange(min, max);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.tachometer");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TachometerMenu(containerId, playerInventory, this);
    }
}
