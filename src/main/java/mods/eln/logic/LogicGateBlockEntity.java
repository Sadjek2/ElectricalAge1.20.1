package mods.eln.logic;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BlockEntity} for all {@link LogicGateBlock} variants, connecting
 * {@link LogicGateCore} ports to {@link WorldCircuitManager}.
 */
public class LogicGateBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_OUTPUT_HIGH = "OutputHigh";
    private static final String TAG_PREV_CLK = "PrevClkHigh";
    private static final String TAG_OSC_TIMER = "OscTimer";

    private final LogicGateType gateType;
    private final LogicGateCore core;

    public LogicGateBlockEntity(BlockPos pos, BlockState state) {
        this(resolveType(state), pos, state);
    }

    private LogicGateBlockEntity(LogicGateType type, BlockPos pos, BlockState state) {
        super(LogicRegistries.getGateBlockEntityType(type), pos, state);
        this.gateType = type;
        this.core = new LogicGateCore(type);
    }

    private static LogicGateType resolveType(BlockState state) {
        if (state != null && state.getBlock() instanceof LogicGateBlock block) {
            return block.getGateType();
        }
        return LogicGateType.NOT_GATE;
    }

    public LogicGateType getGateType() {
        return gateType;
    }

    public LogicGateCore getCore() {
        return core;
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
    public BlockPos getNodePos() {
        return getBlockPos();
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        return getElectricalLoadForDirection(direction) != null;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        BlockState state = getBlockState();
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        if (direction == forward) {
            return core.getOutputLoad();
        }
        if (gateType.isTwoInput()) {
            Direction left = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT);
            Direction right = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT);
            if (direction == left) {
                return core.getInputALoad();
            }
            if (direction == right) {
                return core.getInputBLoad();
            }
            return null;
        }
        Direction backward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
        if (direction == backward) {
            return core.getInputALoad();
        }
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
        if (level == null || level.isClientSide()) {
            return;
        }
        boolean high = core.step(dtSeconds);
        BlockState state = getBlockState();
        if (state.hasProperty(LogicGateBlock.LIT) && state.getValue(LogicGateBlock.LIT) != high) {
            level.setBlock(worldPosition, state.setValue(LogicGateBlock.LIT, high), Block.UPDATE_ALL);
        }
        setChanged();
    }

    public String describe() {
        return "LogicGate(" + gateType.getId() + ")@" + worldPosition.toShortString();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(TAG_OUTPUT_HIGH, core.isOutputHigh());
        tag.putBoolean(TAG_PREV_CLK, core.isPrevClockHigh());
        tag.putDouble(TAG_OSC_TIMER, core.getOscillatorTimer());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        core.setOutputHigh(tag.getBoolean(TAG_OUTPUT_HIGH));
        core.setPrevClockHigh(tag.getBoolean(TAG_PREV_CLK));
        core.setOscillatorTimer(tag.getDouble(TAG_OSC_TIMER));
    }
}
