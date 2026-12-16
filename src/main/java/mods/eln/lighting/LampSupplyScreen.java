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
 * GUI screen for {@link LampSupplyBlockEntity} with 3 wireless lighting channel rows.
 */
public class LampSupplyScreen extends AbstractContainerScreen<LampSupplyMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/lamp_supply.png");
    private final EditBox[] channelInputs = new EditBox[LampSupplyCore.CHANNEL_COUNT];
    private final AbstractButton[] toggleButtons = new AbstractButton[LampSupplyCore.CHANNEL_COUNT];
    private final boolean[] localEnabled = new boolean[LampSupplyCore.CHANNEL_COUNT];

    public LampSupplyScreen(LampSupplyMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 196;
        this.imageHeight = 122;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            localEnabled[i] = menu.getInitialChannelState(i);
        }
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            final int idx = i;
            int y = topPos + 22 + i * 24;

            EditBox box = new EditBox(this.font, leftPos + 12, y, 118, 17,
                    Component.translatable("gui.eln.lamp_supply.channel", i + 1));
            box.setMaxLength(48);
            box.setValue(menu.getInitialChannelName(i));
            box.setResponder(val -> sendChannelUpdate(idx));
            channelInputs[i] = addRenderableWidget(box);

            AbstractButton btn = new ElnInstrumentWidgets.ToggleSwitchButton(
                    leftPos + 134, y, 50, 17,
                    getToggleText(idx),
                    () -> localEnabled[idx],
                    () -> {
                        localEnabled[idx] = !localEnabled[idx];
                        toggleButtons[idx].setMessage(getToggleText(idx));
                        sendChannelUpdate(idx);
                    }
            );
            toggleButtons[i] = addRenderableWidget(btn);
        }
    }

    private Component getToggleText(int index) {
        return Component.translatable(localEnabled[index] ? "gui.eln.state.on" : "gui.eln.state.off");
    }

    private void sendChannelUpdate(int index) {
        String name = channelInputs[index] != null ? channelInputs[index].getValue() : "";
        LightingNetwork.getChannel().sendToServer(
                new UpdateLampSupplyPacket(menu.getBlockPos(), index, name, localEnabled[index])
        );
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (EditBox box : channelInputs) {
            if (box != null && box.isFocused()) {
                if (keyCode == 256) {
                    this.minecraft.player.closeContainer();
                    return true;
                }
                if (box.keyPressed(keyCode, scanCode, modifiers) || box.canConsumeInput()) {
                    return true;
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Compact analog voltmeter dial on bottom-right
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 168, topPos + 111, 13, menu.getVoltage() / 60.0, 0.85);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x3E372E, false);
        String stats = String.format(Locale.ROOT, "%.1f V | %.0f W", menu.getVoltage(), menu.getPower());
        g.drawString(this.font, stats, 14, 101, 0x9C3D12, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
