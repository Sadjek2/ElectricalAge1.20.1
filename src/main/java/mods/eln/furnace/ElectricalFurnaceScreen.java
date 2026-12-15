package mods.eln.furnace;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnGuiWidgets;
import mods.eln.client.screen.ElnInstrumentWidgets;
import mods.eln.sim.PhysicalConstant;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * GUI screen for the Electrical Furnace.
 * <p>
 * Mirrors 1.7.10 {@code ElectricalFurnaceGuiDraw}: Auto/Manual shutdown toggle,
 * ON/OFF switch, interactive temperature setpoint gauge (0..800 °C relative),
 * voltage/power supply bar, smelting progress indicator, and 5 slots.
 */
public class ElectricalFurnaceScreen extends AbstractContainerScreen<ElectricalFurnaceMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/electrical_furnace.png");
    private static final int TEMP_X = 135;
    private static final int VOLT_X = 153;
    private static final int BAR_Y = 16;
    private static final int BAR_W = 14;
    private static final int BAR_H = 54;

    private static final int PROG_X = 34;
    private static final int PROG_Y = 58;
    private static final int PROG_W = 32;
    private static final int PROG_H = 8;

    private AbstractButton autoShutDownButton;
    private AbstractButton powerButton;
    private boolean draggingTemp = false;

    public ElectricalFurnaceScreen(ElectricalFurnaceMenu menu, Inventory playerInventory, Component title) {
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
        this.autoShutDownButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 7, topPos + 16, 49, 16,
                getAutoShutDownText(),
                menu::isAutoShutDown,
                () -> FurnaceNetwork.getChannel().sendToServer(
                        ElectricalFurnacePacket.toggleAutoShutDown(menu.getBlockPos()))
        ));
        this.powerButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 7, topPos + 34, 49, 16,
                getPowerButtonText(),
                menu::isPowerOn,
                () -> FurnaceNetwork.getChannel().sendToServer(
                        ElectricalFurnacePacket.togglePower(menu.getBlockPos()))
        ));
        updateButtonStates();
    }

    private Component getAutoShutDownText() {
        return Component.translatable(menu.isAutoShutDown()
                ? "gui.eln.furnace.auto_short"
                : "gui.eln.furnace.manual_short");
    }

    private Component getPowerButtonText() {
        return Component.translatable(menu.isPowerOn() ? "gui.eln.state.on" : "gui.eln.state.off");
    }

    private void updateButtonStates() {
        if (autoShutDownButton != null) {
            autoShutDownButton.setMessage(getAutoShutDownText());
        }
        if (powerButton != null) {
            powerButton.setMessage(getPowerButtonText());
            powerButton.active = !menu.isAutoShutDown();
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtonStates();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && ElnGuiWidgets.isMouseOver(
                (int) mouseX, (int) mouseY, leftPos + TEMP_X, topPos + BAR_Y, BAR_W, BAR_H)) {
            draggingTemp = true;
            sendTemperatureFromMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingTemp && button == 0) {
            sendTemperatureFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingTemp && button == 0) {
            draggingTemp = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void sendTemperatureFromMouse(double mouseY) {
        double innerTop = topPos + BAR_Y + 2.0;
        double innerHeight = BAR_H - 4.0;
        double frac = 1.0 - ((mouseY - innerTop) / innerHeight);
        frac = Math.max(0.0, Math.min(1.0, frac));
        // 1.7.10 uses 80 steps (10 °C each) from 0 to 800 °C relative
        int stepped = (int) Math.round(frac * 80.0) * 10;
        FurnaceNetwork.getChannel().sendToServer(
                ElectricalFurnacePacket.setTargetTemp(menu.getBlockPos(), stepped));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Smelting progress bar
        int fillW = (int) Math.round(menu.getSmeltProgress() * (PROG_W - 2));
        if (fillW > 0) {
            g.fill(leftPos + PROG_X + 1, topPos + PROG_Y + 1,
                    leftPos + PROG_X + 1 + fillW, topPos + PROG_Y + PROG_H - 1, 0xFFE68A24);
        }

        // Temperature gauge (0..800 °C relative)
        double tempFrac = menu.getTemperatureRel() / ElectricalFurnaceLogic.MAX_TARGET_TEMP_REL;
        int tempColor = tempFrac > 0.75 ? 0xFFD93B30 : (tempFrac > 0.35 ? 0xFFE67E1E : 0xFFD45B1E);
        ElnGuiWidgets.drawVerticalBar(g, leftPos + TEMP_X, topPos + BAR_Y, BAR_W, BAR_H, tempFrac, tempColor);

        // Target temperature setpoint line
        double targetFrac = Math.max(0.0, Math.min(1.0,
                menu.getTargetTemperatureRel() / ElectricalFurnaceLogic.MAX_TARGET_TEMP_REL));
        int markerY = topPos + BAR_Y + BAR_H - 2 - (int) Math.round(targetFrac * (BAR_H - 4));
        g.fill(leftPos + TEMP_X + 1, markerY - 1, leftPos + TEMP_X + BAR_W - 1, markerY + 1, 0xFFFFFFFF);

        // Voltage supply bar
        double voltFrac = menu.hasHeatingElement() ? (menu.getVoltage() / menu.getNominalVoltage()) : 0.0;
        int voltColor = voltFrac > 1.1 ? 0xFFD93B30 : 0xFF3898E0;
        ElnGuiWidgets.drawVerticalBar(g, leftPos + VOLT_X, topPos + BAR_Y, BAR_W, BAR_H, voltFrac, voltColor);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x3B342E, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFF3E4CE, true);

        String tempText = String.format(Locale.ROOT, "%.0f°C", menu.getTemperatureAbs());
        String powerText = String.format(Locale.ROOT, "%.0fW", menu.getHeaterPower());
        g.drawString(this.font, tempText, 94, 53, 0x9C3D12, false);
        g.drawString(this.font, powerText, 94, 61, 0x3E3731, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);

        if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + TEMP_X, topPos + BAR_Y, BAR_W, BAR_H)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.eln.furnace.temp_gauge"));
            lines.add(Component.translatable("gui.eln.furnace.temp_actual",
                    String.format(Locale.ROOT, "%.1f", menu.getTemperatureAbs())));
            lines.add(Component.translatable("gui.eln.furnace.temp_setpoint",
                    String.format(Locale.ROOT, "%.0f",
                            menu.getTargetTemperatureRel() + PhysicalConstant.ambientTemperatureCelsius)));
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, lines);
        } else if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + VOLT_X, topPos + BAR_Y, BAR_W, BAR_H)) {
            List<Component> lines = new ArrayList<>();
            if (menu.hasHeatingElement()) {
                lines.add(Component.translatable("gui.eln.voltage",
                        String.format(Locale.ROOT, "%.1f", menu.getVoltage())));
                lines.add(Component.translatable("gui.eln.power",
                        String.format(Locale.ROOT, "%.0f", menu.getHeaterPower())));
            } else {
                lines.add(Component.translatable("gui.eln.furnace.no_heater"));
            }
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, lines);
        }
    }
}
