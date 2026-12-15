package mods.eln.integration;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mods.eln.ElnMod;
import mods.eln.machines.ElectricalMachineType;
import mods.eln.machines.MachineRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * JEI recipe category for ElectricalAge processing machines
 * ({@link ElectricalMachineType#MACERATOR}, {@link ElectricalMachineType#COMPRESSOR},
 * {@link ElectricalMachineType#PLATE_MACHINE}, {@link ElectricalMachineType#MAGNETIZER}).
 */
public class ElnMachineRecipeCategory implements IRecipeCategory<MachineRecipe> {
    public static final int WIDTH = 136;
    public static final int HEIGHT = 48;

    private final RecipeType<MachineRecipe> recipeType;
    private final Component title;
    private final IDrawable icon;

    public ElnMachineRecipeCategory(IGuiHelper guiHelper, ElectricalMachineType machineType, Item iconItem) {
        this.recipeType = RecipeType.create(ElnMod.MOD_ID, machineType.id(), MachineRecipe.class);
        this.title = Component.translatable("jei.eln." + machineType.id());
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(iconItem));
    }

    @Override
    public RecipeType<MachineRecipe> getRecipeType() {
        return recipeType;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MachineRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 14, 12)
                .addItemStack(new ItemStack(recipe.inputItem(), recipe.inputCount()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 102, 12)
                .addItemStack(recipe.createOutput());
    }

    @Override
    public void draw(MachineRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        // Slot frames
        guiGraphics.fill(13, 11, 31, 29, 0xFF8B8B8B);
        guiGraphics.fill(101, 11, 119, 29, 0xFF8B8B8B);

        // Progress arrow
        guiGraphics.fill(46, 18, 86, 22, 0xFF555555);
        guiGraphics.fill(82, 15, 88, 25, 0xFF4CAF50);

        // Energy requirement
        Font font = Minecraft.getInstance().font;
        String energyText = String.format(Locale.ROOT, "%.1f kJ", recipe.energyJ() / 1000.0);
        int textW = font.width(energyText);
        guiGraphics.drawString(font, energyText, (WIDTH - textW) / 2, 36, 0xFF404040, false);
    }

    public static ResourceLocation categoryId(ElectricalMachineType type) {
        return new ResourceLocation(ElnMod.MOD_ID, type.id());
    }
}
