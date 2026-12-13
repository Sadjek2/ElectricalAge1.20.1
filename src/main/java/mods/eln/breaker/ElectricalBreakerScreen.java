package mods.eln.breaker;

import mods.eln.client.screen.ElnGuiWidgets;
import mods.eln.network.ElnNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link ElectricalBreakerBlock} allowing manual switch toggling,
 * min/max voltage trip threshold configuration, and live electrical/thermal telemetry.
 */
public class ElectricalBreakerScreen extends AbstractContainerScreen<ElectricalBreakerMenu> {
    private Button toggleSwitchButton;
    private EditBox voltageMinBox;
    private EditBox voltageMaxBox;
    private boolean initializedBoxes = false;

    public ElectricalBreakerScreen(ElectricalBreakerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
    }

    @Override
    protected void init() {
        super.init();
        this.toggleSwitchButton = addRenderableWidget(
                Button.builder(getToggleButtonText(), btn ->
                                ElnNetwork.getChannel().sendToServer(
                                        new UpdateBreakerPacket(
                                                menu.getBlockPos(),
                                                UpdateBreakerPacket.Action.TOGGLE_SWITCH,
                                                0.0
                                        )
                                ))
                        .bounds(leftPos + 12, topPos + 20, 152, 20)
                        .build()
        );

        this.voltageMinBox = addRenderableWidget(
                new EditBox(this.font, leftPos + 58, topPos + 46, 56, 16, Component.literal("Umin"))
        );
        this.voltageMinBox.setMaxLength(8);
        this.voltageMinBox.setValue(formatNum(menu.getVoltageMin()));

        addRenderableWidget(
                Button.builder(Component.translatable("gui.eln.breaker.set"), btn -> sendVoltageMin())
                        .bounds(leftPos + 120, topPos + 45, 44, 18)
                        .build()
        );

        this.voltageMaxBox = addRenderableWidget(
                new EditBox(this.font, leftPos + 58, topPos + 68, 56, 16, Component.literal("Umax"))
        );
        this.voltageMaxBox.setMaxLength(8);
        this.voltageMaxBox.setValue(formatNum(menu.getVoltageMax()));

        addRenderableWidget(
                Button.builder(Component.translatable("gui.eln.breaker.set"), btn -> sendVoltageMax())
                        .bounds(leftPos + 120, topPos + 67, 44, 18)
                        .build()
        );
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
        ElnGuiWidgets.drawPanel(g, leftPos, topPos, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);

        g.drawString(this.font, "U min:", 12, 50, 0x202020, false);
        g.drawString(this.font, "U max:", 12, 72, 0x202020, false);

        Component stateText = Component.translatable(menu.isSwitchClosed()
                ? "gui.eln.breaker.state_closed"
                : "gui.eln.breaker.state_open");
        g.drawString(this.font, stateText, 12, 92, menu.isSwitchClosed() ? 0x1E7E34 : 0x8B0000, false);

        String voltLine = String.format(Locale.ROOT, "Ua: %.1f V  Ub: %.1f V", menu.getAVoltage(), menu.getBVoltage());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());
        String thermalLine = String.format(Locale.ROOT, "Thermal: %.1f / %.1f C",
                menu.getThermalAccumulator(), menu.getThermalTripThreshold());

        g.drawString(this.font, voltLine, 12, 104, 0x202020, false);
        g.drawString(this.font, currLine, 12, 115, 0x202020, false);
        g.drawString(this.font, thermalLine, 12, 126, 0x202020, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
