package mods.eln.mechanical;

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
 * Client-side configuration screen for {@link TachometerMenu}, allowing adjustment of
 * {@code minRads} and {@code maxRads} for the {@code 0–5 V} tachometer output.
 */
public class TachometerScreen extends AbstractContainerScreen<TachometerMenu> {
    private EditBox minBox;
    private EditBox maxBox;
    private boolean initializedFields = false;

    public TachometerScreen(TachometerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 196;
        this.imageHeight = 132;
    }

    @Override
    protected void init() {
        super.init();
        int left = leftPos + 12;
        int top = topPos;

        this.minBox = new EditBox(font, left + 76, top + 28, 96, 16, Component.literal("Min rad/s"));
        this.maxBox = new EditBox(font, left + 76, top + 52, 96, 16, Component.literal("Max rad/s"));
        this.minBox.setMaxLength(16);
        this.maxBox.setMaxLength(16);
        addRenderableWidget(minBox);
        addRenderableWidget(maxBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.eln.tachometer.apply"), btn -> applyRange())
                .bounds(left + 44, top + 102, 100, 20)
                .build());

        this.initializedFields = false;
    }

    private void applyRange() {
        try {
            double min = Double.parseDouble(minBox.getValue().trim());
            double max = Double.parseDouble(maxBox.getValue().trim());
            TachometerNetwork.sendToServer(new UpdateTachometerPacket(menu.getBlockPos(), min, max));
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!initializedFields) {
            minBox.setValue(String.format(Locale.ROOT, "%.1f", menu.getMinRads()));
            maxBox.setValue(String.format(Locale.ROOT, "%.1f", menu.getMaxRads()));
            initializedFields = true;
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.INSTRUMENT_LAB;
        ElnGuiWidgets.drawThemedPanel(graphics, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(graphics, leftPos + 8, topPos + 72, imageWidth - 16, 32, theme);
        ElnGuiWidgets.drawThemedHorizontalGauge(graphics, leftPos + 12, topPos + 97, imageWidth - 24, 5,
                menu.getOutputVoltage() / 5.0, theme.accent, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.INSTRUMENT_LAB;
        graphics.drawString(font, title, 8, 6, theme.titleColor, false);
        graphics.drawString(font, Component.translatable("gui.eln.tachometer.min"), 12, 32, theme.labelColor, false);
        graphics.drawString(font, Component.translatable("gui.eln.tachometer.max"), 12, 56, theme.labelColor, false);
        graphics.drawString(font, String.format(Locale.ROOT, "Speed: %.1f rad/s", menu.getRads()), 12, 75, theme.readoutColor, false);
        graphics.drawString(font, String.format(Locale.ROOT, "Output: %.2f V", menu.getOutputVoltage()), 12, 86, 0xFF7FC4F2, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
