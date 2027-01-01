package mods.eln.items;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Powered Electric Chainsaw: fast harvesting tool for logs, planks, and leaves when charged.
 * Never breaks permanently at 0 FE.
 */
public class ElectricChainsawItem extends BaseElectricToolItem {
    public static final int MAX_ENERGY_FE = 40_000;
    public static final int CHOP_COST_FE = 40;
    private static final float CHARGED_SPEED = 10.0f;

    public ElectricChainsawItem(Properties properties) {
        super(MAX_ENERGY_FE, properties);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!ElectricToolEnergy.canConsume(getEnergy(stack), CHOP_COST_FE)) {
            return 1.0f;
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.LEAVES)) {
            return CHARGED_SPEED;
        }
        return 1.0f;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        if (!ElectricToolEnergy.canConsume(getEnergy(stack), CHOP_COST_FE)) {
            return false;
        }
        return state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.LEAVES);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) > 0.0f) {
            tryConsumeEnergy(stack, CHOP_COST_FE);
        }
        return true;
    }
}
