package mods.eln.items;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Base class for rechargeable ElectricalAge hand tools storing energy in NBT ({@code ElnToolEnergyFe}).
 */
public abstract class BaseElectricToolItem extends Item {
    private final int maxEnergyFe;

    protected BaseElectricToolItem(int maxEnergyFe, Properties properties) {
        super(properties.stacksTo(1));
        this.maxEnergyFe = Math.max(1, maxEnergyFe);
    }

    public int getMaxEnergyFe() {
        return maxEnergyFe;
    }

    public int getEnergy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(ElectricToolEnergy.TAG_ENERGY)) {
            return maxEnergyFe;
        }
        return ElectricToolEnergy.clamp(tag.getInt(ElectricToolEnergy.TAG_ENERGY), maxEnergyFe);
    }

    public void setEnergy(ItemStack stack, int energy) {
        stack.getOrCreateTag().putInt(ElectricToolEnergy.TAG_ENERGY,
                ElectricToolEnergy.clamp(energy, maxEnergyFe));
    }

    public boolean tryConsumeEnergy(ItemStack stack, int cost) {
        int current = getEnergy(stack);
        if (!ElectricToolEnergy.canConsume(current, cost)) {
            return false;
        }
        setEnergy(stack, ElectricToolEnergy.consume(current, maxEnergyFe, cost));
        return true;
    }

    public int receiveEnergy(ItemStack stack, int amount) {
        int current = getEnergy(stack);
        int updated = ElectricToolEnergy.charge(current, maxEnergyFe, amount);
        setEnergy(stack, updated);
        return updated - current;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return ElectricToolEnergy.getBarWidth(getEnergy(stack), maxEnergyFe);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return ElectricToolEnergy.getBarColor(getEnergy(stack), maxEnergyFe);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int energy = getEnergy(stack);
        int pct = ElectricToolEnergy.getPercent(energy, maxEnergyFe);
        tooltip.add(Component.translatable("tooltip.eln.tool_energy", energy, maxEnergyFe, pct)
                .withStyle(pct >= 20 ? ChatFormatting.GREEN : ChatFormatting.RED));
    }
}
