package mods.eln.mechanical;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * BlockEntity for {@link ElectricalMotorBlock}, bridging {@link ElectricalMotorCore}
 * and {@link ShaftNetwork} with {@link WorldCircuitManager} ({@link IElnElectricalNode}).
 */
public class ElectricalMotorBlockEntity extends SimpleShaftBlockEntity implements IElnElectricalNode {
    private static final String TAG_THERMAL_REL_C = "thermalRelC";

    private final ElectricalMotorCore core = new ElectricalMotorCore();

    public ElectricalMotorBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.ELECTRICAL_MOTOR_BLOCK_ENTITY.get(), pos, state);
        this.core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                onShaftExplode();
            }

            @Override
            public String describe() {
                return "ElectricalMotor@" + worldPosition;
            }
        });
        this.core.setShaft(this.shaft);
    }

    public ElectricalMotorCore getCore() {
        return core;
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(ElectricalMotorBlock.FACING);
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
        Direction facing = getBlockState().getValue(ElectricalMotorBlock.FACING);
        return direction == facing || direction == facing.getOpposite();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getWireLoad() : null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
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
        core.postSimulatorStep(dtSeconds);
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
        tag.putDouble(TAG_THERMAL_REL_C, core.getTemperatureC() - PhysicalConstant.ambientTemperatureCelsius);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_THERMAL_REL_C)) {
            core.setTemperatureC(PhysicalConstant.ambientTemperatureCelsius + tag.getDouble(TAG_THERMAL_REL_C));
        }
    }
}
