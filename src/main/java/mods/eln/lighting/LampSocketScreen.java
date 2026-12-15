package mods.eln.lighting;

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
 * GUI screen for {@link LampSocketBlockEntity}: bulb slot, Wired/LampSupply toggle, and channel name.
 */
public class LampSocketScreen extends AbstractContainerScreen<LampSocketMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/lamp_socket.png");
    private boolean wireless;
    private boolean sideTabOpen = false;
    private AbstractButton modeButton;
    private EditBox channelInput;
    private final float[] voltageHistory = new float[40];
    private int historyCount = 0;
    private int historyWriteIdx = 0;

    public LampSocketScreen(LampSocketMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 74;
        this.wireless = menu.isInitialWireless();
    }

    @Override
    protected void init() {
        super.init();
        this.modeButton = addRenderableWidget(new ElnInstrumentWidgets.DinPushButton(
                leftPos + 52, topPos + 17, 116, 16,
                getModeButtonText(),
                () -> wireless,
                0xFF3DA86E,
                0xFFD48A28,
                () -> {
                    wireless = !wireless;
                    modeButton.setMessage(getModeButtonText());
                    sendUpdate();
                }
        ));

        this.channelInput = new EditBox(this.font, leftPos + 52, topPos + 35, 116, 15,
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
    protected void containerTick() {
        super.containerTick();
        voltageHistory[historyWriteIdx] = (float) Math.max(0.0, menu.getVoltage());
        historyWriteIdx = (historyWriteIdx + 1) % voltageHistory.length;
        if (historyCount < voltageHistory.length) {
            historyCount++;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int tabX = leftPos + imageWidth - 2;
            int tabY = topPos + 16;
            int tabW = sideTabOpen ? 78 : 18;
            int tabH = sideTabOpen ? 62 : 26;
            if (mouseX >= tabX && mouseX <= tabX + tabW && mouseY >= tabY && mouseY <= tabY + tabH) {
                sideTabOpen = !sideTabOpen;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // Concept 3: Slide-out diagnostic side tab attached to right edge of DIN module
        int tabX = leftPos + imageWidth - 2;
        int tabY = topPos + 16;
        if (sideTabOpen) {
            g.blit(TEXTURE, tabX, tabY, 176, 64, 78, 62);
        } else {
            g.blit(TEXTURE, tabX, tabY, 176, 32, 18, 26);
        }

        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        if (menu.getLightLevel() > 0) {
            g.blit(TEXTURE, leftPos + 10, topPos + 22, 176, 0, 12, 12);
        }
        if (menu.hasCable()) {
            g.blit(TEXTURE, leftPos + 10, topPos + 46, 176, 16, 12, 12);
        }

        // Concept 3: Live scrolling oscilloscope sparkline (voltage over time)
        int curveColor = menu.hasCable() ? 0xFF5FE39B : 0xFFE06050;
        ElnInstrumentWidgets.drawSparkline(
                g, leftPos + 52, topPos + 53, 116, 16,
                voltageHistory, historyCount, historyWriteIdx, 60.0f, curveColor
        );
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 8, this.titleLabelY, 0x2E343C, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x3A4048, false);

        // Compact numeric overlay inside oscilloscope glass
        if (!menu.hasCable()) {
            g.drawString(this.font, Component.translatable("gui.eln.lamp_socket.no_cable"), 56, 57, 0xFFFF8880, false);
        } else {
            String info = String.format(Locale.ROOT, "%.1fV  L:%d", menu.getVoltage(), menu.getLightLevel());
            g.drawString(this.font, info, 56, 57, 0xFFA8F5C8, false);
        }

        // Expanded slide-out side tab telemetry
        if (sideTabOpen) {
            int dx = imageWidth + 4;
            g.drawString(this.font, "DIAG", dx, 20, 0xFFF2F8FF, true);
            g.drawString(this.font, String.format(Locale.ROOT, "U: %.1f V", menu.getVoltage()), dx, 33, 0x223040, false);
            g.drawString(this.font, String.format(Locale.ROOT, "L: %d / 15", menu.getLightLevel()), dx, 44, 0x223040, false);
            g.drawString(this.font, String.format(Locale.ROOT, "HP: %.0f%%", menu.getBulbLifePercent()), dx, 55, 0x223040, false);
            g.drawString(this.font, menu.hasCable() ? "Wire: OK" : "Wire: NO", dx, 66,
                    menu.hasCable() ? 0x1E6E38 : 0xA82424, false);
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
