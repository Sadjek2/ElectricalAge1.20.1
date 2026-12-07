package mods.eln.node;

import mods.eln.core.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Minimal BlockEntity scaffold representing an electrical node in the world.
 * Stores diagnostic electrical/thermal parameters in NBT for early testing.
 */
public class ElnNodeBlockEntity extends BlockEntity {
    private static final String TAG_VOLTAGE = "ElnVoltage";
    private static final String TAG_CURRENT = "ElnCurrent";
    private static final String TAG_TEMPERATURE = "ElnTemperature";

    private double voltage = 0.0;
    private double current = 0.0;
    private double temperature = 20.0;

    public ElnNodeBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.NODE_BLOCK_ENTITY.get(), pos, state);
    }

    public double getVoltage() {
        return voltage;
    }

    public double getCurrent() {
        return current;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setDiagnostics(double voltage, double current, double temperature) {
        this.voltage = voltage;
        this.current = current;
        this.temperature = temperature;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_VOLTAGE, voltage);
        tag.putDouble(TAG_CURRENT, current);
        tag.putDouble(TAG_TEMPERATURE, temperature);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_VOLTAGE)) {
            this.voltage = tag.getDouble(TAG_VOLTAGE);
        }
        if (tag.contains(TAG_CURRENT)) {
            this.current = tag.getDouble(TAG_CURRENT);
        }
        if (tag.contains(TAG_TEMPERATURE)) {
            this.temperature = tag.getDouble(TAG_TEMPERATURE);
        }
    }
}
