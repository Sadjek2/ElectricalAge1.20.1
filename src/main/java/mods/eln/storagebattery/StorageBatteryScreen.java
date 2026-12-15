package mods.eln.storagebattery;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link StorageBatteryBlock}, displaying tier, charge percentage &amp; energy bar,
 * terminal voltage, current, temperature, and battery health ({@code life}).
 */
public class StorageBatteryScreen extends AbstractContainerScreen<StorageBatteryMenu> {
    public StorageBatteryScreen(StorageBatteryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 236;
        this.imageHeight = 128;
        this.titleLabelX = 10;
        this.titleLabelY = 8;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.BATTERY_CHEMICAL;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);

        double charge = Math.max(0.0, Math.min(1.0, menu.getCharge()));
        int fillColor = charge > 0.25 ? 0xFF4CE07A : 0xFFE6A100;
        ElnGuiWidgets.drawThemedHorizontalGauge(g, leftPos + 12, topPos + 34, imageWidth - 24, 11, charge, fillColor, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 10, topPos + 49, imageWidth - 20, 62, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.BATTERY_CHEMICAL;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);

        StorageBatteryTier tier = menu.getTier();
        double chargePct = menu.getCharge() * 100.0;
        double storedMJ = menu.getStoredEnergyJ() / 1_000_000.0;
        double maxMJ = menu.getMaxEnergyJ() / 1_000_000.0;
        double voltage = menu.getTerminalVoltage();
        double current = menu.getCurrent();
        double tempC = menu.getTemperatureCelsius();
        double lifePct = menu.getLife() * 100.0;

        String tierLine = "Tier: " + tier.getDisplayLabel();
        String chargeLine = String.format(Locale.ROOT, "Charge: %.1f%% (%.2f / %.2f MJ)",
                chargePct, storedMJ, maxMJ);
        String voltageLine = String.format(Locale.ROOT, "Voltage: %.1f V", voltage);
        String stateLabel = current > 0.05 ? "Discharging" : (current < -0.05 ? "Charging" : "Idle");
        String currentLine = String.format(Locale.ROOT, "Current: %.2f A (%s)", Math.abs(current), stateLabel);
        String tempLine = String.format(Locale.ROOT, "Temp:    %.1f C", tempC);
        String lifeLine = String.format(Locale.ROOT, "Life:    %.1f%%", lifePct);

        int tempColor = tempC >= 70.0 ? 0xFFFF6B6B : theme.mutedColor;

        g.drawString(this.font, tierLine, 12, 22, theme.readoutColor, false);
        int chargeWidth = this.font.width(chargeLine);
        g.drawString(this.font, chargeLine, Math.max(12, this.imageWidth - 12 - chargeWidth), 22, theme.labelColor, false);
        g.drawString(this.font, voltageLine, 14, 53, theme.readoutColor, false);
        g.drawString(this.font, currentLine, 14, 67, theme.labelColor, false);
        g.drawString(this.font, tempLine, 14, 81, tempColor, false);
        g.drawString(this.font, lifeLine, 14, 95, theme.labelColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
