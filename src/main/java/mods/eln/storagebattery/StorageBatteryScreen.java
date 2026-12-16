package mods.eln.storagebattery;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link StorageBatteryBlock}, displaying tier, charge percentage &amp; energy bar,
 * terminal voltage, current, temperature, and battery health ({@code life}).
 */
public class StorageBatteryScreen extends AbstractContainerScreen<StorageBatteryMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/storage_battery.png");

    public StorageBatteryScreen(StorageBatteryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 236;
        this.imageHeight = 128;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Glass cell-charge bar (12..224, 34..44)
        double charge = Math.max(0.0, Math.min(1.0, menu.getCharge()));
        int barX = leftPos + 12;
        int barY = topPos + 34;
        int barW = imageWidth - 24;
        int barH = 10;
        g.fill(barX, barY, barX + barW, barY + barH, 0xFF424D4D);
        g.fill(barX + 1, barY + 1, barX + barW - 1, barY + barH - 1, 0xFF283030);
        int fillW = (int) Math.round((barW - 2) * charge);
        int fillColor = charge > 0.25 ? 0xFF34A853 : 0xFFE09218;
        if (fillW > 0) {
            g.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, fillColor);
            g.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + 2, 0x44FFFFFF);
        }

        // Live semicircular analog charge dial on right
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 202, topPos + 92, 20, charge, 0.99);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x2C3838, false);

        StorageBatteryTier tier = menu.getTier();
        double chargePct = menu.getCharge() * 100.0;
        double storedMJ = menu.getStoredEnergyJ() / 1_000_000.0;
        double maxMJ = menu.getMaxEnergyJ() / 1_000_000.0;
        double voltage = menu.getTerminalVoltage();
        double current = menu.getCurrent();
        double tempC = menu.getTemperatureCelsius();
        double lifePct = menu.getLife() * 100.0;

        String tierLine = "Tier: " + tier.getDisplayLabel();
        String chargeLine = String.format(Locale.ROOT, "%.1f%% (%.2f/%.2f MJ)", chargePct, storedMJ, maxMJ);
        String voltageLine = String.format(Locale.ROOT, "Voltage: %.1f V", voltage);
        String stateLabel = current > 0.05 ? "Dischg" : (current < -0.05 ? "Chg" : "Idle");
        String currentLine = String.format(Locale.ROOT, "Current: %.2f A (%s)", Math.abs(current), stateLabel);
        String tempLine = String.format(Locale.ROOT, "Temp: %.1f C", tempC);
        String lifeLine = String.format(Locale.ROOT, "Life: %.1f%%", lifePct);

        int tempColor = tempC >= 70.0 ? 0xA82424 : 0x9C3D12;

        g.drawString(this.font, tierLine, 12, 22, 0x1E5288, false);
        int chargeWidth = this.font.width(chargeLine);
        g.drawString(this.font, chargeLine, Math.max(12, this.imageWidth - 12 - chargeWidth), 22, 0x3A3630, false);
        g.drawString(this.font, voltageLine, 14, 54, 0x1E5288, false);
        g.drawString(this.font, currentLine, 14, 68, 0x3A3630, false);
        g.drawString(this.font, tempLine, 14, 82, tempColor, false);
        g.drawString(this.font, lifeLine, 14, 96, 0x1E6E38, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
