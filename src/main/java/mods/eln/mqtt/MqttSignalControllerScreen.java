package mods.eln.mqtt;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnGuiWidgets;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link MqttSignalControllerBlockEntity}.
 */
public class MqttSignalControllerScreen extends AbstractContainerScreen<MqttSignalControllerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/mqtt_signal_controller.png");
    private static final String[] PORT_LABELS = {"F", "R", "B", "L"};

    private final boolean[] outputModes = new boolean[MqttSignalControllerCore.PORT_COUNT];
    private final double[] targets = new double[MqttSignalControllerCore.PORT_COUNT];
    private final AbstractButton[] modeButtons = new AbstractButton[MqttSignalControllerCore.PORT_COUNT];
    private EditBox nameInput;

    public MqttSignalControllerScreen(MqttSignalControllerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            outputModes[i] = menu.isInitialOutput(i);
            targets[i] = menu.getInitialTarget(i);
        }
    }

    @Override
    protected void init() {
        super.init();
        this.nameInput = new EditBox(this.font, leftPos + 12, topPos + 19, 152, 16,
                Component.translatable("gui.eln.mqtt.name"));
        this.nameInput.setMaxLength(48);
        this.nameInput.setValue(menu.getInitialName());
        this.nameInput.setResponder(v -> sendUpdate());
        addRenderableWidget(this.nameInput);

        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            final int idx = i;
            int y = topPos + 40 + i * 21;
            modeButtons[i] = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                    leftPos + 26, y, 50, 17,
                    getModeLabel(idx),
                    () -> outputModes[idx],
                    () -> {
                        outputModes[idx] = !outputModes[idx];
                        modeButtons[idx].setMessage(getModeLabel(idx));
                        sendUpdate();
                    }));

            addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 80, y, 17, 17, Component.literal("-"), () -> {
                        targets[idx] = Math.max(0.0, Math.round((targets[idx] - 1.0) * 10.0) / 10.0);
                        sendUpdate();
                    }));

            addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 99, y, 17, 17, Component.literal("+"), () -> {
                        targets[idx] = Math.min(5.0, Math.round((targets[idx] + 1.0) * 10.0) / 10.0);
                        sendUpdate();
                    }));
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            int rowY = topPos + 41 + i * 21;
            g.fill(leftPos + 120, rowY, leftPos + 164, rowY + 15, 0xFF68645A);
            g.fill(leftPos + 121, rowY + 1, leftPos + 163, rowY + 14, 0xFFDEDAD0);
            ElnGuiWidgets.drawStatusLed(g, leftPos + 156, rowY + 5, outputModes[i], 0xFF34A853, 0xFF2E78B8);
        }
        ElnGuiWidgets.drawStatusLed(g, leftPos + imageWidth - 18, topPos + 133, menu.isMqttConnected(), 0xFF34A853, 0xFFD93B30);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x2E343E, false);
        for (int i = 0; i < MqttSignalControllerCore.PORT_COUNT; i++) {
            int y = 44 + i * 21;
            g.drawString(this.font, PORT_LABELS[i], 13, y, 0x32363E, false);
            String vStr = String.format(Locale.ROOT, "%.1fV", menu.getMeasuredVoltage(i));
            g.drawString(this.font, vStr, 124, y, 0x1E5288, false);
        }
        String status = menu.isMqttConnected() ? "MQTT: Connected" : "MQTT: Offline";
        g.drawString(this.font, status, 12, 131, menu.isMqttConnected() ? 0x1E6E38 : 0xA82424, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
