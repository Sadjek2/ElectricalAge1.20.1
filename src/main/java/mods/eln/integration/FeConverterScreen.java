package mods.eln.integration;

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
        int x = leftPos;
        int y = topPos;
        gui.fill(x, y, x + imageWidth, y + imageHeight, 0xFF2B2D30);
        gui.renderOutline(x, y, imageWidth, imageHeight, 0xFF5A5D62);

        // FE progress bar
        int barX = x + 14;
        int barY = y + 26;
        int barW = 148;
        int barH = 12;
        gui.fill(barX, barY, barX + barW, barY + barH, 0xFF141517);
        int maxFe = menu.getMaxFe();
        int storedFe = Math.max(0, Math.min(maxFe, menu.getStoredFe()));
        int fillW = (int) Math.round((barW - 2) * (storedFe / (double) maxFe));
        if (fillW > 0) {
            int barColor = menu.getMode() == FeConverterMode.ELN_TO_FE ? 0xFF4CAF50 : 0xFFE6A23C;
            gui.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, barColor);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics gui, int mouseX, int mouseY) {
        gui.drawString(font, title, 10, 8, 0xFFEAEAEA, false);

        int storedFe = menu.getStoredFe();
        int maxFe = menu.getMaxFe();
        String feLine = String.format(Locale.ROOT, "FE: %d / %d", storedFe, maxFe);
        gui.drawString(font, feLine, 14, 44, 0xFFD0D0D0, false);

        String vLine = String.format(Locale.ROOT, "ELN: %.1f V | %.0f W", menu.getVoltageV(), menu.getPowerW());
        gui.drawString(font, vLine, 14, 58, 0xFFB0D8FF, false);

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
