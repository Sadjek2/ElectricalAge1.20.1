package mods.eln.client.screen;

import mods.eln.ElnMod;
import mods.eln.menu.FuelGeneratorMenu;
import mods.eln.network.ElnNetwork;
import mods.eln.network.ToggleFuelGeneratorPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for the 50V / 200V Fuel Generator.
 */
public class FuelGeneratorScreen extends AbstractContainerScreen<FuelGeneratorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/fuel_generator.png");
    private static final int TANK_X = 12;
    private static final int TANK_Y = 19;
    private static final int TANK_W = 12;
    private static final int TANK_H = 44;

    private static final int VOLT_CX = 148;
    private static final int VOLT_CY = 36;
    private static final int PWR_CX = 148;
    private static final int PWR_CY = 61;
    private static final int DIAL_R = 13;

    private AbstractButton toggleButton;

    public FuelGeneratorScreen(FuelGeneratorMenu menu, Inventory playerInventory, Component title) {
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
        this.toggleButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 55, topPos + 17, 70, 17,
                getToggleButtonText(),
                menu::isRunning,
                () -> ElnNetwork.getChannel().sendToServer(new ToggleFuelGeneratorPacket(menu.getBlockPos()))
        ));
    }

    private Component getToggleButtonText() {
        return Component.translatable(menu.isRunning() ? "gui.eln.state.on" : "gui.eln.state.off");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (toggleButton != null) {
            toggleButton.setMessage(getToggleButtonText());
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Glass fuel sight-tube fill (gasoline gold with glass reflection & graduation ticks)
        double tankFrac = Math.max(0.0, Math.min(1.0, menu.getTankFraction()));
        int fillH = (int) Math.round(tankFrac * TANK_H);
        if (fillH > 0) {
            int fy = topPos + TANK_Y + TANK_H - fillH;
            g.fill(leftPos + TANK_X, fy, leftPos + TANK_X + TANK_W, topPos + TANK_Y + TANK_H, 0xFFE2B944);
            g.fill(leftPos + TANK_X + 1, fy, leftPos + TANK_X + 3, topPos + TANK_Y + TANK_H, 0xFFF7DC7E);
            g.fill(leftPos + TANK_X, fy, leftPos + TANK_X + TANK_W, fy + 1, 0xFFFFF0A8);
        }
        for (int i = 1; i <= 3; i++) {
            int ty = topPos + TANK_Y + (TANK_H * i) / 4;
            g.fill(leftPos + TANK_X + TANK_W - 3, ty, leftPos + TANK_X + TANK_W, ty + 1, 0x88FFFFFF);
        }

        // Dual semicircular analog dials: top = Voltage, bottom = Power load
        double voltFrac = menu.getVoltage() / Math.max(1.0, menu.getMaxVoltage());
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + VOLT_CX, topPos + VOLT_CY, DIAL_R, voltFrac, 0.90);

        double powerFrac = menu.getPower() / Math.max(1.0, menu.getNominalPower());
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + PWR_CX, topPos + PWR_CY, DIAL_R, powerFrac, 0.80);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x32382E, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFF3E4CE, true);

        String voltLine = String.format(Locale.ROOT, "%.1f/%dV", menu.getVoltage(), menu.getMaxVoltage());
        String powerLine = String.format(Locale.ROOT, "%.0f/%dW", menu.getPower(), menu.getNominalPower());
        String tempLine = String.format(Locale.ROOT, "%.1fA %.0fC", menu.getCurrent(), menu.getTemperature());

        g.drawString(this.font, voltLine, 58, 39, 0x1E5288, false);
        g.drawString(this.font, powerLine, 58, 48, 0x9C3D12, false);
        g.drawString(this.font, tempLine, 58, 57, 0x3E3A32, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);

        if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + TANK_X, topPos + TANK_Y, TANK_W, TANK_H)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.fuel_tank",
                            String.format(Locale.ROOT, "%.1f", menu.getTankFraction() * 100.0))
            ));
        } else if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + VOLT_CX - DIAL_R, topPos + VOLT_CY - DIAL_R, DIAL_R * 2, DIAL_R + 4)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.voltage",
                            String.format(Locale.ROOT, "%.1f", menu.getVoltage()))
            ));
        } else if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + PWR_CX - DIAL_R, topPos + PWR_CY - DIAL_R, DIAL_R * 2, DIAL_R + 4)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.power",
                            String.format(Locale.ROOT, "%.0f", menu.getPower()))
            ));
        }
    }
}
