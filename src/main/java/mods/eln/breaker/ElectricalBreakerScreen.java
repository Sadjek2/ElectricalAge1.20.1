package mods.eln.breaker;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import mods.eln.network.ElnNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link ElectricalBreakerBlock} allowing manual switch toggling,
 * min/max voltage trip threshold configuration, and live electrical/thermal telemetry.
 */
public class ElectricalBreakerScreen extends AbstractContainerScreen<ElectricalBreakerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/electrical_breaker.png");
    private AbstractButton toggleSwitchButton;
    private EditBox voltageMinBox;
    private EditBox voltageMaxBox;
    private boolean initializedBoxes = false;

    public ElectricalBreakerScreen(ElectricalBreakerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.toggleSwitchButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 10, topPos + 19, 156, 18,
                getToggleButtonText(),
                menu::isSwitchClosed,
                () -> ElnNetwork.getChannel().sendToServer(
                        new UpdateBreakerPacket(
                                menu.getBlockPos(),
                                UpdateBreakerPacket.Action.TOGGLE_SWITCH,
                                0.0
                        )
                )
        ));

        this.voltageMinBox = addRenderableWidget(
                new EditBox(this.font, leftPos + 56, topPos + 45, 58, 16, Component.literal("Umin"))
        );
        this.voltageMinBox.setMaxLength(8);
        this.voltageMinBox.setValue(formatNum(menu.getVoltageMin()));

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 118, topPos + 44, 46, 18,
                Component.translatable("gui.eln.breaker.set"),
                this::sendVoltageMin
        ));

        this.voltageMaxBox = addRenderableWidget(
                new EditBox(this.font, leftPos + 56, topPos + 66, 58, 16, Component.literal("Umax"))
        );
        this.voltageMaxBox.setMaxLength(8);
        this.voltageMaxBox.setValue(formatNum(menu.getVoltageMax()));

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 118, topPos + 65, 46, 18,
                Component.translatable("gui.eln.breaker.set"),
                this::sendVoltageMax
        ));
        this.initializedBoxes = false;
    }

    private static String formatNum(double val) {
        return String.format(Locale.ROOT, "%.1f", val);
    }

    private void sendVoltageMin() {
        try {
            double val = Double.parseDouble(voltageMinBox.getValue().trim());
            if (Double.isFinite(val)) {
                ElnNetwork.getChannel().sendToServer(
                        new UpdateBreakerPacket(menu.getBlockPos(), UpdateBreakerPacket.Action.SET_VOLTAGE_MIN, val)
                );
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private void sendVoltageMax() {
        try {
            double val = Double.parseDouble(voltageMaxBox.getValue().trim());
            if (Double.isFinite(val)) {
                ElnNetwork.getChannel().sendToServer(
                        new UpdateBreakerPacket(menu.getBlockPos(), UpdateBreakerPacket.Action.SET_VOLTAGE_MAX, val)
                );
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private Component getToggleButtonText() {
        return Component.translatable(menu.isSwitchClosed()
                ? "gui.eln.breaker.switch_closed"
                : "gui.eln.breaker.switch_open");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (toggleSwitchButton != null) {
            toggleSwitchButton.setMessage(getToggleButtonText());
        }
        if (!initializedBoxes && (menu.getVoltageMax() > 0.0 || menu.getVoltageMin() > 0.0)) {
            if (!voltageMinBox.isFocused()) {
                voltageMinBox.setValue(formatNum(menu.getVoltageMin()));
            }
            if (!voltageMaxBox.isFocused()) {
                voltageMaxBox.setValue(formatNum(menu.getVoltageMax()));
            }
            initializedBoxes = true;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (voltageMinBox != null && voltageMinBox.isFocused()) {
            if (voltageMinBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (keyCode != 256) {
                return true;
            }
        }
        if (voltageMaxBox != null && voltageMaxBox.isFocused()) {
            if (voltageMaxBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (keyCode != 256) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Live semicircular analog thermal-trip gauge on right side
        double thermalFrac = menu.getThermalAccumulator() / Math.max(1.0, menu.getThermalTripThreshold());
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 145, topPos + 126, 17, thermalFrac, 0.70);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x32363E, false);

        g.drawString(this.font, "U min:", 14, 49, 0x2F343C, false);
        g.drawString(this.font, "U max:", 14, 70, 0x2F343C, false);

        Component stateText = Component.translatable(menu.isSwitchClosed()
                ? "gui.eln.breaker.state_closed"
                : "gui.eln.breaker.state_open");
        g.drawString(this.font, stateText, 12, 99, menu.isSwitchClosed() ? 0x1E6E38 : 0xA82424, false);

        String voltLine = String.format(Locale.ROOT, "Ua:%.1fV Ub:%.1fV", menu.getAVoltage(), menu.getBVoltage());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());
        String thermalLine = String.format(Locale.ROOT, "T: %.0f / %.0f C",
                menu.getThermalAccumulator(), menu.getThermalTripThreshold());

        g.drawString(this.font, voltLine, 12, 110, 0x1E5288, false);
        g.drawString(this.font, currLine, 12, 120, 0x3A3630, false);
        g.drawString(this.font, thermalLine, 12, 130, 0x9C3D12, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
