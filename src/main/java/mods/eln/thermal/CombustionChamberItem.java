package mods.eln.thermal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Combustion Chamber upgrade item for {@link HeatFurnaceBlock}.
 * <p>
 * Up to {@link HeatFurnaceCore#MAX_COMBUSTION_CHAMBERS} chambers can be installed,
 * each adding {@code +500 W} of nominal thermal output power (up to {@code 8 kW}).
 */
public class CombustionChamberItem extends Item {
    public CombustionChamberItem(Properties properties) {
        super(properties.stacksTo(HeatFurnaceCore.MAX_COMBUSTION_CHAMBERS));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.eln.combustion_chamber.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(
                "tooltip.eln.combustion_chamber.bonus",
                (int) HeatFurnaceCore.COMBUSTION_CHAMBER_POWER_W,
                HeatFurnaceCore.MAX_COMBUSTION_CHAMBERS
        ).withStyle(ChatFormatting.GOLD));
    }
}
