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
 * GUI screen for {@link LampSupplyBlockEntity} with 3 wireless lighting channel rows.
 */
public class LampSupplyScreen extends AbstractContainerScreen<LampSupplyMenu> {
    private final EditBox[] channelInputs = new EditBox[LampSupplyCore.CHANNEL_COUNT];
    private final Button[] toggleButtons = new Button[LampSupplyCore.CHANNEL_COUNT];
    private final boolean[] localEnabled = new boolean[LampSupplyCore.CHANNEL_COUNT];

    public LampSupplyScreen(LampSupplyMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 196;
        this.imageHeight = 122;
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            localEnabled[i] = menu.getInitialChannelState(i);
        }
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < LampSupplyCore.CHANNEL_COUNT; i++) {
            final int idx = i;
            int y = topPos + 24 + i * 24;

            EditBox box = new EditBox(this.font, leftPos + 12, y, 126, 18,
                    Component.translatable("gui.eln.lamp_supply.channel", i + 1));
            box.setMaxLength(48);
            box.setValue(menu.getInitialChannelName(i));
            box.setResponder(val -> sendChannelUpdate(idx));
            channelInputs[i] = addRenderableWidget(box);

            Button btn = Button.builder(getToggleText(idx), b -> {
                        localEnabled[idx] = !localEnabled[idx];
                        toggleButtons[idx].setMessage(getToggleText(idx));
                        sendChannelUpdate(idx);
                    })
                    .bounds(leftPos + 144, y, 40, 18)
                    .build();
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
        ElnGuiTheme theme = ElnGuiTheme.LIGHTING_WARM;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 8, topPos + imageHeight - 20, imageWidth - 16, 14, theme);
        ElnGuiWidgets.drawStatusLed(g, leftPos + imageWidth - 18, topPos + imageHeight - 15, menu.getVoltage() > 1.0, 0xFFFFD166, 0xFF3E352B);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.LIGHTING_WARM;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        String stats = String.format(Locale.ROOT, "%.1f V | %.0f W", menu.getVoltage(), menu.getPower());
        g.drawString(this.font, stats, 12, imageHeight - 17, theme.readoutColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
