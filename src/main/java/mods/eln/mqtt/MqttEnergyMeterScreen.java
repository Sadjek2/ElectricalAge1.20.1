package mods.eln.mqtt;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link MqttEnergyMeterBlockEntity}.
 */
public class MqttEnergyMeterScreen extends AbstractContainerScreen<MqttEnergyMeterMenu> {
    private boolean closed;
    private EditBox nameInput;
    private Button toggleButton;

    public MqttEnergyMeterScreen(MqttEnergyMeterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 132;
        this.closed = menu.isInitialClosed();
    }

    @Override
    protected void init() {
        super.init();
        this.nameInput = new EditBox(this.font, leftPos + 12, topPos + 22, 152, 16,
                Component.translatable("gui.eln.mqtt.name"));
        this.nameInput.setMaxLength(48);
        this.nameInput.setValue(menu.getInitialName());
        this.nameInput.setResponder(v -> sendUpdate(false));
        addRenderableWidget(this.nameInput);

        this.toggleButton = addRenderableWidget(
                Button.builder(getToggleText(), b -> {
                            closed = !closed;
                            toggleButton.setMessage(getToggleText());
                            sendUpdate(false);
                        })
                        .bounds(leftPos + 12, topPos + 44, 74, 18)
                        .build()
        );

        addRenderableWidget(
                Button.builder(Component.translatable("gui.eln.mqtt.reset"), b -> sendUpdate(true))
                        .bounds(leftPos + 90, topPos + 44, 74, 18)
                        .build()
        );
    }

    private Component getToggleText() {
        return Component.translatable(closed ? "gui.eln.mqtt.closed" : "gui.eln.mqtt.open");
    }

    private void sendUpdate(boolean resetEnergy) {
        String name = nameInput != null ? nameInput.getValue() : menu.getInitialName();
        MqttNetwork.getChannel().sendToServer(new UpdateMqttMeterPacket(menu.getBlockPos(), name, closed, resetEnergy));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameInput != null && nameInput.isFocused()) {
            if (keyCode == 256) {
                this.minecraft.player.closeContainer();
                return true;
            }
            if (nameInput.keyPressed(keyCode, scanCode, modifiers) || nameInput.canConsumeInput()) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SCADA_TELEMETRY;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 8, topPos + 66, imageWidth - 16, 48, theme);
        ElnGuiWidgets.drawStatusLed(g, leftPos + imageWidth - 18, topPos + 100, menu.isMqttConnected(), 0xFF4CE07A, 0xFFFF5252);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SCADA_TELEMETRY;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        String line1 = String.format(Locale.ROOT, "%.1f V | %.2f A | %d W",
                menu.getVoltageV(), menu.getCurrentA(), menu.getPowerW());
        String line2 = String.format(Locale.ROOT, "Energy: %.1f Wh", menu.getEnergyWh());
        String line3 = menu.isMqttConnected() ? "MQTT: Connected" : "MQTT: Offline";
        g.drawString(this.font, line1, 12, 70, theme.readoutColor, false);
        g.drawString(this.font, line2, 12, 84, theme.labelColor, false);
        g.drawString(this.font, line3, 12, 98, menu.isMqttConnected() ? 0xFF5CE094 : 0xFFFF6B6B, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
