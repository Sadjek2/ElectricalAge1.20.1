package mods.eln.mechanical;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * BlockEntity for {@link ClutchBlock}, bridging {@link ClutchCore} with both
 * {@link ShaftNetwork} (left/right shafts) and {@link WorldCircuitManager} (front/back 0–5 V signal).
 */
public class ClutchBlockEntity extends BlockEntity implements ShaftElement, IElnElectricalNode {
    public static final double CLUTCH_SHAFT_MASS = 5.0;
    private static final String TAG_WEAR = "ElnClutchWear";
    private static final String TAG_PIN = "ElnClutchPin";
    private static final String TAG_LEFT_RADS = "ElnClutchLeftRads";
    private static final String TAG_RIGHT_RADS = "ElnClutchRightRads";

    private final ClutchCore core = new ClutchCore();
    private boolean destructing = false;
    private boolean exploded = false;
    private double pendingLeftRads = 0.0;
    private double pendingRightRads = 0.0;

    public ClutchBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.CLUTCH_BLOCK_ENTITY.get(), pos, state);
    }

    public ClutchCore getCore() {
        return core;
    }

    public void disconnectFromShaftNetworks() {
        if (destructing) {
            return;
        }
        this.destructing = true;
        core.getLeftShaft().disconnectShaft(this);
        core.getRightShaft().disconnectShaft(this);
    }

    @Override
    public boolean isInternalShaftCoupled() {
        return false;
    }

    private Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(ClutchBlock.FACING) ? state.getValue(ClutchBlock.FACING) : Direction.NORTH;
    }

    // --- ShaftElement ---

    @Override
    public double getShaftMass() {
        return CLUTCH_SHAFT_MASS;
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getFacing();
        return List.of(
                SimpleShaftBlockEntity.fromMcDirection(facing.getClockWise()),
                SimpleShaftBlockEntity.fromMcDirection(facing.getCounterClockWise())
        );
    }

    @Override
    public ShaftNetwork getShaft(ShaftDirection dir) {
        Direction mcDir = SimpleShaftBlockEntity.toMcDirection(dir);
        Direction facing = getFacing();
        if (mcDir == facing.getClockWise()) {
            return core.getLeftShaft();
        }
        if (mcDir == facing.getCounterClockWise()) {
            return core.getRightShaft();
        }
        return null;
    }

    @Override
    public void setShaft(ShaftDirection dir, ShaftNetwork net) {
        if (net == null) {
            return;
        }
        Direction mcDir = SimpleShaftBlockEntity.toMcDirection(dir);
        Direction facing = getFacing();
        if (mcDir == facing.getClockWise()) {
            core.setLeftShaft(net);
        } else if (mcDir == facing.getCounterClockWise()) {
            core.setRightShaft(net);
        }
    }

    @Override
    public ShaftElement getNeighborElement(ShaftDirection dir) {
        if (level == null || (level.getServer() != null && !level.getServer().isRunning())) {
            return null;
        }
        BlockPos neighborPos = worldPosition.relative(SimpleShaftBlockEntity.toMcDirection(dir));
        if (!level.isLoaded(neighborPos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(neighborPos);
        return be instanceof ShaftElement element ? element : null;
    }

    @Override
    public boolean isShaftElementDestructing() {
        return destructing || isRemoved();
    }

    @Override
    public void onShaftExplode() {
        if (exploded || level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        exploded = true;
        destructing = true;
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
        Direction facing = getFacing();
        if (direction == facing || direction == facing.getOpposite()) {
            return core.getElectricalCmdLoad();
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
    public void preSimulatorStep(double dtSeconds) {
        if (level != null && !level.isClientSide()) {
            long gameTime = level.getGameTime();
            core.getLeftShaft().tick(gameTime, this);
            core.getRightShaft().tick(gameTime, this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            destructing = false;
            Direction facing = getFacing();
            ShaftDirection leftDir = SimpleShaftBlockEntity.fromMcDirection(facing.getClockWise());
            ShaftDirection rightDir = SimpleShaftBlockEntity.fromMcDirection(facing.getCounterClockWise());

            ShaftNetwork left = new ShaftNetwork(this, leftDir);
            left.loadState(pendingLeftRads);
            core.setLeftShaft(left);
            left.connectShaft(this, leftDir, false);
            pendingLeftRads = 0.0;

            ShaftNetwork right = new ShaftNetwork(this, rightDir);
            right.loadState(pendingRightRads);
            core.setRightShaft(right);
            right.connectShaft(this, rightDir, false);
            pendingRightRads = 0.0;

            WorldCircuitManager.register(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
            if (level.getServer() != null && !level.getServer().isRunning()) {
                destructing = true;
            } else {
                disconnectFromShaftNetworks();
            }
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
            if (level.getServer() != null && !level.getServer().isRunning()) {
                destructing = true;
            } else {
                disconnectFromShaftNetworks();
            }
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_WEAR, core.getWear());
        tag.putBoolean(TAG_PIN, core.isPinEngaged());
        double leftRads = pendingLeftRads > 0.0 ? pendingLeftRads : core.getLeftShaft().getRads();
        double rightRads = pendingRightRads > 0.0 ? pendingRightRads : core.getRightShaft().getRads();
        tag.putDouble(TAG_LEFT_RADS, leftRads);
        tag.putDouble(TAG_RIGHT_RADS, rightRads);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_WEAR)) {
            core.setWear(tag.getDouble(TAG_WEAR));
        }
        core.setPinEngaged(tag.getBoolean(TAG_PIN));
        if (tag.contains(TAG_LEFT_RADS)) {
            pendingLeftRads = tag.getDouble(TAG_LEFT_RADS);
        }
        if (tag.contains(TAG_RIGHT_RADS)) {
            pendingRightRads = tag.getDouble(TAG_RIGHT_RADS);
        }
    }
}
