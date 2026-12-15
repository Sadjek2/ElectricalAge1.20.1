package mods.eln.capacitor;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for {@link PowerCapacitorBlock}, displaying charge bar, capacitance,
 * nominal/live voltage, current, charge/discharge power, stored energy, and configuration slots.
 */
public class PowerCapacitorScreen extends AbstractContainerScreen<PowerCapacitorMenu> {
    private static final int BAR_X = 112;
    private static final int BAR_Y = 17;
    private static final int BAR_W = 14;
    private static final int BAR_H = 58;

    public PowerCapacitorScreen(PowerCapacitorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.HV_SWITCHGEAR;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawInventorySeparator(g, leftPos, topPos, imageWidth, 80, theme);
        ElnGuiWidgets.drawThemedPlayerInventorySlots(g, leftPos, topPos, theme);

        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 6, topPos + 17, 102, 61, theme);
        ElnGuiWidgets.drawAccentSlot(g, leftPos + PowerCapacitorMenu.REDSTONE_SLOT_X, topPos + PowerCapacitorMenu.REDSTONE_SLOT_Y, theme);
        ElnGuiWidgets.drawAccentSlot(g, leftPos + PowerCapacitorMenu.DIELECTRIC_SLOT_X, topPos + PowerCapacitorMenu.DIELECTRIC_SLOT_Y, theme);

        double pct = menu.getChargePercent() / 100.0;
        int color = pct > 0.9 ? 0xFFE6A100 : 0xFF4CE07A;
        ElnGuiWidgets.drawThemedVerticalGauge(g, leftPos + BAR_X, topPos + BAR_Y, BAR_W, BAR_H, pct, color, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.HV_SWITCHGEAR;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, theme.labelColor, false);

        String capLine = "C: " + formatUnit(menu.getCapacitance(), "F");
        String nomLine = "Unom: " + formatUnit(menu.getNominalVoltage(), "V");
        String voltLine = String.format(Locale.ROOT, "U: %.1f V (%.0f%%)", menu.getVoltage(), menu.getChargePercent());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());
        double power = menu.getPower();
        String stateTag = power > 0.05 ? "+" : (power < -0.05 ? "-" : "");
        String pwrLine = "P: " + stateTag + formatUnit(Math.abs(power), "W");
        String energyLine = "E: " + formatUnit(menu.getEnergy(), "J");

        g.drawString(this.font, capLine, 9, 19, theme.mutedColor, false);
        g.drawString(this.font, nomLine, 9, 29, theme.mutedColor, false);
        g.drawString(this.font, voltLine, 9, 39, theme.readoutColor, false);
        g.drawString(this.font, currLine, 9, 49, theme.labelColor, false);
        g.drawString(this.font, pwrLine, 9, 59, theme.labelColor, false);
        g.drawString(this.font, energyLine, 9, 69, theme.readoutColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()) {
            if (this.hoveredSlot.index == PowerCapacitorBlockEntity.SLOT_REDSTONE) {
                g.renderComponentTooltip(this.font, List.of(
                        Component.translatable("gui.eln.capacitor.slot_redstone"),
                        Component.translatable("gui.eln.capacitor.slot_redstone_hint")
                ), mouseX, mouseY);
            } else if (this.hoveredSlot.index == PowerCapacitorBlockEntity.SLOT_DIELECTRIC) {
                g.renderComponentTooltip(this.font, List.of(
                        Component.translatable("gui.eln.capacitor.slot_dielectric"),
                        Component.translatable("gui.eln.capacitor.slot_dielectric_hint")
                ), mouseX, mouseY);
            }
        } else if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + BAR_X, topPos + BAR_Y, BAR_W, BAR_H)) {
            g.renderComponentTooltip(this.font, List.of(
                    Component.literal(String.format(Locale.ROOT, "Charge: %.1f%%", menu.getChargePercent())),
                    Component.literal("Energy: " + formatUnit(menu.getEnergy(), "J") + " / " + formatUnit(menu.getMaxEnergy(), "J"))
            ), mouseX, mouseY);
        }
    }

    private static String formatUnit(double value, String unit) {
        double abs = Math.abs(value);
        if (abs >= 1e6) {
            return String.format(Locale.ROOT, "%.2f M%s", value / 1e6, unit);
        }
        if (abs >= 1e3) {
            return String.format(Locale.ROOT, "%.2f k%s", value / 1e3, unit);
        }
        if (abs >= 1.0 || abs == 0.0) {
            return String.format(Locale.ROOT, "%.2f %s", value, unit);
        }
        if (abs >= 1e-3) {
            return String.format(Locale.ROOT, "%.2f m%s", value * 1e3, unit);
        }
        return String.format(Locale.ROOT, "%.2f u%s", value * 1e6, unit);
    }
}
