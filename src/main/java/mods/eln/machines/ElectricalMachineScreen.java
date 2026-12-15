package mods.eln.machines;

import mods.eln.client.screen.ElnGuiTheme;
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
        ElnGuiTheme theme = ElnGuiTheme.MACHINE_STEEL;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawInventorySeparator(g, leftPos, topPos, imageWidth, 79, theme);

        // Input, Booster, and 2x2 Output slot frames
        ElnGuiWidgets.drawThemedSlot(g, leftPos + 44, topPos + 34, theme);
        ElnGuiWidgets.drawAccentSlot(g, leftPos + 16, topPos + 34, theme);
        ElnGuiWidgets.drawThemedSlot(g, leftPos + 112, topPos + 25, theme);
        ElnGuiWidgets.drawThemedSlot(g, leftPos + 130, topPos + 25, theme);
        ElnGuiWidgets.drawThemedSlot(g, leftPos + 112, topPos + 43, theme);
        ElnGuiWidgets.drawThemedSlot(g, leftPos + 130, topPos + 43, theme);

        // Calibrated progress bar & recessed telemetry strip
        ElnGuiWidgets.drawThemedHorizontalGauge(g, leftPos + 68, topPos + 38, 36, 9, menu.getProgress(), 0xFF4CE07A, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 6, topPos + 57, 164, 13, theme);

        // Player inventory slots
        ElnGuiWidgets.drawThemedPlayerInventorySlots(g, leftPos, topPos, 84, 142, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.MACHINE_STEEL;
        g.drawString(this.font, this.title, 8, 6, theme.titleColor, false);

        String stats = String.format(Locale.ROOT, "%.1f V | %d W | x%.2f",
                menu.getVoltage(),
                menu.getPowerW(),
                Math.pow(ElectricalMachineCore.BOOSTER_SPEED_UP, menu.getBoosterCount()));
        g.drawString(this.font, stats, 10, 59, theme.readoutColor, false);
        g.drawString(this.font, this.playerInventoryTitle, 8, 72, theme.labelColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
