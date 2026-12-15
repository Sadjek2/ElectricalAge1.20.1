package mods.eln.railroad;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.Resistor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link UnderTrackPowerBlock}, participating in {@link WorldCircuitManager}.
 */
public class UnderTrackPowerBlockEntity extends BlockEntity implements IElnElectricalNode {
    public static final double DEFAULT_SERIES_RESISTANCE_OHM = 0.05;

    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final Resistor pullDown;

    public UnderTrackPowerBlockEntity(BlockPos pos, BlockState state) {
        super(RailroadRegistries.UNDER_TRACK_POWER_BLOCK_ENTITY.get(), pos, state);
        this.electricalLoad.setSerialResistance(DEFAULT_SERIES_RESISTANCE_OHM);
        this.pullDown = new Resistor(electricalLoad, null).pullDown();
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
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
        return direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? electricalLoad : null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        simulator.addElectricalLoad(electricalLoad);
        simulator.addElectricalComponent(pullDown);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        simulator.removeElectricalComponent(pullDown);
        simulator.removeElectricalLoad(electricalLoad);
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
}
