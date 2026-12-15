package mods.eln.integration;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for {@link FeConverterBlockEntity}, displaying FE buffer, ELN voltage/power,
 * temperature, and a button to toggle between {@code ELN -> FE} and {@code FE -> ELN}.
 */
public class FeConverterScreen extends AbstractContainerScreen<FeConverterMenu> {
    private Button modeButton;

    public FeConverterScreen(FeConverterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 132;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos + 14;
        int y = topPos + 96;
        this.modeButton = addRenderableWidget(Button.builder(
                getModeLabel(menu.getMode()),
                btn -> {
                    FeConverterMode next = menu.getMode().toggled();
                    IntegrationNetwork.getChannel().sendToServer(
                            new UpdateFeConverterPacket(menu.getBlockPos(), next.getId())
                    );
                }
        ).bounds(x, y, 148, 20).build());
    }

    private static Component getModeLabel(FeConverterMode mode) {
        return Component.translatable("gui.eln.fe_converter.mode." + mode.getTranslationSuffix());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (modeButton != null) {
            modeButton.setMessage(getModeLabel(menu.getMode()));
        }
    }

    @Override
    protected void renderBg(GuiGraphics gui, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SCADA_TELEMETRY;
        int x = leftPos;
        int y = topPos;
        ElnGuiWidgets.drawThemedPanel(gui, x, y, imageWidth, imageHeight, theme);

        // Calibrated FE buffer gauge
        int maxFe = Math.max(1, menu.getMaxFe());
        int storedFe = Math.max(0, Math.min(maxFe, menu.getStoredFe()));
        int barColor = menu.getMode() == FeConverterMode.ELN_TO_FE ? 0xFF4CE07A : 0xFFE6A23C;
        ElnGuiWidgets.drawThemedHorizontalGauge(gui, x + 14, y + 24, 148, 12, storedFe / (double) maxFe, barColor, theme);

        // Recessed dual-domain telemetry OLED
        ElnGuiWidgets.drawRecessedDisplay(gui, x + 10, y + 40, imageWidth - 20, 44, theme);
        ElnGuiWidgets.drawStatusLed(gui, x + imageWidth - 20, y + 46, menu.getMode() == FeConverterMode.ELN_TO_FE, 0xFF4CE07A, 0xFFE6A23C);
    }

    @Override
    protected void renderLabels(GuiGraphics gui, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.SCADA_TELEMETRY;
        gui.drawString(font, title, 8, 6, theme.titleColor, false);

        int storedFe = menu.getStoredFe();
        int maxFe = menu.getMaxFe();
        String feLine = String.format(Locale.ROOT, "FE: %d / %d", storedFe, maxFe);
        gui.drawString(font, feLine, 14, 44, theme.labelColor, false);

        String vLine = String.format(Locale.ROOT, "ELN: %.1f V | %.0f W", menu.getVoltageV(), menu.getPowerW());
        gui.drawString(font, vLine, 14, 58, theme.readoutColor, false);

        String tLine = String.format(Locale.ROOT, "Temp: %.1f C", menu.getTemperatureC());
        gui.drawString(font, tLine, 14, 72, 0xFFFFB070, false);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        renderBackground(gui);
        super.render(gui, mouseX, mouseY, partialTick);
        renderTooltip(gui, mouseX, mouseY);
    }
}
