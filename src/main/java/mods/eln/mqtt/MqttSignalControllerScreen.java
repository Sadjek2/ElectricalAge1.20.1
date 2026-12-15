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
 * GUI screen for {@link MqttSignalControllerBlockEntity}.
 */
public class MqttSignalControllerScreen extends AbstractContainerScreen<MqttSignalControllerMenu> {
    private static final String[] PORT_LABELS = {"F", "R", "B", "L"};

    private final boolean[] outputModes = new boolean[MqttSignalControllerCore.PORT_COUNT];
    private final double[] targets = new double[MqttSignalControllerCore.PORT_COUNT];
    private final Button[] modeButtons = new Button[MqttSignalControllerCore.PORT_COUNT];
    private EditBox nameInput;

    public MqttSignalControllerScreen(MqttSignalControllerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            outputModes[i] = menu.isInitialOutput(i);
            targets[i] = menu.getInitialTarget(i);
        }
    }

    @Override
    protected void init() {
        super.init();
        this.nameInput = new EditBox(this.font, leftPos + 12, topPos + 20, 152, 16,
                Component.translatable("gui.eln.mqtt.name"));
        this.nameInput.setMaxLength(48);
        this.nameInput.setValue(menu.getInitialName());
        this.nameInput.setResponder(v -> sendUpdate());
        addRenderableWidget(this.nameInput);

        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            final int idx = i;
            int y = topPos + 42 + i * 22;
            modeButtons[i] = addRenderableWidget(Button.builder(getModeLabel(idx), b -> {
                outputModes[idx] = !outputModes[idx];
                modeButtons[idx].setMessage(getModeLabel(idx));
                sendUpdate();
            }).bounds(leftPos + 28, y, 48, 18).build());

            addRenderableWidget(Button.builder(Component.literal("-"), b -> {
                targets[idx] = Math.max(0.0, Math.round((targets[idx] - 1.0) * 10.0) / 10.0);
                sendUpdate();
            }).bounds(leftPos + 80, y, 18, 18).build());

            addRenderableWidget(Button.builder(Component.literal("+"), b -> {
                targets[idx] = Math.min(5.0, Math.round((targets[idx] + 1.0) * 10.0) / 10.0);
                sendUpdate();
            }).bounds(leftPos + 100, y, 18, 18).build());
        }
    }

    private Component getModeLabel(int idx) {
        return Component.literal(outputModes[idx] ? "OUT" : "IN");
    }

    private void sendUpdate() {
        String name = nameInput != null ? nameInput.getValue() : menu.getInitialName();
        MqttNetwork.getChannel().sendToServer(
                new UpdateMqttSignalPacket(menu.getBlockPos(), name, outputModes.clone(), targets.clone()));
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
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            int rowY = topPos + 43 + i * 22;
            ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 120, rowY, 44, 15, theme);
            ElnGuiWidgets.drawStatusLed(g, leftPos + 157, rowY + 5, outputModes[i], 0xFF4CE07A, 0xFF5AD1F5);
        }
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 8, topPos + 129, imageWidth - 16, 14, theme);
        ElnGuiWidgets.drawStatusLed(g, leftPos + imageWidth - 18, topPos + 134, menu.isMqttConnected(), 0xFF4CE07A, 0xFFFF5252);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SCADA_TELEMETRY;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            int y = 47 + i * 22;
            g.drawString(this.font, PORT_LABELS[i], 12, y, theme.labelColor, false);
            String vStr = String.format(Locale.ROOT, "%.1fV", menu.getMeasuredVoltage(i));
            g.drawString(this.font, vStr, 124, y, theme.readoutColor, false);
        }
        String status = menu.isMqttConnected() ? "MQTT: Connected" : "MQTT: Offline";
        g.drawString(this.font, status, 12, 132, menu.isMqttConnected() ? 0xFF5CE094 : 0xFFFF6B6B, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
