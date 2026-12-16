package mods.eln.fuse;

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
 * Replaceable electrical fuse cartridge item with a fixed {@link FuseTier} current/voltage rating.
 */
public class ElectricalFuseItem extends Item {
    private final FuseTier tier;

    public ElectricalFuseItem(FuseTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public FuseTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "Rating: %.0f A / %.0f V",
                tier.getMaxCurrentA(),
                tier.getNominalVoltageV()
        )).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "Series R: %.4f Ohm, Blow time: %.1f s",
                tier.getSeriesResistanceOhm(),
                tier.getBlowTimeSeconds()
        )).withStyle(ChatFormatting.DARK_GRAY));
    }
}
