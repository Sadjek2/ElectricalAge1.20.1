package mods.eln.mechanical;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Client-side screen for {@link RollingShaftMachineMenu}.
 */
public class RollingShaftMachineScreen extends AbstractContainerScreen<RollingShaftMachineMenu> {
    public RollingShaftMachineScreen(RollingShaftMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.MACHINE_STEEL;
        ElnGuiWidgets.drawThemedPanel(graphics, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawInventorySeparator(graphics, leftPos, topPos, imageWidth, 79, theme);

        // Input & output slots
        ElnGuiWidgets.drawThemedSlot(graphics, leftPos + 56, topPos + 35, theme);
        ElnGuiWidgets.drawAccentSlot(graphics, leftPos + 116, topPos + 35, theme);

        // Calibrated rolling progress bar
        ElnGuiWidgets.drawThemedHorizontalGauge(graphics, leftPos + 80, topPos + 39, 28, 9, menu.getProgressPercent() / 100.0, 0xFF4CE07A, theme);

        // Recessed RPM / Power readout bar
        ElnGuiWidgets.drawRecessedDisplay(graphics, leftPos + 6, topPos + 62, 164, 14, theme);

        // Player inventory slots
        ElnGuiWidgets.drawThemedPlayerInventorySlots(graphics, leftPos, topPos, 84, 142, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.MACHINE_STEEL;
        graphics.drawString(font, title, 8, 6, theme.titleColor, false);
        graphics.drawString(font, String.format(Locale.ROOT, "%.1f rad/s | %d W", menu.getRads(), menu.getPowerW()), 10, 65, theme.readoutColor, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
