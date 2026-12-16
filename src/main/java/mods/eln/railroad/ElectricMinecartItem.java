package mods.eln.railroad;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Item for placing {@link ElectricMinecartEntity} onto rails ({@code ElectricMinecartItem.kt} in 1.7.10).
 */
public class ElectricMinecartItem extends Item {
    public ElectricMinecartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.RAILS)) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        if (!level.isClientSide()) {
            RailShape shape = state.getBlock() instanceof BaseRailBlock rail
                    ? rail.getRailDirection(state, level, pos, null)
                    : RailShape.NORTH_SOUTH;
            double yOffset = shape.isAscending() ? 0.5 : 0.0625;
            ElectricMinecartEntity cart = new ElectricMinecartEntity(
                    level,
                    pos.getX() + 0.5,
                    pos.getY() + yOffset,
                    pos.getZ() + 0.5
            );
            if (stack.hasCustomHoverName()) {
                cart.setCustomName(stack.getHoverName());
            }
            level.addFreshEntity(cart);
            level.gameEvent(GameEvent.ENTITY_PLACE, pos, GameEvent.Context.of(context.getPlayer(), state));
        }
        stack.shrink(1);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
