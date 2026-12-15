package mods.eln.logic;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link SignalTrimmerBlockEntity} allowing {@code 0.0 .. 5.0 V} adjustment.
 */
public class SignalTrimmerScreen extends AbstractContainerScreen<SignalTrimmerMenu> {
    private double voltage;

    public SignalTrimmerScreen(SignalTrimmerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 96;
        this.voltage = menu.getInitialVoltage();
    }

    @Override
    protected void init() {
        super.init();
        int y1 = topPos + 36;
        int y2 = topPos + 60;
        addRenderableWidget(Button.builder(Component.literal("-1V"), b -> adjust(-1.0)).bounds(leftPos + 12, y1, 34, 18).build());
        addRenderableWidget(Button.builder(Component.literal("-0.1V"), b -> adjust(-0.1)).bounds(leftPos + 50, y1, 38, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+0.1V"), b -> adjust(0.1)).bounds(leftPos + 92, y1, 38, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+1V"), b -> adjust(1.0)).bounds(leftPos + 134, y1, 30, 18).build());

        addRenderableWidget(Button.builder(Component.literal("0.0 V"), b -> setExact(0.0)).bounds(leftPos + 12, y2, 46, 18).build());
        addRenderableWidget(Button.builder(Component.literal("2.5 V"), b -> setExact(2.5)).bounds(leftPos + 65, y2, 46, 18).build());
        addRenderableWidget(Button.builder(Component.literal("5.0 V"), b -> setExact(5.0)).bounds(leftPos + 118, y2, 46, 18).build());
    }

    private void adjust(double delta) {
        setExact(Math.round((voltage + delta) * 10.0) / 10.0);
    }

    private void setExact(double value) {
        this.voltage = Math.max(SignalTrimmerCore.MIN_VOLTAGE, Math.min(SignalTrimmerCore.MAX_VOLTAGE, value));
        LogicNetwork.getChannel().sendToServer(new UpdateSignalTrimmerPacket(menu.getBlockPos(), this.voltage));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.INSTRUMENT_LAB;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 14, topPos + 19, imageWidth - 28, 22, theme);
        ElnGuiWidgets.drawThemedHorizontalGauge(g, leftPos + 18, topPos + 33, imageWidth - 36, 5,
                voltage / SignalTrimmerCore.MAX_VOLTAGE, theme.accent, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.INSTRUMENT_LAB;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        String label = String.format(Locale.ROOT, "%.2f V", voltage);
        int w = this.font.width(label);
        g.drawString(this.font, label, (imageWidth - w) / 2, 22, theme.readoutColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
