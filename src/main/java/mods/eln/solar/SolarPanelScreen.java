package mods.eln.solar;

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
        ElnGuiWidgets.drawPanel(g, leftPos, topPos, imageWidth, imageHeight);
        ElnGuiWidgets.drawSlot(g, leftPos + 68, topPos + 35);
        ElnGuiWidgets.drawPlayerInventorySlots(g, leftPos, topPos);

        SolarPanelTier tier = menu.getTier();
        double minDeg = Math.toDegrees(tier.alphaMin);
        double maxDeg = Math.toDegrees(tier.alphaMax);
        double span = Math.max(1.0e-4, maxDeg - minDeg);
        double fraction = (menu.getPanelAlphaDegrees() - minDeg) / span;
        int fillColor = menu.hasTracker() ? 0xFF3E8E41 : 0xFF2B7CE9;
        ElnGuiWidgets.drawVerticalBar(
                g,
                leftPos + TRACKBAR_X,
                topPos + TRACKBAR_Y,
                TRACKBAR_W,
                TRACKBAR_H,
                fraction,
                fillColor
        );
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);

        int tiltDeg = (int) Math.round(menu.getPanelAlphaDegrees() - 90.0);
        int sunDeg = (int) Math.round(menu.getSolarAlphaDegrees() - 90.0);
        boolean isNight = Math.abs(sunDeg) > 90;

        g.drawString(this.font, String.format(Locale.ROOT, "P: %.1f W", menu.getPower()), 8, 20, 0x202020, false);
        g.drawString(this.font, String.format(Locale.ROOT, "U: %.1f V", menu.getVoltage()), 8, 31, 0x202020, false);
        g.drawString(this.font, String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent()), 8, 42, 0x202020, false);
        g.drawString(this.font, String.format(Locale.ROOT, "Tilt: %d\u00B0", tiltDeg), 8, 53, 0x202020, false);

        String sunLine = isNight
                ? "Sun: Night"
                : String.format(Locale.ROOT, "Sun: %d\u00B0", sunDeg);
        g.drawString(this.font, sunLine, 8, 64, isNight ? 0x606060 : 0x202020, false);

        if (menu.hasTracker()) {
            g.drawString(this.font, "Auto", 126, 39, 0x1E7E34, false);
        } else {
            g.drawString(this.font, String.format(Locale.ROOT, "%d%%", menu.getSkyLightPercent()), 126, 39, 0x404040, false);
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
