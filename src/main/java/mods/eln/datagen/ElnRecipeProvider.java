package mods.eln.datagen;

import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.mechanical.MechanicalRegistries;
import mods.eln.railroad.RailroadRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.crafting.conditions.IConditionBuilder;

import java.util.function.Consumer;

/**
 * Generates core Survival crafting recipes for ElectricalAge blocks and items.
 */
public class ElnRecipeProvider extends RecipeProvider implements IConditionBuilder {
    public ElnRecipeProvider(PackOutput output) {
        super(output);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> writer) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModRegistries.COPPER_CABLE_ITEM.get(), 8)
                .pattern("CCC")
                .define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModRegistries.SWITCH_ITEM.get())
                .pattern(" L ")
                .pattern(" C ")
                .define('L', Items.LEVER)
                .define('C', ModRegistries.COPPER_CABLE_ITEM.get())
                .unlockedBy("has_cable", has(ModRegistries.COPPER_CABLE_ITEM.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModRegistries.LAMP_ITEM.get())
                .pattern(" G ")
                .pattern("GCG")
                .pattern(" I ")
                .define('G', Items.GLASS)
                .define('C', ModRegistries.COPPER_CABLE_ITEM.get())
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_cable", has(ModRegistries.COPPER_CABLE_ITEM.get()))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FluidRegistries.FLUID_TANK_ITEM.get())
                .pattern("IGI")
                .pattern("G G")
                .pattern("IGI")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GLASS)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FluidRegistries.FLUID_PIPE_ITEM.get(), 6)
                .pattern("III")
                .pattern("   ")
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MechanicalRegistries.SIMPLE_SHAFT_ITEM.get(), 4)
                .pattern("III")
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(writer);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RailroadRegistries.ELECTRIC_MINECART_ITEM.get())
                .pattern(" C ")
                .pattern("IMI")
                .define('C', ModRegistries.COPPER_CABLE_ITEM.get())
                .define('I', Items.IRON_INGOT)
                .define('M', Items.MINECART)
                .unlockedBy("has_minecart", has(Items.MINECART))
                .save(writer);
    }
}
