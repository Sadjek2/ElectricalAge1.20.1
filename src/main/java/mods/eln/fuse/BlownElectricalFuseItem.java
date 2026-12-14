package mods.eln.fuse;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Blown electrical fuse cartridge item returned when a fuse melts in an {@link ElectricalFuseHolderBlock}.
 */
public class BlownElectricalFuseItem extends Item {
    public BlownElectricalFuseItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.add(Component.literal("Blown fuse (open circuit)").withStyle(ChatFormatting.RED));
    }
}
