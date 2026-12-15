package mods.eln.machines;

import mods.eln.ElnMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for all {@link ElectricalMachineBlock} variants.
 */
public class ElectricalMachineScreen extends AbstractContainerScreen<ElectricalMachineMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/electrical_machine.png");

    public ElectricalMachineScreen(ElectricalMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Progressive pixel-art arrow (24x17)
        int arrowW = (int) Math.round(24.0 * menu.getProgress());
        if (arrowW > 0) {
            g.blit(TEXTURE, leftPos + 73, topPos + 34, 176, 0, arrowW, 17);
        }

        // Lit power bolt indicator when machine is consuming power
        if (menu.getPowerW() > 0) {
            g.blit(TEXTURE, leftPos + 152, topPos + 36, 176, 20, 12, 12);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 11, 6, 0x363A40, false);

        String stats = String.format(Locale.ROOT, "%.1f V | %d W | x%.2f",
                menu.getVoltage(),
                menu.getPowerW(),
                Math.pow(ElectricalMachineCore.BOOSTER_SPEED_UP, menu.getBoosterCount()));
        g.drawString(this.font, stats, 11, 63, 0x1E5288, false);
        g.drawString(this.font, this.playerInventoryTitle, 8, 74, 0x40444A, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
