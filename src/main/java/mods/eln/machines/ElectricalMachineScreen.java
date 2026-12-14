package mods.eln.machines;

import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for all {@link ElectricalMachineBlock} variants.
 */
public class ElectricalMachineScreen extends AbstractContainerScreen<ElectricalMachineMenu> {
    public ElectricalMachineScreen(ElectricalMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiWidgets.drawPanel(g, leftPos, topPos, imageWidth, imageHeight);

        // Input, Booster, and 2x2 Output slot frames
        ElnGuiWidgets.drawSlot(g, leftPos + 43, topPos + 33);
        ElnGuiWidgets.drawSlot(g, leftPos + 15, topPos + 33);
        ElnGuiWidgets.drawSlot(g, leftPos + 111, topPos + 24);
        ElnGuiWidgets.drawSlot(g, leftPos + 129, topPos + 24);
        ElnGuiWidgets.drawSlot(g, leftPos + 111, topPos + 42);
        ElnGuiWidgets.drawSlot(g, leftPos + 129, topPos + 42);

        // Progress bar between input and output
        int barX = leftPos + 68;
        int barY = topPos + 38;
        int barW = 36;
        int barH = 8;
        g.fill(barX, barY, barX + barW, barY + barH, 0xFF333333);
        int fillW = (int) Math.round(barW * menu.getProgress());
        if (fillW > 0) {
            g.fill(barX + 1, barY + 1, barX + Math.max(2, fillW) - 1, barY + barH - 1, 0xFF2E9E44);
        }

        // Player inventory slots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                ElnGuiWidgets.drawSlot(g, leftPos + 7 + col * 18, topPos + 83 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            ElnGuiWidgets.drawSlot(g, leftPos + 7 + col * 18, topPos + 141);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 8, 6, 0x404040, false);

        String stats = String.format(Locale.ROOT, "%.1f V | %d W | x%.2f",
                menu.getVoltage(),
                menu.getPowerW(),
                Math.pow(ElectricalMachineCore.BOOSTER_SPEED_UP, menu.getBoosterCount()));
        g.drawString(this.font, stats, 8, 68, 0x1E5AA8, false);
        g.drawString(this.font, this.playerInventoryTitle, 8, 74, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
