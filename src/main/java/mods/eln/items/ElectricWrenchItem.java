package mods.eln.items;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Powered Electric Wrench: rotates horizontal blocks on right-click and cleanly dismantles
 * ElectricalAge blocks on Shift+right-click.
 */
public class ElectricWrenchItem extends BaseElectricToolItem {
    public static final int MAX_ENERGY_FE = 20_000;
    public static final int ACTION_COST_FE = 50;

    public ElectricWrenchItem(Properties properties) {
        super(MAX_ENERGY_FE, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        var key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (key == null || !"eln".equals(key.getNamespace())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = context.getItemInHand();
        if (!tryConsumeEnergy(stack, ACTION_COST_FE)) {
            player.displayClientMessage(Component.translatable("message.eln.tool.no_energy"), true);
            return InteractionResult.FAIL;
        }

        if (player.isShiftKeyDown()) {
            level.destroyBlock(pos, true, player);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5f, 1.5f);
            return InteractionResult.CONSUME;
        }

        BlockState rotated = state.rotate(Rotation.CLOCKWISE_90);
        if (rotated != state) {
            level.setBlockAndUpdate(pos, rotated);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 1.4f);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
