package mods.eln.lighting;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Replaceable lamp bulb item with persistent lifetime NBT ({@code ElnLampLifeHours}).
 */
public class LampBulbItem extends Item {
    private static final String TAG_LIFE_HOURS = "ElnLampLifeHours";

    private final LampBulbSpec spec;

    public LampBulbItem(LampBulbSpec spec, Properties properties) {
        super(properties.stacksTo(16));
        this.spec = spec;
    }

    public LampBulbSpec getSpec() {
        return spec;
    }

    public double getLifeHours(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_LIFE_HOURS)) {
            return Math.max(0.0, tag.getDouble(TAG_LIFE_HOURS));
        }
        return spec.getTechnology().getNominalLifeHours();
    }

    public void setLifeHours(ItemStack stack, double lifeHours) {
        stack.getOrCreateTag().putDouble(TAG_LIFE_HOURS, Math.max(0.0, lifeHours));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        double life = getLifeHours(stack);
        double maxLife = spec.getTechnology().getNominalLifeHours();
        double ratio = maxLife > 0.0 ? life / maxLife : 0.0;
        String conditionKey = ratio >= 0.99 ? "tooltip.eln.lamp.condition.new"
                : (ratio > 0.5 ? "tooltip.eln.lamp.condition.good"
                : (ratio > 0.15 ? "tooltip.eln.lamp.condition.used" : "tooltip.eln.lamp.condition.bad"));

        tooltip.add(Component.translatable("tooltip.eln.lamp.voltage",
                String.format(Locale.ROOT, "%.0f", spec.getNominalVoltage())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.lamp.power",
                String.format(Locale.ROOT, "%.0f", spec.getNominalPower())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.lamp.resistance",
                String.format(Locale.ROOT, "%.1f", spec.getResistance())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eln.lamp.condition",
                Component.translatable(conditionKey)).withStyle(ratio > 0.15 ? ChatFormatting.GREEN : ChatFormatting.RED));
    }
}
