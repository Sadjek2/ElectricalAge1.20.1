package mods.eln.machines;

import mods.eln.capacitor.CapacitorRegistries;
import mods.eln.ore.OreRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Central recipe registry for {@link ElectricalMachineType#MACERATOR},
 * {@link ElectricalMachineType#COMPRESSOR}, {@link ElectricalMachineType#PLATE_MACHINE},
 * and {@link ElectricalMachineType#MAGNETIZER}.
 */
public final class MachineRecipes {
    private static final Map<ElectricalMachineType, List<MachineRecipe>> RECIPES =
            new EnumMap<>(ElectricalMachineType.class);
    private static volatile boolean initialized = false;

    private MachineRecipes() {
    }

    public static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }
        for (ElectricalMachineType type : ElectricalMachineType.values()) {
            RECIPES.put(type, new ArrayList<>());
        }
        registerMaceratorRecipes();
        registerCompressorRecipes();
        registerPlateMachineRecipes();
        registerMagnetizerRecipes();
        initialized = true;
    }

    private static void add(ElectricalMachineType type, Item in, int inCount, Item out, int outCount, double energyJ) {
        RECIPES.get(type).add(new MachineRecipe(type, in, inCount, out, outCount, energyJ));
    }

    private static void registerMaceratorRecipes() {
        double f = 4000.0;
        // ELN ores & raw materials -> 2x dust
        add(ElectricalMachineType.MACERATOR, OreRegistries.LEAD_ORE_ITEM.get(), 1, OreRegistries.LEAD_DUST.get(), 2, 2.0 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.DEEPSLATE_LEAD_ORE_ITEM.get(), 1, OreRegistries.LEAD_DUST.get(), 2, 2.0 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.RAW_LEAD.get(), 1, OreRegistries.LEAD_DUST.get(), 2, 1.5 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.TUNGSTEN_ORE_ITEM.get(), 1, OreRegistries.TUNGSTEN_DUST.get(), 2, 2.0 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.DEEPSLATE_TUNGSTEN_ORE_ITEM.get(), 1, OreRegistries.TUNGSTEN_DUST.get(), 2, 2.0 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.RAW_TUNGSTEN.get(), 1, OreRegistries.TUNGSTEN_DUST.get(), 2, 1.5 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.CINNABAR_ORE_ITEM.get(), 1, OreRegistries.CINNABAR_DUST.get(), 2, 2.0 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.DEEPSLATE_CINNABAR_ORE_ITEM.get(), 1, OreRegistries.CINNABAR_DUST.get(), 2, 2.0 * f);
        // Ingots -> 1x dust
        add(ElectricalMachineType.MACERATOR, OreRegistries.LEAD_INGOT.get(), 1, OreRegistries.LEAD_DUST.get(), 1, 0.5 * f);
        add(ElectricalMachineType.MACERATOR, OreRegistries.TUNGSTEN_INGOT.get(), 1, OreRegistries.TUNGSTEN_DUST.get(), 1, 0.5 * f);
        // Vanilla ores & blocks
        add(ElectricalMachineType.MACERATOR, Items.COAL_ORE, 1, Items.COAL, 3, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.DEEPSLATE_COAL_ORE, 1, Items.COAL, 3, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.COPPER_ORE, 1, Items.RAW_COPPER, 4, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.DEEPSLATE_COPPER_ORE, 1, Items.RAW_COPPER, 4, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.IRON_ORE, 1, Items.RAW_IRON, 2, 1.5 * f);
        add(ElectricalMachineType.MACERATOR, Items.DEEPSLATE_IRON_ORE, 1, Items.RAW_IRON, 2, 1.5 * f);
        add(ElectricalMachineType.MACERATOR, Items.GOLD_ORE, 1, Items.RAW_GOLD, 2, 3.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.DEEPSLATE_GOLD_ORE, 1, Items.RAW_GOLD, 2, 3.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.COBBLESTONE, 1, Items.GRAVEL, 1, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.GRAVEL, 1, Items.FLINT, 1, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.SANDSTONE, 1, Items.SAND, 4, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.BONE, 1, Items.BONE_MEAL, 5, 0.5 * f);
        add(ElectricalMachineType.MACERATOR, Items.BLAZE_ROD, 1, Items.BLAZE_POWDER, 4, 1.0 * f);
        add(ElectricalMachineType.MACERATOR, Items.GLOWSTONE, 1, Items.GLOWSTONE_DUST, 4, 0.5 * f);
        add(ElectricalMachineType.MACERATOR, Items.AMETHYST_BLOCK, 1, Items.AMETHYST_SHARD, 4, 1.0 * f);
    }

    private static void registerCompressorRecipes() {
        add(ElectricalMachineType.COMPRESSOR, Items.SAND, 1, CapacitorRegistries.DIELECTRIC_ITEM.get(), 1, 2000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.COAL, 9, Items.COAL_BLOCK, 1, 6000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.COPPER_INGOT, 9, Items.COPPER_BLOCK, 1, 6000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.IRON_INGOT, 9, Items.IRON_BLOCK, 1, 6000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.CLAY_BALL, 4, Items.CLAY, 1, 2000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.GLOWSTONE_DUST, 4, Items.GLOWSTONE, 1, 2000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.QUARTZ, 4, Items.QUARTZ_BLOCK, 1, 2000.0);
        add(ElectricalMachineType.COMPRESSOR, Items.AMETHYST_SHARD, 4, Items.AMETHYST_BLOCK, 1, 2000.0);
    }

    private static void registerPlateMachineRecipes() {
        double f = 10000.0;
        add(ElectricalMachineType.PLATE_MACHINE, OreRegistries.LEAD_INGOT.get(), 4, OreRegistries.LEAD_PLATE.get(), 1, f);
        add(ElectricalMachineType.PLATE_MACHINE, OreRegistries.TUNGSTEN_INGOT.get(), 4, OreRegistries.TUNGSTEN_PLATE.get(), 1, f);
    }

    private static void registerMagnetizerRecipes() {
        add(ElectricalMachineType.MAGNETIZER, Items.COPPER_INGOT, 1, Items.REDSTONE, 2, 5000.0);
        add(ElectricalMachineType.MAGNETIZER, OreRegistries.LEAD_DUST.get(), 1, Items.REDSTONE, 1, 5000.0);
        add(ElectricalMachineType.MAGNETIZER, Items.IRON_INGOT, 4, Items.LODESTONE, 1, 15000.0);
    }

    @Nullable
    public static MachineRecipe findMatch(ElectricalMachineType type, ItemStack input) {
        ensureInitialized();
        if (input.isEmpty()) {
            return null;
        }
        for (MachineRecipe recipe : RECIPES.getOrDefault(type, List.of())) {
            if (recipe.matches(input)) {
                return recipe;
            }
        }
        return null;
    }

    public static List<MachineRecipe> getRecipes(ElectricalMachineType type) {
        ensureInitialized();
        return Collections.unmodifiableList(RECIPES.getOrDefault(type, List.of()));
    }
}
