package mods.eln.capacitor;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnGuiWidgets;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for {@link PowerCapacitorBlock}, displaying charge bar, capacitance,
 * nominal/live voltage, current, charge/discharge power, stored energy, and configuration slots.
 */
public class PowerCapacitorScreen extends AbstractContainerScreen<PowerCapacitorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/power_capacitor.png");
    private static final int BAR_X = 113;
    private static final int BAR_Y = 18;
    private static final int BAR_W = 12;
    private static final int BAR_H = 47;

    public PowerCapacitorScreen(PowerCapacitorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        this.inventoryLabelX = 10;
        this.inventoryLabelY = 75;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        double pct = Math.max(0.0, Math.min(1.0, menu.getChargePercent() / 100.0));
        int color = pct > 0.9 ? 0xFFE09218 : 0xFF34A853;
        int fillH = (int) Math.round(pct * BAR_H);
        if (fillH > 0) {
            int fy = topPos + BAR_Y + BAR_H - fillH;
            g.fill(leftPos + BAR_X, fy, leftPos + BAR_X + BAR_W, topPos + BAR_Y + BAR_H, color);
            g.fill(leftPos + BAR_X + 1, fy, leftPos + BAR_X + 3, topPos + BAR_Y + BAR_H, 0x44FFFFFF);
        }

        // Compact analog voltage dial below the 2 config slots
        double voltFrac = menu.getVoltage() / Math.max(1.0, menu.getNominalVoltage());
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 150, topPos + 59, 13, voltFrac, 0.85);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x32363E, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFF3E4CE, true);

        String capLine = "C:" + formatUnit(menu.getCapacitance(), "F") + " " + formatUnit(menu.getNominalVoltage(), "V");
        String voltLine = String.format(Locale.ROOT, "U: %.1fV (%.0f%%)", menu.getVoltage(), menu.getChargePercent());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());
        double power = menu.getPower();
        String stateTag = power > 0.05 ? "+" : (power < -0.05 ? "-" : "");
        String pwrLine = "P: " + stateTag + formatUnit(Math.abs(power), "W");
        String energyLine = "E: " + formatUnit(menu.getEnergy(), "J");

        g.drawString(this.font, capLine, 9, 18, 0x524D45, false);
        g.drawString(this.font, voltLine, 9, 28, 0x1E5288, false);
        g.drawString(this.font, currLine, 9, 38, 0x3A3630, false);
        g.drawString(this.font, pwrLine, 9, 48, 0x3A3630, false);
        g.drawString(this.font, energyLine, 9, 58, 0x9C3D12, false);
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
