package mods.eln.battery;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import mods.eln.network.ElnNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link BatteryChargerBlock} displaying live electrical telemetry,
 * an ON/OFF toggle button, and 4 battery charging slots with charge indicators.
 */
public class BatteryChargerScreen extends AbstractContainerScreen<BatteryChargerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/battery_charger.png");
    private AbstractButton togglePowerButton;

    public BatteryChargerScreen(BatteryChargerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        this.inventoryLabelX = 10;
        this.inventoryLabelY = 75;
    }

    @Override
    protected void init() {
        super.init();
        this.togglePowerButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 7, topPos + 51, 95, 16,
                getPowerButtonText(),
                menu::isPowerOn,
                () -> ElnNetwork.getChannel().sendToServer(
                        new ToggleBatteryChargerPacket(menu.getBlockPos())
                )
        ));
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        for (int i = 0; i < BatteryChargerBlockEntity.SLOT_COUNT; i++) {
            int sx = leftPos + BatteryChargerMenu.SLOT_X[i];
            int sy = topPos + BatteryChargerMenu.SLOT_Y[i];
            double pct = menu.getSlotChargePercent(i);
            int ledColor;
            if (pct < 0.0) {
                ledColor = 0xFF6B7777;
            } else if (pct >= 99.9) {
                ledColor = 0xFF34A853;
            } else {
                ledColor = 0xFFE09218;
            }
            g.fill(sx + 1, sy + 18, sx + 15, sy + 21, 0xFF3B4444);
            g.fill(sx + 2, sy + 19, sx + 14, sy + 20, ledColor);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x2C3838, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFF3E4CE, true);

        String voltLine = String.format(Locale.ROOT, "U: %.1f/%.0fV", menu.getVoltage(), menu.getNominalVoltage());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());
        String pwrLine = String.format(Locale.ROOT, "P: %.0f/%.0fW", menu.getPower(), menu.getNominalPower());

        g.drawString(this.font, voltLine, 10, 20, 0x1E5288, false);
        g.drawString(this.font, currLine, 10, 29, 0x3A3630, false);
        g.drawString(this.font, pwrLine, 10, 38, 0x1E6E38, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
