package mods.eln.mechanical;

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
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF2B2B2B);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFF555555);

        // Input & output slots
        graphics.fill(leftPos + 55, topPos + 34, leftPos + 73, topPos + 52, 0xFF181818);
        graphics.fill(leftPos + 115, topPos + 34, leftPos + 133, topPos + 52, 0xFF181818);

        // Progress bar
        int barX = leftPos + 80;
        int barY = topPos + 39;
        graphics.fill(barX, barY, barX + 28, barY + 8, 0xFF181818);
        int filled = (menu.getProgressPercent() * 28) / 100;
        if (filled > 0) {
            graphics.fill(barX, barY, barX + filled, barY + 8, 0xFF4CAF50);
        }

        // Player inventory slots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int sx = leftPos + 7 + col * 18;
                int sy = topPos + 83 + row * 18;
                graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF1E1E1E);
            }
        }
        for (int col = 0; col < 9; col++) {
            int sx = leftPos + 7 + col * 18;
            int sy = topPos + 141;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF1E1E1E);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, 0xFFFFFF, false);
        graphics.drawString(font, String.format(Locale.ROOT, "%.1f rad/s | %d W", menu.getRads(), menu.getPowerW()), 8, 66, 0xA0E0A0, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
