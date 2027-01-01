package mods.eln.items;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Settings Copier: Shift+Right-click copies configuration NBT from compatible ELN blocks,
 * Right-click pastes it onto another block of the exact same type.
 */
public class SettingsCopierItem extends Item {
    private static final String TAG_BLOCK_ID = "ElnCopiedBlockId";
    private static final String TAG_SETTINGS = "ElnCopiedSettings";

    private static final Set<String> IGNORED_KEYS = Set.of("x", "y", "z", "id", "Items", "ElnToolEnergyFe");

    public SettingsCopierItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockState state = level.getBlockState(pos);
        var key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (key == null) {
            return InteractionResult.PASS;
        }
        String blockId = key.toString();
        ItemStack stack = context.getItemInHand();

        if (player.isShiftKeyDown()) {
            CompoundTag raw = be.saveWithoutMetadata();
            CompoundTag filtered = filterSettings(raw);
            if (filtered.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.eln.copier.empty"), true);
                return InteractionResult.CONSUME;
            }
            CompoundTag tag = stack.getOrCreateTag();
            tag.putString(TAG_BLOCK_ID, blockId);
            tag.put(TAG_SETTINGS, filtered);
            player.displayClientMessage(
                    Component.translatable("message.eln.copier.copied", state.getBlock().getName()), true);
            return InteractionResult.CONSUME;
        }

        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_BLOCK_ID) || !tag.contains(TAG_SETTINGS)) {
            player.displayClientMessage(Component.translatable("message.eln.copier.no_data"), true);
            return InteractionResult.CONSUME;
        }
        String savedId = tag.getString(TAG_BLOCK_ID);
        if (!savedId.equals(blockId)) {
            player.displayClientMessage(
                    Component.translatable("message.eln.copier.mismatch", savedId), true);
            return InteractionResult.CONSUME;
        }

        CompoundTag targetTag = be.saveWithoutMetadata();
        CompoundTag savedSettings = tag.getCompound(TAG_SETTINGS);
        for (String k : savedSettings.getAllKeys()) {
            targetTag.put(k, savedSettings.get(k).copy());
        }
        be.load(targetTag);
        be.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        player.displayClientMessage(
                Component.translatable("message.eln.copier.pasted", state.getBlock().getName()), true);
        return InteractionResult.CONSUME;
    }

    public static CompoundTag filterSettings(CompoundTag raw) {
        CompoundTag filtered = new CompoundTag();
        for (String k : raw.getAllKeys()) {
            if (!IGNORED_KEYS.contains(k)) {
                filtered.put(k, raw.get(k).copy());
            }
        }
        return filtered;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_BLOCK_ID)) {
            tooltip.add(Component.translatable("tooltip.eln.copier.stored", tag.getString(TAG_BLOCK_ID))
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.eln.copier.empty")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
