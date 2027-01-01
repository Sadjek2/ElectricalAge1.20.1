package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * BlockEntity for {@link SimpleShaftBlock}, bridging {@link ShaftNetwork} and {@link ShaftElement}
 * with Minecraft's block lifecycle and NBT persistence.
 */
public class SimpleShaftBlockEntity extends BlockEntity implements ShaftElement {
    public static final double DEFAULT_SHAFT_MASS = 5.0;
    private static final String TAG_SHAFT_RADS = "shaftRads";

    protected ShaftNetwork shaft = new ShaftNetwork();
    private double pendingLoadedRads = 0.0;
    private double lastSyncedRads = 0.0;
    private boolean destructing = false;
    private boolean exploded = false;

    public SimpleShaftBlockEntity(BlockPos pos, BlockState state) {
        this(MechanicalRegistries.SIMPLE_SHAFT_BLOCK_ENTITY.get(), pos, state);
    }

    protected SimpleShaftBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static Direction toMcDirection(ShaftDirection dir) {
        return switch (dir) {
            case NORTH -> Direction.NORTH;
            case SOUTH -> Direction.SOUTH;
            case EAST -> Direction.EAST;
            case WEST -> Direction.WEST;
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
        };
    }

    public static ShaftDirection fromMcDirection(Direction dir) {
        return switch (dir) {
            case NORTH -> ShaftDirection.NORTH;
            case SOUTH -> ShaftDirection.SOUTH;
            case EAST -> ShaftDirection.EAST;
            case WEST -> ShaftDirection.WEST;
            case UP -> ShaftDirection.UP;
            case DOWN -> ShaftDirection.DOWN;
        };
    }

    @Override
    public double getShaftMass() {
        return DEFAULT_SHAFT_MASS;
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(SimpleShaftBlock.FACING);
        return List.of(fromMcDirection(facing), fromMcDirection(facing.getOpposite()));
    }

    @Override
    public ShaftNetwork getShaft(ShaftDirection dir) {
        return shaft;
    }

    @Override
    public void setShaft(ShaftDirection dir, ShaftNetwork net) {
        if (net != null) {
            this.shaft = net;
        }
    }

    public ShaftNetwork getShaftNetwork() {
        return shaft;
    }

    @Override
    public ShaftElement getNeighborElement(ShaftDirection dir) {
        if (level == null || (level.getServer() != null && !level.getServer().isRunning())) {
            return null;
        }
        BlockPos neighborPos = worldPosition.relative(toMcDirection(dir));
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
        disconnectFromShaftNetwork();
        level.explode(
                null,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5,
                2.0f,
                Level.ExplosionInteraction.BLOCK
        );
    }

    @Override
    public void needPublish() {
        setChanged();
    }

    protected void initializeShaftNetwork() {
        List<ShaftDirection> connectivity = getShaftConnectivity();
        shaft = new ShaftNetwork(this, connectivity);
        shaft.loadState(pendingLoadedRads);
        for (ShaftDirection dir : connectivity) {
            shaft.connectShaft(this, dir, false);
        }
    }

    protected void disconnectFromShaftNetwork() {
        if (destructing) {
            return;
        }
        destructing = true;
        if (level != null && level.getServer() != null && !level.getServer().isRunning()) {
            shaft = null;
            return;
        }
        if (shaft != null) {
            shaft.disconnectShaft(this);
        }
    }

    public void refreshShaftConnections() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        double currentRads = shaft != null ? shaft.getRads() : 0.0;
        if (shaft != null) {
            shaft.disconnectShaft(this);
        }
        destructing = false;
        pendingLoadedRads = currentRads;
        initializeShaftNetwork();
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            destructing = false;
            initializeShaftNetwork();
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            disconnectFromShaftNetwork();
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            disconnectFromShaftNetwork();
        }
        super.onChunkUnloaded();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SimpleShaftBlockEntity be) {
        if (level.isClientSide() || be.shaft == null) {
            return;
        }
        be.shaft.tick(level.getGameTime(), be);
        double rads = be.shaft.getRads();
        if (Math.abs(rads - be.lastSyncedRads) >= 0.05 || (rads == 0.0 && be.lastSyncedRads != 0.0)) {
            be.lastSyncedRads = rads;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public double getRenderRads() {
        return shaft != null ? shaft.getRads() : pendingLoadedRads;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putDouble(TAG_SHAFT_RADS, getRenderRads());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_SHAFT_RADS, shaft != null ? shaft.saveState() : pendingLoadedRads);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_SHAFT_RADS)) {
            pendingLoadedRads = tag.getDouble(TAG_SHAFT_RADS);
            if (shaft != null) {
                shaft.loadState(pendingLoadedRads);
            }
        }
    }
}
