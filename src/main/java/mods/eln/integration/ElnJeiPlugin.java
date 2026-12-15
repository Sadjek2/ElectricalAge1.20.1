package mods.eln.integration;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mods.eln.ElnMod;
import mods.eln.machines.ElectricalMachineType;
import mods.eln.machines.MachineRecipe;
import mods.eln.machines.MachineRecipes;
import mods.eln.machines.MachineRegistries;
import mods.eln.machines.MachineVariant;
import mods.eln.mechanical.MechanicalRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/**
 * JEI integration plugin registering recipe categories, recipes, and catalysts
 * for all ElectricalAge processing machines.
 */
@JeiPlugin
public class ElnJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = new ResourceLocation(ElnMod.MOD_ID, "jei_plugin");
    private final Map<ElectricalMachineType, ElnMachineRecipeCategory> categories =
            new EnumMap<>(ElectricalMachineType.class);

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        categories.clear();
        for (ElectricalMachineType type : ElectricalMachineType.values()) {
            Item iconItem = resolveIconItem(type);
            ElnMachineRecipeCategory category = new ElnMachineRecipeCategory(guiHelper, type, iconItem);
            categories.put(type, category);
            registration.addRecipeCategories(category);
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        MachineRecipes.ensureInitialized();
        for (ElectricalMachineType type : ElectricalMachineType.values()) {
            ElnMachineRecipeCategory category = categories.get(type);
            if (category != null) {
                RecipeType<MachineRecipe> recipeType = category.getRecipeType();
                registration.addRecipes(recipeType, MachineRecipes.getRecipes(type));
            }
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineVariant variant : MachineVariant.values()) {
            ElnMachineRecipeCategory category = categories.get(variant.type());
            RegistryObject<Item> item = MachineRegistries.MACHINE_ITEMS.get(variant);
            if (category != null && item != null) {
                registration.addRecipeCatalyst(new ItemStack(item.get()), category.getRecipeType());
            }
        }
        ElnMachineRecipeCategory plateCategory = categories.get(ElectricalMachineType.PLATE_MACHINE);
        if (plateCategory != null) {
            registration.addRecipeCatalyst(
                    new ItemStack(MechanicalRegistries.ROLLING_SHAFT_MACHINE_ITEM.get()),
                    plateCategory.getRecipeType()
            );
        }
    }

    private static Item resolveIconItem(ElectricalMachineType type) {
        for (MachineVariant variant : MachineVariant.values()) {
            if (variant.type() == type) {
                RegistryObject<Item> item = MachineRegistries.MACHINE_ITEMS.get(variant);
                if (item != null) {
                    return item.get();
                }
            }
        }
        return net.minecraft.world.item.Items.IRON_INGOT;
    }
}
