package mods.eln.solar;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Solar Tracker upgrade item, ported from 1.7.10 {@code SolarTrackerDescriptor}.
 * Automatically aims a rotating solar panel toward the sun.
 */
public class SolarTrackerItem extends Item {
    public SolarTrackerItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.solar_tracker").withStyle(ChatFormatting.GRAY));
    }
}
