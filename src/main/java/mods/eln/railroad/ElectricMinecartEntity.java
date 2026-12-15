package mods.eln.railroad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Electric Minecart entity ({@code railroad/EntityElectricMinecart.kt} in 1.7.10).
 * Charges its 10 kJ buffer from {@link UnderTrackPowerBlockEntity} or {@link OverheadLinesBlockEntity}
 * and propels itself along rails using stored electrical energy.
 */
public class ElectricMinecartEntity extends AbstractMinecart {
    private static final String TAG_ENERGY_BUFFER_J = "ElnEnergyBufferJ";
    private static final double PROPULSION_ACCEL = 0.06;

    private final ElectricMinecartCore core = new ElectricMinecartCore();

    public ElectricMinecartEntity(EntityType<? extends ElectricMinecartEntity> type, Level level) {
        super(type, level);
    }

    public ElectricMinecartEntity(Level level, double x, double y, double z) {
        super(RailroadRegistries.ELECTRIC_MINECART_ENTITY.get(), level, x, y, z);
    }

    public ElectricMinecartCore getCore() {
        return core;
    }

    @Override
    public Type getMinecartType() {
        return Type.RIDEABLE;
    }

    @Override
    protected Item getDropItem() {
        return RailroadRegistries.ELECTRIC_MINECART_ITEM.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) {
            BlockPos pos = blockPosition();
            double supplyVoltage = findSupplyVoltage(pos);
            if (supplyVoltage > 0.0) {
                core.chargeFromVoltage(supplyVoltage, 0.05);
            }
        }
    }

    private double findSupplyVoltage(BlockPos pos) {
        BlockEntity below = level().getBlockEntity(pos.below());
        if (below instanceof UnderTrackPowerBlockEntity underTrack) {
            return Math.abs(underTrack.getElectricalLoad().getVoltage());
        }
        for (int dy = 1; dy <= 2; dy++) {
            BlockEntity above = level().getBlockEntity(pos.above(dy));
            if (above instanceof OverheadLinesBlockEntity overhead) {
                return Math.abs(overhead.getElectricalLoad().getVoltage());
            }
        }
        return 0.0;
    }

    @Override
    protected void moveAlongTrack(BlockPos pos, BlockState state) {
        super.moveAlongTrack(pos, state);
        if (level().isClientSide() || core.getEnergyBufferJ() <= 0.0) {
            return;
        }
        Vec3 motion = getDeltaMovement();
        double horizSpeed = Math.hypot(motion.x, motion.z);
        if (horizSpeed > 0.01) {
            double factor = core.consumePropulsionEnergy();
            if (factor > 0.0) {
                double boost = PROPULSION_ACCEL * factor;
                setDeltaMovement(
                        motion.x + (motion.x / horizSpeed) * boost,
                        motion.y,
                        motion.z + (motion.z / horizSpeed) * boost
                );
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_ENERGY_BUFFER_J)) {
            core.setEnergyBufferJ(tag.getDouble(TAG_ENERGY_BUFFER_J));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble(TAG_ENERGY_BUFFER_J, core.getEnergyBufferJ());
    }
}
