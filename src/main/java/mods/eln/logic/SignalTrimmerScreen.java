package mods.eln.logic;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link SignalTrimmerBlockEntity} allowing {@code 0.0 .. 5.0 V} adjustment.
 */
public class SignalTrimmerScreen extends AbstractContainerScreen<SignalTrimmerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/signal_trimmer.png");
    private double voltage;

    public SignalTrimmerScreen(SignalTrimmerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 96;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        this.voltage = menu.getInitialVoltage();
    }

    @Override
    protected void init() {
        super.init();
        int y1 = topPos + 47;
        int y2 = topPos + 69;
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 12, y1, 34, 18, Component.literal("-1V"), () -> adjust(-1.0)));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 50, y1, 38, 18, Component.literal("-0.1V"), () -> adjust(-0.1)));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 92, y1, 38, 18, Component.literal("+0.1V"), () -> adjust(0.1)));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 134, y1, 30, 18, Component.literal("+1V"), () -> adjust(1.0)));

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 12, y2, 46, 18, Component.literal("0.0 V"), () -> setExact(0.0)));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 65, y2, 46, 18, Component.literal("2.5 V"), () -> setExact(2.5)));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(leftPos + 118, y2, 46, 18, Component.literal("5.0 V"), () -> setExact(5.0)));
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Live semicircular 0..5V analog voltmeter dial on top-right
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 130, topPos + 39, 16,
                voltage / SignalTrimmerCore.MAX_VOLTAGE, 0.90);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x2C3838, false);
        String label = String.format(Locale.ROOT, "%.2f V", voltage);
        int w = this.font.width(label);
        g.drawString(this.font, label, 12 + (74 - w) / 2, 26, 0x1E5288, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
