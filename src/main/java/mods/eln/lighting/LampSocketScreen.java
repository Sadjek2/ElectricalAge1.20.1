package mods.eln.lighting;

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
 * GUI screen for {@link LampSocketBlockEntity}: bulb slot, Wired/LampSupply toggle, and channel name.
 */
public class LampSocketScreen extends AbstractContainerScreen<LampSocketMenu> {
    private boolean wireless;
    private Button modeButton;
    private EditBox channelInput;

    public LampSocketScreen(LampSocketMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
        this.wireless = menu.isInitialWireless();
    }

    @Override
    protected void init() {
        super.init();
        this.modeButton = addRenderableWidget(
                Button.builder(getModeButtonText(), btn -> {
                            wireless = !wireless;
                            modeButton.setMessage(getModeButtonText());
                            sendUpdate();
                        })
                        .bounds(leftPos + 54, topPos + 18, 110, 16)
                        .build()
        );

        this.channelInput = new EditBox(this.font, leftPos + 54, topPos + 38, 110, 16,
                Component.translatable("gui.eln.lamp_socket.channel"));
        this.channelInput.setMaxLength(48);
        this.channelInput.setValue(menu.getInitialChannel());
        this.channelInput.setResponder(val -> sendUpdate());
        addRenderableWidget(this.channelInput);
    }

    private Component getModeButtonText() {
        return Component.translatable(wireless ? "gui.eln.lamp_socket.mode_wireless" : "gui.eln.lamp_socket.mode_wired");
    }

    private void sendUpdate() {
        String channel = channelInput != null ? channelInput.getValue() : menu.getInitialChannel();
        LightingNetwork.getChannel().sendToServer(new UpdateLampSocketPacket(menu.getBlockPos(), wireless, channel));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (channelInput != null && channelInput.isFocused()) {
            if (keyCode == 256) { // Escape closes screen
                this.minecraft.player.closeContainer();
                return true;
            }
            if (channelInput.keyPressed(keyCode, scanCode, modifiers) || channelInput.canConsumeInput()) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.LIGHTING_WARM;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawInventorySeparator(g, leftPos, topPos, imageWidth, 80, theme);
        ElnGuiWidgets.drawThemedPlayerInventorySlots(g, leftPos, topPos, theme);
        ElnGuiWidgets.drawAccentSlot(g, leftPos + LampSocketMenu.BULB_SLOT_X, topPos + LampSocketMenu.BULB_SLOT_Y, theme);
        ElnGuiWidgets.drawThemedSlot(g, leftPos + LampSocketMenu.CABLE_SLOT_X, topPos + LampSocketMenu.CABLE_SLOT_Y, theme);

        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 52, topPos + 56, 114, 21, theme);
        ElnGuiWidgets.drawStatusLed(g, leftPos + 158, topPos + 61, menu.getLightLevel() > 0, 0xFFFFD166, 0xFF3E352B);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.LIGHTING_WARM;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, theme.labelColor, false);

        g.drawString(this.font, Component.translatable("gui.eln.lamp_socket.slot_bulb"), 6, 24, theme.mutedColor, false);
        g.drawString(this.font, Component.translatable("gui.eln.lamp_socket.slot_cable"), 6, 48, theme.mutedColor, false);

        String info = String.format(Locale.ROOT, "%.1f V | L:%d | %.0f%%",
                menu.getVoltage(), menu.getLightLevel(), menu.getBulbLifePercent());
        g.drawString(this.font, info, 55, 58, theme.readoutColor, false);
        if (!menu.hasCable()) {
            g.drawString(this.font, Component.translatable("gui.eln.lamp_socket.no_cable"), 55, 68, 0xFFFF6B6B, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()) {
            if (this.hoveredSlot.index == LampSocketBlockEntity.SLOT_BULB) {
                g.renderTooltip(this.font, Component.translatable("gui.eln.lamp_socket.tooltip_bulb"), mouseX, mouseY);
            } else if (this.hoveredSlot.index == LampSocketBlockEntity.SLOT_CABLE) {
                g.renderTooltip(this.font, Component.translatable("gui.eln.lamp_socket.tooltip_cable"), mouseX, mouseY);
            }
        }
    }
}
