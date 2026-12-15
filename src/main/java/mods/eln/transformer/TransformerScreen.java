package mods.eln.transformer;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * GUI screen for {@link TransformerBlock}, displaying primary/secondary voltage &amp; current,
 * transformer temperature, and ratio preset selection buttons.
 */
public class TransformerScreen extends AbstractContainerScreen<TransformerMenu> {
    private final Map<TransformerCore.RatioPreset, Button> presetButtons =
            new EnumMap<>(TransformerCore.RatioPreset.class);

    public TransformerScreen(TransformerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 186;
        this.imageHeight = 148;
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
            Button button = addRenderableWidget(
                    Button.builder(Component.literal(preset.getLabel()), btn -> sendPreset(preset))
                            .bounds(x, y, buttonWidth, buttonHeight)
                            .build()
            );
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
        ElnGuiTheme theme = ElnGuiTheme.HV_SWITCHGEAR;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 8, topPos + 20, imageWidth - 16, 52, theme);
        // Copper busbar divider above ratio selector
        g.fill(leftPos + 8, topPos + 74, leftPos + imageWidth - 8, topPos + 76, 0xFFB87333);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.HV_SWITCHGEAR;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);

        TransformerCore.RatioPreset preset = menu.getRatioPreset();
        String ratioLine = String.format(Locale.ROOT, "Ratio: %s (x%.4g)", preset.getLabel(), preset.getRatio());
        String primaryLine = String.format(Locale.ROOT, "Primary:   %.1f V   %.2f A",
                menu.getPrimaryVoltage(), menu.getPrimaryCurrent());
        String secondaryLine = String.format(Locale.ROOT, "Secondary: %.1f V   %.2f A",
                menu.getSecondaryVoltage(), menu.getSecondaryCurrent());
        double tempC = menu.getTemperatureCelsius();
        String tempLine = String.format(Locale.ROOT, "Temp: %.1f C", tempC);
        int tempColor = tempC >= 120.0 ? 0xFFFF6B6B : theme.mutedColor;

        g.drawString(this.font, ratioLine, 12, 22, theme.readoutColor, false);
        g.drawString(this.font, primaryLine, 12, 36, theme.labelColor, false);
        g.drawString(this.font, secondaryLine, 12, 48, theme.labelColor, false);
        g.drawString(this.font, tempLine, 12, 60, tempColor, false);
        g.drawString(this.font, "Select Ratio (U2 / U1):", 12, 78, theme.mutedColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
