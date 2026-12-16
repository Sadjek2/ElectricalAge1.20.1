package mods.eln.advanced;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.node.WorldExplosion;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sound.SoundRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * {@link BlockEntity} for {@link TurretBlock}. Targets nearby {@link Monster}s.
 */
public class TurretBlockEntity extends BlockEntity implements IElnElectricalNode {
    private static final String TAG_ENERGY = "BufferJ";
    private static final double RANGE_BLOCKS = 16.0;
    private static final float SHOT_DAMAGE = 8.0F;

    private final TurretCore core = new TurretCore();

    public TurretBlockEntity(BlockPos pos, BlockState state) {
        super(AdvancedRegistries.TURRET_BLOCK_ENTITY.get(), pos, state);
    }

    public TurretCore getCore() {
        return core;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TurretBlockEntity be) {
        if (level.isClientSide() || be.core.isDestroyed()) {
            return;
        }
        AABB box = new AABB(pos).inflate(RANGE_BLOCKS);
        List<Monster> targets = level.getEntitiesOfClass(Monster.class, box, m -> m.isAlive() && !m.isRemoved());
        if (targets.isEmpty()) {
            return;
        }
        targets.sort(Comparator.comparingDouble(m -> m.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)));
        Monster target = targets.get(0);
        if (be.core.tryFire(0.5)) {
            target.hurt(level.damageSources().magic(), SHOT_DAMAGE);
            level.playSound(null, pos, SoundRegistries.TURRET_FIRE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            be.setChanged();
        }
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
        return state.getBlock() instanceof TurretBlock block && block.canConnectOnFace(state, level, worldPosition, direction);
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getPortLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (level != null) {
            core.setDestructible(new WorldExplosion(level, worldPosition, "Defence Turret").machineExplosion());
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
        tag.putDouble(TAG_ENERGY, core.getBufferedEnergyJ());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_ENERGY)) {
            core.setBufferedEnergyJ(tag.getDouble(TAG_ENERGY));
        }
    }
}
