package mods.eln.relaydiode;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link ElectricalRelayBlock} allowing NO/NC default output toggling
 * and displaying live gate/power telemetry.
 */
public class ElectricalRelayScreen extends AbstractContainerScreen<ElectricalRelayMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/electrical_relay.png");
    private AbstractButton toggleDefaultButton;

    public ElectricalRelayScreen(ElectricalRelayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 96;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.toggleDefaultButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 12, topPos + 20, 152, 18,
                getDefaultButtonText(),
                menu::isDefaultClosed,
                () -> RelayDiodeNetwork.getChannel().sendToServer(
                        new ToggleRelayDefaultOutputPacket(menu.getBlockPos())
                )
        ));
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Live analog gate-voltage dial (0..5V)
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 149, topPos + 74, 15, menu.getGateVoltage() / 5.0, 0.90);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x32363E, false);

        Component stateText = Component.translatable(menu.isSwitchClosed()
                ? "gui.eln.relay.state_closed"
                : "gui.eln.relay.state_open");
        g.drawString(this.font, stateText, 14, 47, menu.isSwitchClosed() ? 0x1E6E38 : 0xA82424, false);

        String gateLine = String.format(Locale.ROOT, "Gate: %.2f V", menu.getGateVoltage());
        String powerLine = String.format(Locale.ROOT, "Ua:%.1f Ub:%.1fV", menu.getAVoltage(), menu.getBVoltage());
        String currLine = String.format(Locale.ROOT, "I: %.2f A", menu.getCurrent());

        g.drawString(this.font, gateLine, 14, 58, 0x1E5288, false);
        g.drawString(this.font, powerLine, 14, 68, 0x3A3630, false);
        g.drawString(this.font, currLine, 14, 78, 0x524D45, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
