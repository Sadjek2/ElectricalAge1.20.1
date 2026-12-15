package mods.eln.integration;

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
 * GUI screen for {@link FeConverterBlockEntity}, displaying FE buffer, ELN voltage/power,
 * temperature, and a button to toggle between {@code ELN -> FE} and {@code FE -> ELN}.
 */
public class FeConverterScreen extends AbstractContainerScreen<FeConverterMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/fe_converter.png");
    private AbstractButton modeButton;

    public FeConverterScreen(FeConverterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 132;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos + 14;
        int y = topPos + 98;
        this.modeButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                x, y, 148, 20,
                getModeLabel(menu.getMode()),
                () -> menu.getMode() == FeConverterMode.ELN_TO_FE,
                () -> {
                    FeConverterMode next = menu.getMode().toggled();
                    IntegrationNetwork.getChannel().sendToServer(
                            new UpdateFeConverterPacket(menu.getBlockPos(), next.getId())
                    );
                }
        ));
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
        gui.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Glass FE buffer bar (14..162, 22..34)
        int barX = leftPos + 14;
        int barY = topPos + 22;
        int barW = 148;
        int barH = 12;
        gui.fill(barX, barY, barX + barW, barY + barH, 0xFF424A54);
        gui.fill(barX + 1, barY + 1, barX + barW - 1, barY + barH - 1, 0xFF262B32);
        int maxFe = Math.max(1, menu.getMaxFe());
        int storedFe = Math.max(0, Math.min(maxFe, menu.getStoredFe()));
        int fillW = (int) Math.round((barW - 2) * (storedFe / (double) maxFe));
        int barColor = menu.getMode() == FeConverterMode.ELN_TO_FE ? 0xFF34A853 : 0xFFE09218;
        if (fillW > 0) {
            gui.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, barColor);
            gui.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + 2, 0x44FFFFFF);
        }

        // Live semicircular analog power-transfer dial on right side
        ElnInstrumentWidgets.drawAnalogDial(gui, leftPos + 149, topPos + 80, 16,
                Math.abs(menu.getPowerW()) / 2000.0, 0.85);
    }

    @Override
    protected void renderLabels(GuiGraphics gui, int mouseX, int mouseY) {
        gui.drawString(font, title, this.titleLabelX, this.titleLabelY, 0x2E343E, false);

        int storedFe = menu.getStoredFe();
        int maxFe = menu.getMaxFe();
        String feLine = String.format(Locale.ROOT, "FE: %d/%d", storedFe, maxFe);
        gui.drawString(font, feLine, 14, 49, 0x1E6E38, false);

        String vLine = String.format(Locale.ROOT, "%.0fV | %.0fW", menu.getVoltageV(), menu.getPowerW());
        gui.drawString(font, vLine, 14, 63, 0x1E5288, false);

        String tLine = String.format(Locale.ROOT, "Temp: %.1f C", menu.getTemperatureC());
        gui.drawString(font, tLine, 14, 77, 0x9C3D12, false);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        renderBackground(gui);
        super.render(gui, mouseX, mouseY, partialTick);
        renderTooltip(gui, mouseX, mouseY);
    }
}
