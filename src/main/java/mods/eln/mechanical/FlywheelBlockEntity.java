package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * BlockEntity for {@link FlywheelBlock}, contributing high inertia ({@value FlywheelCore#DEFAULT_FLYWHEEL_MASS})
 * and flinging/damaging entities that come too close at high angular velocity.
 */
public class FlywheelBlockEntity extends SimpleShaftBlockEntity {
    private final FlywheelCore core = new FlywheelCore();

    public FlywheelBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.FLYWHEEL_BLOCK_ENTITY.get(), pos, state);
    }

    public FlywheelCore getCore() {
        return core;
    }

    @Override
    public double getShaftMass() {
        return core.getShaftMass();
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(FlywheelBlock.FACING);
        return List.of(
                fromMcDirection(facing.getClockWise()),
                fromMcDirection(facing.getCounterClockWise())
        );
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FlywheelBlockEntity entity) {
        SimpleShaftBlockEntity.serverTick(level, pos, state, entity);
        if (level.isClientSide() || !entity.core.tickTimer(0.05)) {
            return;
        }
        double rads = entity.getShaftNetwork().getRads();
        if (!entity.core.shouldFling(rads)) {
            return;
        }

        AABB box = new AABB(pos).inflate(1.0);
        List<Entity> nearby = level.getEntitiesOfClass(Entity.class, box);
        if (nearby.isEmpty()) {
            return;
        }

        double yTol = entity.core.getYTolerance();
        double xzTol = entity.core.getXzTolerance();
        double mag = entity.core.computeFlingMagnitude(rads);
        int dmg = entity.core.computeFlingDamage(rads);
        Direction facing = state.getValue(FlywheelBlock.FACING);

        double vx = (facing.getAxis() == Direction.Axis.X) ? mag : 0.0;
        double vy = mag * 0.1;
        double vz = (facing.getAxis() == Direction.Axis.Z) ? mag : 0.0;

        for (Entity target : nearby) {
            double dx = Math.abs(target.getX() - (pos.getX() + 0.5));
            double dy = Math.abs(target.getY() - (pos.getY() + 1.0));
            double dz = Math.abs(target.getZ() - (pos.getZ() + 0.5));
            if (dy > yTol || dx > xzTol || dz > xzTol) {
                continue;
            }
            if (!(target instanceof Player player && player.isCreative())) {
                target.push(vx, vy, vz);
                target.hurtMarked = true;
            }
            if (dmg > 0) {
                target.hurt(level.damageSources().generic(), (float) dmg);
            }
        }
    }
}
