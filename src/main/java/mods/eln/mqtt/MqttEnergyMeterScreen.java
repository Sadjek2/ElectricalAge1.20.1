package mods.eln.mqtt;

import mods.eln.ElnMod;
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
 * GUI screen for {@link MqttEnergyMeterBlockEntity}.
 */
public class MqttEnergyMeterScreen extends AbstractContainerScreen<MqttEnergyMeterMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/mqtt_energy_meter.png");
    private boolean closed;
    private EditBox nameInput;
    private AbstractButton toggleButton;

    public MqttEnergyMeterScreen(MqttEnergyMeterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 132;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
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

        this.toggleButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 12, topPos + 43, 74, 18,
                getToggleText(),
                () -> closed,
                () -> {
                    closed = !closed;
                    toggleButton.setMessage(getToggleText());
                    sendUpdate(false);
                }
        ));

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 90, topPos + 43, 74, 18,
                Component.translatable("gui.eln.mqtt.reset"),
                () -> sendUpdate(true)
        ));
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Live semicircular analog wattmeter dial on bottom-right
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 149, topPos + 109, 16,
                Math.abs(menu.getPowerW()) / 2000.0, 0.85);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x2E343E, false);
        String line1 = String.format(Locale.ROOT, "%.1fV %.2fA", menu.getVoltageV(), menu.getCurrentA());
        String line2 = String.format(Locale.ROOT, "%dW  %.1fWh", menu.getPowerW(), menu.getEnergyWh());
        String line3 = menu.isMqttConnected() ? "MQTT: Online" : "MQTT: Offline";
        g.drawString(this.font, line1, 12, 71, 0x1E5288, false);
        g.drawString(this.font, line2, 12, 85, 0x9C3D12, false);
        g.drawString(this.font, line3, 12, 102, menu.isMqttConnected() ? 0x1E6E38 : 0xA82424, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
