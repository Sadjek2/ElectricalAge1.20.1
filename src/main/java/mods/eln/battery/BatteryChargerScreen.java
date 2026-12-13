package mods.eln.battery;

import mods.eln.client.screen.ElnGuiWidgets;
import mods.eln.network.ElnNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link BatteryChargerBlock} displaying live electrical telemetry,
 * an ON/OFF toggle button, and 4 battery charging slots with charge indicators.
 */
public class BatteryChargerScreen extends AbstractContainerScreen<BatteryChargerMenu> {
    private Button togglePowerButton;

    public BatteryChargerScreen(BatteryChargerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        this.togglePowerButton = addRenderableWidget(
                Button.builder(getPowerButtonText(), btn ->
                                ElnNetwork.getChannel().sendToServer(
                                        new ToggleBatteryChargerPacket(menu.getBlockPos())
                                ))
                        .bounds(leftPos + 8, topPos + 58, 92, 18)
                        .build()
        );
    }

    private Component getPowerButtonText() {
        return Component.translatable(menu.isPowerOn()
                ? "gui.eln.battery_charger.power_on"
                : "gui.eln.battery_charger.power_off");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (togglePowerButton != null) {
            togglePowerButton.setMessage(getPowerButtonText());
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiWidgets.drawPanel(g, leftPos, topPos, imageWidth, imageHeight);
        ElnGuiWidgets.drawPlayerInventorySlots(g, leftPos, topPos);

        for (int i = 0; i < BatteryChargerBlockEntity.SLOT_COUNT; i++) {
            int sx = leftPos + BatteryChargerMenu.SLOT_X[i];
            int sy = topPos + BatteryChargerMenu.SLOT_Y[i];
            ElnGuiWidgets.drawSlot(g, sx, sy);

            double pct = menu.getSlotChargePercent(i);
            int ledColor;
            if (pct < 0.0) {
                ledColor = 0xFF555555;
            } else if (pct >= 99.9) {
                ledColor = 0xFF2EA043;
            } else {
                ledColor = 0xFFE6A100;
            }
            g.fill(sx + 2, sy + 18, sx + 14, sy + 20, ledColor);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);

        String voltLine = String.format(Locale.ROOT, "U: %.1f / %.0f V", menu.getVoltage(), menu.getNominalVoltage());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());
        String pwrLine = String.format(Locale.ROOT, "P: %.1f / %.0f W", menu.getPower(), menu.getNominalPower());

        g.drawString(this.font, voltLine, 8, 20, 0x202020, false);
        g.drawString(this.font, currLine, 8, 31, 0x202020, false);
        g.drawString(this.font, pwrLine, 8, 42, 0x202020, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
