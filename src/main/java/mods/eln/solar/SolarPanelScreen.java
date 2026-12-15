package mods.eln.solar;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for rotating Solar Panels, ported from 1.7.10 {@code SolarPannelGuiDraw}.
 * Provides an interactive vertical tilt-angle trackbar (disabled when a Solar Tracker is inserted)
 * and live power/voltage/current/sun-angle telemetry.
 */
public class SolarPanelScreen extends AbstractContainerScreen<SolarPanelMenu> {
    private static final int TRACKBAR_X = 100;
    private static final int TRACKBAR_Y = 8;
    private static final int TRACKBAR_W = 20;
    private static final int TRACKBAR_H = 69;

    private boolean draggingSlider = false;

    public SolarPanelScreen(SolarPanelMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SOLAR_PHOTOVOLTAIC;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawInventorySeparator(g, leftPos, topPos, imageWidth, 80, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 6, topPos + 19, 57, 57, theme);
        ElnGuiWidgets.drawAccentSlot(g, leftPos + 68, topPos + 35, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 123, topPos + 34, 44, 18, theme);
        ElnGuiWidgets.drawThemedPlayerInventorySlots(g, leftPos, topPos, theme);

        SolarPanelTier tier = menu.getTier();
        double minDeg = Math.toDegrees(tier.alphaMin);
        double maxDeg = Math.toDegrees(tier.alphaMax);
        double span = Math.max(1.0e-4, maxDeg - minDeg);
        double fraction = (menu.getPanelAlphaDegrees() - minDeg) / span;
        int fillColor = menu.hasTracker() ? 0xFF4CE07A : 0xFF4CA6E8;
        ElnGuiWidgets.drawThemedVerticalGauge(
                g,
                leftPos + TRACKBAR_X,
                topPos + TRACKBAR_Y,
                TRACKBAR_W,
                TRACKBAR_H,
                fraction,
                fillColor,
                theme
        );
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SOLAR_PHOTOVOLTAIC;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);

        int tiltDeg = (int) Math.round(menu.getPanelAlphaDegrees() - 90.0);
        int sunDeg = (int) Math.round(menu.getSolarAlphaDegrees() - 90.0);
        boolean isNight = Math.abs(sunDeg) > 90;

        g.drawString(this.font, String.format(Locale.ROOT, "P: %.1f W", menu.getPower()), 9, 21, theme.readoutColor, false);
        g.drawString(this.font, String.format(Locale.ROOT, "U: %.1f V", menu.getVoltage()), 9, 32, theme.labelColor, false);
        g.drawString(this.font, String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent()), 9, 43, theme.labelColor, false);
        g.drawString(this.font, String.format(Locale.ROOT, "Tilt: %d\u00B0", tiltDeg), 9, 54, theme.mutedColor, false);

        String sunLine = isNight
                ? "Sun: Night"
                : String.format(Locale.ROOT, "Sun: %d\u00B0", sunDeg);
        g.drawString(this.font, sunLine, 9, 65, isNight ? theme.mutedColor : 0xFFFFD166, false);

        if (menu.hasTracker()) {
            g.drawString(this.font, "Auto", 127, 39, 0xFF5CE094, false);
        } else {
            g.drawString(this.font, String.format(Locale.ROOT, "%d%%", menu.getSkyLightPercent()), 127, 39, theme.readoutColor, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !menu.hasTracker() && isInsideTrackbar(mouseX, mouseY)) {
            draggingSlider = true;
            updateSliderFromMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingSlider && button == 0 && !menu.hasTracker()) {
            updateSliderFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingSlider && button == 0) {
            draggingSlider = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean isInsideTrackbar(double mouseX, double mouseY) {
        int x = leftPos + TRACKBAR_X;
        int y = topPos + TRACKBAR_Y;
        return mouseX >= x && mouseX <= x + TRACKBAR_W && mouseY >= y && mouseY <= y + TRACKBAR_H;
    }

    private void updateSliderFromMouse(double mouseY) {
        int innerTop = topPos + TRACKBAR_Y + 2;
        int innerHeight = TRACKBAR_H - 4;
        double fraction = 1.0 - (mouseY - innerTop) / innerHeight;
        fraction = Math.max(0.0, Math.min(1.0, fraction));
        SolarPanelTier tier = menu.getTier();
        double alpha = tier.alphaMin + fraction * (tier.alphaMax - tier.alphaMin);
        SolarNetwork.getChannel().sendToServer(new SetSolarPanelAnglePacket(menu.getBlockPos(), alpha));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);

        if (isInsideTrackbar(mouseX, mouseY)) {
            int tiltDeg = (int) Math.round(menu.getPanelAlphaDegrees() - 90.0);
            int sunDeg = (int) Math.round(menu.getSolarAlphaDegrees() - 90.0);
            Component line1 = Component.literal(String.format(Locale.ROOT, "Panel angle: %d\u00B0", tiltDeg));
            Component line2 = Math.abs(sunDeg) > 90
                    ? Component.translatable("gui.eln.solar.night")
                    : Component.literal(String.format(Locale.ROOT, "Sun angle: %d\u00B0", sunDeg));
            g.renderComponentTooltip(this.font, List.of(line1, line2), mouseX, mouseY);
        }
    }
}
