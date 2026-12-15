package mods.eln.mechanical;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Client-side configuration screen for {@link TachometerMenu}, allowing adjustment of
 * {@code minRads} and {@code maxRads} for the {@code 0–5 V} tachometer output.
 */
public class TachometerScreen extends AbstractContainerScreen<TachometerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/tachometer.png");
    private EditBox minBox;
    private EditBox maxBox;
    private boolean initializedFields = false;

    public TachometerScreen(TachometerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 196;
        this.imageHeight = 132;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        int left = leftPos + 12;
        int top = topPos;

        this.minBox = new EditBox(font, left + 76, top + 24, 96, 16, Component.literal("Min rad/s"));
        this.maxBox = new EditBox(font, left + 76, top + 46, 96, 16, Component.literal("Max rad/s"));
        this.minBox.setMaxLength(16);
        this.maxBox.setMaxLength(16);
        addRenderableWidget(minBox);
        addRenderableWidget(maxBox);

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                left + 12, top + 103, 112, 18,
                Component.translatable("gui.eln.tachometer.apply"),
                this::applyRange));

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
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Live semicircular analog tachometer dial on bottom-right
        ElnInstrumentWidgets.drawAnalogDial(graphics, leftPos + 166, topPos + 102, 18,
                menu.getOutputVoltage() / 5.0, 0.85);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, this.titleLabelX, this.titleLabelY, 0x2C3838, false);
        graphics.drawString(font, Component.translatable("gui.eln.tachometer.min"), 12, 28, 0x323A3C, false);
        graphics.drawString(font, Component.translatable("gui.eln.tachometer.max"), 12, 50, 0x323A3C, false);
        graphics.drawString(font, String.format(Locale.ROOT, "Speed: %.1f rad/s", menu.getRads()), 14, 76, 0x1E5288, false);
        graphics.drawString(font, String.format(Locale.ROOT, "Output: %.2f V", menu.getOutputVoltage()), 14, 87, 0x9C3D12, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
