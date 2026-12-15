package mods.eln.lighting;

import mods.eln.ElnMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link LampSocketBlockEntity}: bulb slot, Wired/LampSupply toggle, and channel name.
 */
public class LampSocketScreen extends AbstractContainerScreen<LampSocketMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/lamp_socket.png");
    private boolean wireless;
    private Button modeButton;
    private EditBox channelInput;

    public LampSocketScreen(LampSocketMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 73;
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
                        .bounds(leftPos + 52, topPos + 17, 116, 16)
                        .build()
        );

        this.channelInput = new EditBox(this.font, leftPos + 52, topPos + 36, 116, 15,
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        if (menu.getLightLevel() > 0) {
            g.blit(TEXTURE, leftPos + 10, topPos + 22, 176, 0, 12, 12);
        }
        if (menu.hasCable()) {
            g.blit(TEXTURE, leftPos + 10, topPos + 46, 176, 16, 12, 12);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 11, this.titleLabelY, 0x3E372E, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x423C34, false);

        if (!menu.hasCable()) {
            g.drawString(this.font, Component.translatable("gui.eln.lamp_socket.no_cable"), 56, 58, 0xA82424, false);
        } else {
            String info = String.format(Locale.ROOT, "%.1f V | L:%d | %.0f%%",
                    menu.getVoltage(), menu.getLightLevel(), menu.getBulbLifePercent());
            g.drawString(this.font, info, 56, 58, 0x38312A, false);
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
