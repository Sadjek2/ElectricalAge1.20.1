package mods.eln.items;

import mods.eln.blocks.CopperCableBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.fluid.FluidPipeBlock;
import mods.eln.logic.LogicGateBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wire Cutters: cleanly dismantles ELN cables, fluid pipes, switches, and logic gates on right-click.
 */
public class WireCuttersItem extends Item {
    public WireCuttersItem(Properties properties) {
        super(properties.durability(256));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        if (!isCuttable(block)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        level.destroyBlock(pos, true, player);
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8f, 1.3f);
        ItemStack stack = context.getItemInHand();
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        player.displayClientMessage(Component.translatable("message.eln.wire_cutters.cut"), true);
        return InteractionResult.CONSUME;
    }

    public static boolean isCuttable(Block block) {
        return block instanceof CopperCableBlock
                || block instanceof FluidPipeBlock
                || block instanceof SwitchBlock
                || block instanceof LogicGateBlock;
    }
}
