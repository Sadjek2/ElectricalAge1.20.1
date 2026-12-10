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
 * Thermal insulation upgrade item ({@code ThermalIsolatorElement} in 1.7.10).
 * Reduces heat loss of the furnace by {@code conductionFactor} (default 0.5 = 50% heat loss).
 */
public class ThermalInsulationItem extends Item {
    private final double conductionFactor;
    private final double maxTemperature;

    public ThermalInsulationItem(double conductionFactor, double maxTemperature, Properties properties) {
        super(properties.stacksTo(1));
        this.conductionFactor = conductionFactor;
        this.maxTemperature = maxTemperature;
    }

    public double getConductionFactor() {
        return conductionFactor;
    }

    public double getMaxTemperature() {
        return maxTemperature;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.thermal_insulation.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.thermal_insulation.insulation",
                String.format(Locale.ROOT, "%.0f", (1.0 - conductionFactor) * 100.0)).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.eln.thermal_insulation.tolerance",
                String.format(Locale.ROOT, "%.0f", maxTemperature)).withStyle(ChatFormatting.GOLD));
    }
}
