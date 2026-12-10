package mods.eln.furnace;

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
 * Heating element upgrade item for the Electrical Furnace ({@code HeatingCorpElement} in 1.7.10).
 */
public class HeatingElementItem extends Item {
    private final HeatingElementSpec spec;

    public HeatingElementItem(HeatingElementSpec spec, Properties properties) {
        super(properties.stacksTo(1));
        this.spec = spec;
    }

    public HeatingElementSpec getSpec() {
        return spec;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.heating_element.nominal").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.heating_element.voltage",
                String.format(Locale.ROOT, "%.0f", spec.nominalVoltage)).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.eln.heating_element.power",
                String.format(Locale.ROOT, "%.0f", spec.nominalPower)).withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("tooltip.eln.heating_element.resistance",
                String.format(Locale.ROOT, "%.2f", spec.resistance)).withStyle(ChatFormatting.AQUA));
    }
}
