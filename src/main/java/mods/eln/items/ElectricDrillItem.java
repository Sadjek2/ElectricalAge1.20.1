package mods.eln.items;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Powered Electric Drill: fast diamond-tier mining tool for stone/ores/metals when charged.
 * Never breaks permanently at 0 FE — drops to bare-hand speed instead.
 */
public class ElectricDrillItem extends BaseElectricToolItem {
    public static final int MAX_ENERGY_FE = 50_000;
    public static final int MINE_COST_FE = 50;
    private static final float CHARGED_SPEED = 9.0f;

    public ElectricDrillItem(Properties properties) {
        super(MAX_ENERGY_FE, properties);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!ElectricToolEnergy.canConsume(getEnergy(stack), MINE_COST_FE)) {
            return 1.0f;
        }
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            return CHARGED_SPEED;
        }
        return 1.0f;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        if (!ElectricToolEnergy.canConsume(getEnergy(stack), MINE_COST_FE)) {
            return false;
        }
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) > 0.0f) {
            tryConsumeEnergy(stack, MINE_COST_FE);
        }
        return true;
    }
}
