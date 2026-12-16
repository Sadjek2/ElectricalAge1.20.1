package mods.eln.furnace;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Temperature regulator upgrade item ({@code IRegulatorDescriptor} in 1.7.10).
 */
public class RegulatorItem extends Item {
    private final RegulatorSpec spec;

    public RegulatorItem(RegulatorSpec spec, Properties properties) {
        super(properties.stacksTo(1));
        this.spec = spec;
    }

    public RegulatorSpec getSpec() {
        return spec;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String key = switch (spec.type) {
            case ON_OFF -> spec.hysteresis <= 0.02
                    ? "tooltip.eln.regulator.on_off_1"
                    : "tooltip.eln.regulator.on_off_10";
            case ANALOG -> "tooltip.eln.regulator.analog";
            case NONE -> "tooltip.eln.regulator.none";
        };
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
