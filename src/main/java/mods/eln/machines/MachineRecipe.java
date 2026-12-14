package mods.eln.machines;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * Immutable processing recipe for {@link ElectricalMachineBlockEntity}.
 */
public record MachineRecipe(
        ElectricalMachineType machineType,
        Item inputItem,
        int inputCount,
        Item outputItem,
        int outputCount,
        double energyJ
) {
    public MachineRecipe {
        Objects.requireNonNull(machineType, "machineType");
        Objects.requireNonNull(inputItem, "inputItem");
        Objects.requireNonNull(outputItem, "outputItem");
        if (inputCount <= 0) {
            throw new IllegalArgumentException("inputCount must be positive");
        }
        if (outputCount <= 0) {
            throw new IllegalArgumentException("outputCount must be positive");
        }
        if (energyJ <= 0.0) {
            throw new IllegalArgumentException("energyJ must be positive");
        }
    }

    public boolean matches(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getItem() == inputItem
                && stack.getCount() >= inputCount;
    }

    public ItemStack createOutput() {
        return new ItemStack(outputItem, outputCount);
    }
}
