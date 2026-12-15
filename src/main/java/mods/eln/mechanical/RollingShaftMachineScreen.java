package mods.eln.mechanical;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Client-side screen for {@link RollingShaftMachineMenu}.
 */
public class RollingShaftMachineScreen extends AbstractContainerScreen<RollingShaftMachineMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/rolling_shaft_machine.png");

    public RollingShaftMachineScreen(RollingShaftMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        this.inventoryLabelX = 10;
        this.inventoryLabelY = 75;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        double progress = menu.getProgressPercent() / 100.0;
        boolean spinning = menu.getRads() > 0.2;
        int stroke = (int) Math.round(progress * 5.0);

        // Animated rolling mill press rollers inside central chamber (78..110, 26..52)
        int x = leftPos + 78;
        int y = topPos + 26;
        graphics.fill(x + 4, y + 2, x + 28, y + 7 + stroke, 0xFF565E68);
        graphics.fill(x + 5, y + 6 + stroke, x + 27, y + 8 + stroke, 0xFF8C96A4);
        graphics.fill(x + 4, y + 18 - stroke, x + 28, y + 23, 0xFF565E68);
        graphics.fill(x + 5, y + 17 - stroke, x + 27, y + 19 - stroke, 0xFF8C96A4);
        graphics.fill(x + 8, y + 11, x + 24, y + 14, spinning ? 0xFFE69A32 : 0xFF7D8590);

        // 2px progress bar on chamber floor
        graphics.fill(x + 1, y + 24, x + 31, y + 26, 0xFF4B525C);
        int fillW = (int) Math.round(30.0 * progress);
        if (fillW > 0) {
            graphics.fill(x + 1, y + 24, x + 1 + fillW, y + 26, 0xFFE69A32);
        }

        // Compact analog tachometer dial on right side of faceplate
        ElnInstrumentWidgets.drawAnalogDial(graphics, leftPos + 156, topPos + 47, 12, menu.getRads() / 50.0, 0.80);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, this.titleLabelX, this.titleLabelY, 0x363A40, false);
        graphics.drawString(font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFF3E4CE, true);
        graphics.drawString(font, String.format(Locale.ROOT, "%.1f rad/s | %d W", menu.getRads(), menu.getPowerW()), 11, 60, 0x1E5288, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
