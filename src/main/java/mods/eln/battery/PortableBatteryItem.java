package mods.eln.battery;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Rechargeable portable battery item storing electrical energy (Joules) in {@link ItemStack} NBT.
 */
public class PortableBatteryItem extends Item {
    public static final double DEFAULT_MAX_ENERGY = 50_000.0;
    public static final double DEFAULT_MAX_CHARGE_POWER = 200.0;
    public static final double DEFAULT_MAX_DISCHARGE_POWER = 200.0;

    public static final String TAG_ENERGY = "energy";
    public static final String TAG_MAX_ENERGY = "maxEnergy";
    public static final String TAG_MAX_CHARGE_POWER = "maxChargePower";

    public PortableBatteryItem(Properties properties) {
        super(properties);
    }

    /**
     * Returns the stored energy in Joules, clamped to {@code [0, getMaxEnergy(stack)]}.
     */
    public double getEnergy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_ENERGY)) {
            return 0.0;
        }
        double value = tag.getDouble(TAG_ENERGY);
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return Mth.clamp(value, 0.0, getMaxEnergy(stack));
    }

    /**
     * Sets the stored energy in Joules, clamped to {@code [0, getMaxEnergy(stack)]}.
     */
    public void setEnergy(ItemStack stack, double energy) {
        double max = getMaxEnergy(stack);
        double clamped = Double.isFinite(energy) ? Mth.clamp(energy, 0.0, max) : 0.0;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putDouble(TAG_ENERGY, clamped);
        if (!tag.contains(TAG_MAX_ENERGY)) {
            tag.putDouble(TAG_MAX_ENERGY, max);
        }
        if (!tag.contains(TAG_MAX_CHARGE_POWER)) {
            tag.putDouble(TAG_MAX_CHARGE_POWER, getMaxChargePower(stack));
        }
    }

    /**
     * Returns the maximum energy capacity of this battery in Joules.
     */
    public double getMaxEnergy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_MAX_ENERGY)) {
            double max = tag.getDouble(TAG_MAX_ENERGY);
            if (Double.isFinite(max) && max > 0.0) {
                return max;
            }
        }
        return DEFAULT_MAX_ENERGY;
    }

    /**
     * Returns the maximum charging power accepted by this battery in Watts.
     */
    public double getMaxChargePower(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_MAX_CHARGE_POWER)) {
            double power = tag.getDouble(TAG_MAX_CHARGE_POWER);
            if (Double.isFinite(power) && power > 0.0) {
                return power;
            }
        }
        return DEFAULT_MAX_CHARGE_POWER;
    }

    /**
     * Adds up to {@code amount} Joules to the battery and returns the actual amount stored.
     */
    public double addEnergy(ItemStack stack, double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double current = getEnergy(stack);
        double max = getMaxEnergy(stack);
        double added = Math.min(amount, max - current);
        if (added > 0.0) {
            setEnergy(stack, current + added);
        }
        return Math.max(0.0, added);
    }

    /**
     * Extracts up to {@code amount} Joules from the battery and returns the actual amount extracted.
     */
    public double extractEnergy(ItemStack stack, double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double current = getEnergy(stack);
        double extracted = Math.min(amount, current);
        if (extracted > 0.0) {
            setEnergy(stack, current - extracted);
        }
        return Math.max(0.0, extracted);
    }

    /**
     * Returns the state of charge in {@code [0.0, 1.0]}.
     */
    public double getChargeFraction(ItemStack stack) {
        double max = getMaxEnergy(stack);
        if (max <= 0.0) {
            return 0.0;
        }
        return Mth.clamp(getEnergy(stack) / max, 0.0, 1.0);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round((float) getChargeFraction(stack) * 13.0f);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float fraction = (float) getChargeFraction(stack);
        return Mth.hsvToRgb(fraction / 3.0f, 1.0f, 1.0f);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        double energy = getEnergy(stack);
        double max = getMaxEnergy(stack);
        double pct = getChargeFraction(stack) * 100.0;
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "Energy: %.1f / %.1f kJ (%.0f%%)",
                energy / 1000.0,
                max / 1000.0,
                pct
        )).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal(String.format(
                Locale.ROOT,
                "Max charge: %.0f W",
                getMaxChargePower(stack)
        )).withStyle(ChatFormatting.GRAY));
    }
}
