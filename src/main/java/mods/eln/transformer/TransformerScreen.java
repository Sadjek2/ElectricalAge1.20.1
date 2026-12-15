package mods.eln.transformer;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * GUI screen for {@link TransformerBlock}, displaying primary/secondary voltage &amp; current,
 * transformer temperature, and ratio preset selection buttons.
 */
public class TransformerScreen extends AbstractContainerScreen<TransformerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/transformer.png");
    private final Map<TransformerCore.RatioPreset, AbstractButton> presetButtons =
            new EnumMap<>(TransformerCore.RatioPreset.class);

    public TransformerScreen(TransformerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 186;
        this.imageHeight = 148;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        presetButtons.clear();

        TransformerCore.RatioPreset[] presets = TransformerCore.RatioPreset.values();
        int buttonWidth = 38;
        int buttonHeight = 18;
        int gapX = 4;
        int startX = leftPos + 11;
        int row1Y = topPos + 92;
        int row2Y = topPos + 114;

        for (int i = 0; i < presets.length; i++) {
            TransformerCore.RatioPreset preset = presets[i];
            int row = i < 4 ? 0 : 1;
            int col = i < 4 ? i : i - 4;
            int x = startX + col * (buttonWidth + gapX);
            int y = row == 0 ? row1Y : row2Y;
            AbstractButton button = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    x, y, buttonWidth, buttonHeight,
                    Component.literal(preset.getLabel()),
                    () -> sendPreset(preset)
            ));
            presetButtons.put(preset, button);
        }
        updateButtonStates();
    }

    private void sendPreset(TransformerCore.RatioPreset preset) {
        TransformerNetwork.getChannel().sendToServer(
                new UpdateTransformerPacket(menu.getBlockPos(), preset)
        );
    }

    private void updateButtonStates() {
        TransformerCore.RatioPreset current = menu.getRatioPreset();
        for (var entry : presetButtons.entrySet()) {
            entry.getValue().active = entry.getKey() != current;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtonStates();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Live semicircular analog temperature dial on right side
        double tempFrac = (menu.getTemperatureCelsius() - 20.0) / 140.0;
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 158, topPos + 53, 16, tempFrac, 0.72);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x32363E, false);

        TransformerCore.RatioPreset preset = menu.getRatioPreset();
        String ratioLine = String.format(Locale.ROOT, "Ratio: %s (x%.3g)", preset.getLabel(), preset.getRatio());
        String primaryLine = String.format(Locale.ROOT, "P: %.1fV %.2fA",
                menu.getPrimaryVoltage(), menu.getPrimaryCurrent());
        String secondaryLine = String.format(Locale.ROOT, "S: %.1fV %.2fA",
                menu.getSecondaryVoltage(), menu.getSecondaryCurrent());
        double tempC = menu.getTemperatureCelsius();
        String tempLine = String.format(Locale.ROOT, "Temp: %.1f C", tempC);
        int tempColor = tempC >= 120.0 ? 0xA82424 : 0x9C3D12;

        g.drawString(this.font, ratioLine, 12, 22, 0x1E5288, false);
        g.drawString(this.font, primaryLine, 12, 34, 0x3A3630, false);
        g.drawString(this.font, secondaryLine, 12, 46, 0x3A3630, false);
        g.drawString(this.font, tempLine, 12, 58, tempColor, false);
        g.drawString(this.font, "Select Ratio (U2 / U1):", 12, 79, 0x42464E, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
