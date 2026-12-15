package mods.eln.entity;

import mods.eln.blocks.CopperCableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/**
 * Replicator hostile mob ({@code entity/ReplicatorEntity.kt} in 1.7.10).
 * Hunts players, villagers, and copper cables to feed its hunger and replicate.
 */
public class ReplicatorEntity extends Monster {
    private static final String TAG_HUNGER = "ElnHunger";
    private static final double CABLE_ENERGY_VALUE_J = 2000.0;

    private final ReplicatorCore core;

    public ReplicatorEntity(EntityType<? extends ReplicatorEntity> type, Level level) {
        super(type, level);
        this.core = new ReplicatorCore((Math.random() - 0.5) * 0.3);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    public ReplicatorCore getCore() {
        return core;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, false));
        this.goalSelector.addGoal(2, new EatCableGoal(this));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(
                this, ReplicatorEntity.class, 10, true, false,
                target -> core.canCannibalize() && target != this
        ));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof ReplicatorEntity other) {
            core.onCannibalAttack(other.getCore());
        }
        return super.doHurtTarget(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        core.tickHunger(0.05);

        if (core.isStarving() && random.nextFloat() < 0.01f) {
            hurt(damageSources().starve(), 1.0f);
        }
        if (core.canHeal() && getHealth() < getMaxHealth() && random.nextFloat() < 0.005f) {
            heal(1.0f);
        }
        if (core.shouldDuplicate()) {
            core.onDuplicateReset();
            ReplicatorEntity child = EntityRegistries.REPLICATOR.get().create(level());
            if (child != null) {
                child.moveTo(getX(), getY(), getZ(), getYRot(), 0.0f);
                child.getCore().setHunger(0.0);
                level().addFreshEntity(child);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble(TAG_HUNGER, core.getHunger());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_HUNGER)) {
            core.setHunger(tag.getDouble(TAG_HUNGER));
        }
    }

    private static final class EatCableGoal extends Goal {
        private final ReplicatorEntity mob;
        private BlockPos targetCable;
        private int cooldownTicks = 0;

        private EatCableGoal(ReplicatorEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (cooldownTicks > 0) {
                cooldownTicks--;
                return false;
            }
            if (mob.getCore().getHunger() < 0.1) {
                return false;
            }
            BlockPos origin = mob.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-6, -2, -6), origin.offset(6, 2, 6))) {
                BlockState state = mob.level().getBlockState(pos);
                if (state.getBlock() instanceof CopperCableBlock) {
                    this.targetCable = pos.immutable();
                    return true;
                }
            }
            cooldownTicks = 20;
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return targetCable != null
                    && mob.level().getBlockState(targetCable).getBlock() instanceof CopperCableBlock
                    && mob.distanceToSqr(targetCable.getX() + 0.5, targetCable.getY() + 0.5, targetCable.getZ() + 0.5) <= 64.0;
        }

        @Override
        public void tick() {
            if (targetCable == null) {
                return;
            }
            double distSq = mob.distanceToSqr(targetCable.getX() + 0.5, targetCable.getY() + 0.5, targetCable.getZ() + 0.5);
            if (distSq > 2.25) {
                mob.getNavigation().moveTo(targetCable.getX() + 0.5, targetCable.getY(), targetCable.getZ() + 0.5, 1.0);
            } else {
                if (mob.level().destroyBlock(targetCable, false)) {
                    mob.getCore().consumeEnergy(CABLE_ENERGY_VALUE_J);
                }
                targetCable = null;
                cooldownTicks = 40;
            }
        }
    }
}
