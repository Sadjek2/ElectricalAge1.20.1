package mods.eln.node;

import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.core.ModRegistries;
import mods.eln.sim.FuelGeneratorLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity for the ported ElectricalAge Fuel Generator (50V / 200V).
 * Bridges {@link FuelGeneratorLogic} with {@link WorldCircuitManager} and NBT persistence.
 */
public class FuelGeneratorBlockEntity extends ElnNodeBlockEntity {
    private static final String TAG_TANK_LEVEL = "ElnTankLevel";
    private static final String TAG_RUNNING = "ElnRunning";
    private static final String TAG_GRACE = "ElnGracePeriod";
    private static final int SOUND_INTERVAL_TICKS = 45;

    private final FuelGeneratorLogic logic;
    private int soundCooldownTicks = 0;

    public FuelGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.FUEL_GENERATOR_BLOCK_ENTITY.get(), pos, state);
        FuelGeneratorLogic.Tier tier = state.getBlock() instanceof FuelGeneratorBlock block
                ? block.getTier()
                : FuelGeneratorLogic.Tier.LV_50V;
        this.logic = new FuelGeneratorLogic(tier);
    }

    public FuelGeneratorLogic.Tier getTier() {
        return logic.getTier();
    }

    public double getTankLevel() {
        return logic.getTankLevel();
    }

    public boolean isRunning() {
        return logic.isRunning();
    }

    public boolean tryAddFuelBucket() {
        if (logic.tryAddFuelBucket()) {
            setChanged();
            return true;
        }
        return false;
    }

    public boolean tryAddFuelFraction(double fraction) {
        if (logic.tryAddFuelFraction(fraction)) {
            setChanged();
            return true;
        }
        return false;
    }

    public boolean toggleRunning() {
        boolean running = logic.toggle();
        syncPoweredBlockState();
        setChanged();
        return running;
    }

    @Override
    public ElnNodeKind getNodeKind() {
        return ElnNodeKind.GENERATOR;
    }

    @Override
    public boolean isSourceActive() {
        return logic.isRunning();
    }

    @Override
    public double getSourceVoltage() {
        return logic.getOutputVoltage();
    }

    @Override
    public double getSourceInternalResistance() {
        return logic.getTier().internalResistance;
    }

    @Override
    public void applySimulationResult(double newVoltage, double newCurrent, double newPower, double dtSeconds) {
        boolean wasRunning = logic.isRunning();
        logic.tick(dtSeconds, newPower, newVoltage);
        super.applySimulationResult(newVoltage, newCurrent, newPower, dtSeconds);

        if (wasRunning != logic.isRunning()) {
            syncPoweredBlockState();
            setChanged();
        }

        if (level != null && !level.isClientSide() && logic.isRunning()) {
            soundCooldownTicks++;
            if (soundCooldownTicks >= SOUND_INTERVAL_TICKS) {
                soundCooldownTicks = 0;
                float pitch = (float) (0.85 + 0.35 * Math.min(1.0, newVoltage / logic.getTier().maxVoltage));
                level.playSound(
                        null,
                        worldPosition,
                        ModRegistries.FUEL_GENERATOR_SOUND.get(),
                        SoundSource.BLOCKS,
                        0.22f,
                        pitch
                );
            }
        } else {
            soundCooldownTicks = 0;
        }
    }

    private void syncPoweredBlockState() {
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            if (state.hasProperty(FuelGeneratorBlock.POWERED)
                    && state.getValue(FuelGeneratorBlock.POWERED) != logic.isRunning()) {
                level.setBlock(worldPosition, state.setValue(FuelGeneratorBlock.POWERED, logic.isRunning()), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_TANK_LEVEL, logic.getTankLevel());
        tag.putBoolean(TAG_RUNNING, logic.isRunning());
        tag.putDouble(TAG_GRACE, logic.getVoltageGracePeriod());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_TANK_LEVEL)) {
            logic.setTankLevel(tag.getDouble(TAG_TANK_LEVEL));
        }
        if (tag.contains(TAG_RUNNING)) {
            logic.setRunning(tag.getBoolean(TAG_RUNNING));
        }
        if (tag.contains(TAG_GRACE)) {
            logic.setVoltageGracePeriod(tag.getDouble(TAG_GRACE));
        }
    }
}
