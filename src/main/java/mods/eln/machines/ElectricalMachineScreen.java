package mods.eln.machines;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for all {@link ElectricalMachineBlock} variants.
 */
public class ElectricalMachineScreen extends AbstractContainerScreen<ElectricalMachineMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/electrical_machine.png");

    public ElectricalMachineScreen(ElectricalMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        long now = System.currentTimeMillis();
        boolean powered = menu.getVoltage() > 1.0;
        boolean working = menu.getProgress() > 0.001 || menu.getPowerW() > 0;
        double progress = menu.getProgress();

        // Concept 2: Live animated copper schematic conductors connecting slots -> mechanism -> output
        ElnInstrumentWidgets.drawAnimatedConductor(g, leftPos + 34, topPos + 41, leftPos + 43, topPos + 41,
                powered && menu.getBoosterCount() > 0, now);
        ElnInstrumentWidgets.drawAnimatedConductor(g, leftPos + 61, topPos + 41, leftPos + 68, topPos + 41,
                powered, now);
        ElnInstrumentWidgets.drawAnimatedConductor(g, leftPos + 104, topPos + 41, leftPos + 111, topPos + 41,
                working, now);

        // Live animated machine mechanism inside central chamber (69..103, 25..53)
        drawLiveMechanism(g, leftPos + 69, topPos + 25, 34, 28, progress, working, now);

        // Compact analog load dial on right side of machine faceplate
        double powerFrac = menu.getPowerW() / 2000.0;
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 160, topPos + 45, 9, powerFrac, 0.85);
    }

    private void drawLiveMechanism(GuiGraphics g, int x, int y, int w, int h,
                                   double progress, boolean working, long now) {
        MachineVariant variant = menu.getVariant();
        String id = variant.name().toLowerCase(Locale.ROOT);

        if (id.startsWith("macerator")) {
            // Two counter-rotating crushing rollers
            int phase = working ? (int) ((now / 70L) % 4) : 0;
            drawRoller(g, x + 9, y + 13, 7, phase);
            drawRoller(g, x + 24, y + 13, 7, (4 - phase) % 4);
        } else if (id.startsWith("magnetizer")) {
            // Copper solenoid coil + pulsing magnetic field lines
            for (int cx = x + 6; cx <= x + 26; cx += 4) {
                g.fill(cx, y + 5, cx + 2, y + 21, 0xFFC67132);
                g.fill(cx, y + 5, cx + 1, y + 21, 0xFFE69D5C);
            }
            if (working) {
                int pulse = (int) ((now / 120L) % 3);
                int col = pulse == 0 ? 0xFF4CA6E8 : (pulse == 1 ? 0xFF7FD0FF : 0xFF2E78B8);
                g.fill(x + 4, y + 12, x + 30, y + 14, col);
            }
        } else {
            // Compressor / Plate Machine: heavy hydraulic press rams squeezing toward center
            int stroke = (int) Math.round(progress * 6.0);
            if (working && stroke == 0) {
                stroke = (int) ((now / 140L) % 4);
            }
            // Top ram
            g.fill(x + 6, y + 2, x + 28, y + 6 + stroke, 0xFF565E68);
            g.fill(x + 7, y + 5 + stroke, x + 27, y + 7 + stroke, 0xFF8C96A4);
            // Bottom anvil ram
            g.fill(x + 6, y + 20 - stroke, x + 28, y + 24, 0xFF565E68);
            g.fill(x + 7, y + 19 - stroke, x + 27, y + 21 - stroke, 0xFF8C96A4);
            // Workpiece glowing between rams
            int pieceCol = working ? 0xFFE69A32 : 0xFF7D8590;
            g.fill(x + 10, y + 11, x + 24, y + 15, pieceCol);
        }

        // Precision 2px progress bar along chamber floor
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, 0xFF4B525C);
        int fillW = (int) Math.round((w - 2) * progress);
        if (fillW > 0) {
            g.fill(x + 1, y + h - 3, x + 1 + fillW, y + h - 1, 0xFFE69A32);
        }
    }

    private static void drawRoller(GuiGraphics g, int cx, int cy, int r, int phase) {
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                double d = Math.hypot(dx, dy);
                if (d <= r) {
                    int col = d > r - 1.5 ? 0xFF474E57 : 0xFF8A929E;
                    if (((dx + dy + phase) & 3) == 0 && d > 2.5) {
                        col = 0xFF32373E;
                    }
                    g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, col);
                }
            }
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFC69448);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 11, 6, 0x363A40, false);

        String stats = String.format(Locale.ROOT, "%.0fV %dW x%.1f",
                menu.getVoltage(),
                menu.getPowerW(),
                Math.pow(ElectricalMachineCore.BOOSTER_SPEED_UP, menu.getBoosterCount()));
        g.drawString(this.font, stats, 11, 60, 0x1E5288, false);
        g.drawString(this.font, this.playerInventoryTitle, 10, 75, 0xFFF3E4CE, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
