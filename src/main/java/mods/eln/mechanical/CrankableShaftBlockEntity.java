package mods.eln.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * BlockEntity for {@link CrankableShaftBlock}.
 * <p>
 * Right-clicking the block adds mechanical energy to the connected {@link ShaftNetwork}
 * up to {@link #MAX_CRANK_RADS} (20 rad/s), matching {@code CrankableShaft.kt} in 1.7.10.
 */
public class CrankableShaftBlockEntity extends SimpleShaftBlockEntity {
    public static final double MAX_CRANK_RADS = 20.0;
    public static final double CRANK_ENERGY_PER_USE = 100.0;

    private double pendingInputEnergy = 0.0;

    public CrankableShaftBlockEntity(BlockPos pos, BlockState state) {
        super(MechanicalRegistries.CRANKABLE_SHAFT_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public List<ShaftDirection> getShaftConnectivity() {
        Direction facing = getBlockState().getValue(CrankableShaftBlock.FACING);
        return List.of(fromMcDirection(facing), fromMcDirection(facing.getOpposite()));
    }

    /**
     * Adds one manual crank impulse to be applied on the next server tick.
     */
    public void crank() {
        pendingInputEnergy += CRANK_ENERGY_PER_USE;
        setChanged();
    }

    public static void crankServerTick(Level level, BlockPos pos, BlockState state, CrankableShaftBlockEntity be) {
        if (level.isClientSide() || be.shaft == null) {
            return;
        }
        if (be.pendingInputEnergy > 0.0) {
            if (be.shaft.getRads() <= MAX_CRANK_RADS) {
                be.shaft.setEnergy(be.shaft.getEnergy() + be.pendingInputEnergy);
                if (be.shaft.getRads() > MAX_CRANK_RADS) {
                    be.shaft.setRads(MAX_CRANK_RADS);
                }
            }
            be.pendingInputEnergy = 0.0;
        }
        be.shaft.tick(level.getGameTime(), be);
    }
}
