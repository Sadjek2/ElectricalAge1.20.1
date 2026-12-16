package mods.eln.relaydiode;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link DiodeBlock}, bridging {@link DiodeCore} with {@link WorldCircuitManager}.
 */
public class DiodeBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_TEMPERATURE = "ElnTemperature";
    private static final String TAG_ANODE_V = "ElnAnodeVoltage";
    private static final String TAG_CATHODE_V = "ElnCathodeVoltage";
    private static final String TAG_CONDUCTING = "ElnConducting";

    private final DiodeCore core;

    public DiodeBlockEntity(BlockPos pos, BlockState state) {
        super(RelayDiodeRegistries.DIODE_BLOCK_ENTITY.get(), pos, state);
        DiodeTier tier = state.getBlock() instanceof DiodeBlock block
                ? block.getTier()
                : DiodeTier.DIODE_10A;
        this.core = new DiodeCore(tier);
    }

    public DiodeCore getCore() {
        return core;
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
        return direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)
                || direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)) {
            return core.getAnodeLoad();
        }
        if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK)) {
            return core.getCathodeLoad();
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return core.getThermalLoad();
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        core.attachToSimulator(simulator, new mods.eln.sim.destruct.IDestructible() {
            @Override
            public void destruct() {
                if (level != null && !level.isClientSide()) {
                    WorldCircuitManager.queueDestruction(
                            level,
                            new WorldExplosion(level, worldPosition, "Diode").cableExplosion()
                    );
                }
            }

            @Override
            public String describe() {
                return "Diode at " + worldPosition;
            }
        });
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        double prevTemp = core.getTemperatureC();
        boolean prevCond = core.isConducting();
        core.postSimulatorStep(dtSeconds);
        if (Math.abs(core.getTemperatureC() - prevTemp) > 0.05 || core.isConducting() != prevCond) {
            setChanged();
        }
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
    public void setBlockState(BlockState newState) {
        BlockState oldState = getBlockState();
        super.setBlockState(newState);
        if (level != null && !level.isClientSide()
                && oldState != null
                && oldState.hasProperty(DiodeBlock.FACING)
                && newState.hasProperty(DiodeBlock.FACING)
                && oldState.getValue(DiodeBlock.FACING) != newState.getValue(DiodeBlock.FACING)) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_TEMPERATURE, core.getTemperatureC());
        tag.putDouble(TAG_ANODE_V, core.getAnodeVoltage());
        tag.putDouble(TAG_CATHODE_V, core.getCathodeVoltage());
        tag.putBoolean(TAG_CONDUCTING, core.isConducting());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TEMPERATURE)) {
            core.setTemperatureC(tag.getDouble(TAG_TEMPERATURE));
        }
        if (tag.contains(TAG_ANODE_V)) {
            core.setAnodeVoltage(tag.getDouble(TAG_ANODE_V));
        }
        if (tag.contains(TAG_CATHODE_V)) {
            core.setCathodeVoltage(tag.getDouble(TAG_CATHODE_V));
        }
        if (tag.contains(TAG_CONDUCTING)) {
            core.setConducting(tag.getBoolean(TAG_CONDUCTING));
        }
    }
}
