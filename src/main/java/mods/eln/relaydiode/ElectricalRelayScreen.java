package mods.eln.relaydiode;

import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link ElectricalRelayBlock} allowing NO/NC default output toggling
 * and displaying live gate/power telemetry.
 */
public class ElectricalRelayScreen extends AbstractContainerScreen<ElectricalRelayMenu> {
    private Button toggleDefaultButton;

    public ElectricalRelayScreen(ElectricalRelayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 96;
    }

    @Override
    protected void init() {
        super.init();
        this.toggleDefaultButton = addRenderableWidget(
                Button.builder(getDefaultButtonText(), btn ->
                                RelayDiodeNetwork.getChannel().sendToServer(
                                        new ToggleRelayDefaultOutputPacket(menu.getBlockPos())
                                ))
                        .bounds(leftPos + 14, topPos + 22, 148, 20)
                        .build()
        );
    }

    private Component getDefaultButtonText() {
        return Component.translatable(menu.isDefaultClosed()
                ? "gui.eln.relay.normally_closed"
                : "gui.eln.relay.normally_open");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (toggleDefaultButton != null) {
            toggleDefaultButton.setMessage(getDefaultButtonText());
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiWidgets.drawPanel(g, leftPos, topPos, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);

        Component stateText = Component.translatable(menu.isSwitchClosed()
                ? "gui.eln.relay.state_closed"
                : "gui.eln.relay.state_open");
        g.drawString(this.font, stateText, 14, 48, menu.isSwitchClosed() ? 0x1E7E34 : 0x8B0000, false);

        String gateLine = String.format(Locale.ROOT, "Gate: %.2f V", menu.getGateVoltage());
        String powerLine = String.format(Locale.ROOT, "Ua: %.1f V  Ub: %.1f V", menu.getAVoltage(), menu.getBVoltage());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());

        g.drawString(this.font, gateLine, 14, 60, 0x202020, false);
        g.drawString(this.font, powerLine, 14, 70, 0x202020, false);
        g.drawString(this.font, currLine, 14, 80, 0x202020, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
