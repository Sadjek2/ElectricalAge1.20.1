package mods.eln.capacitor;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Dielectric sheet item used inside {@link PowerCapacitorBlock} to set nominal voltage rating.
 * Each item adds {@value #NOMINAL_VOLTAGE_PER_ITEM} V to the capacitor's rated voltage.
 */
public class DielectricItem extends Item {
    public static final double NOMINAL_VOLTAGE_PER_ITEM = 50.0;

    public DielectricItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.power_capacitor_dielectric").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "+%.0f V nominal voltage per item",
                NOMINAL_VOLTAGE_PER_ITEM
        )).withStyle(ChatFormatting.DARK_GRAY));
    }
}
