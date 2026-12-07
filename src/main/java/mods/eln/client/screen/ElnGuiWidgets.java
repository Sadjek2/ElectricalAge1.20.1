package mods.eln.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/**
 * Reusable ELN-style GUI drawing primitives for 1.20.1 {@link GuiGraphics}.
 * Mirrors the programmatic 3D beveled panels, slots, and vertical bars from 1.7.10 {@code GuiHelper}.
 */
public final class ElnGuiWidgets {
    private static final int PANEL_BG = 0xFFC6C6C6;
    private static final int PANEL_LIGHT = 0xFFFFFFFF;
    private static final int PANEL_SHADOW = 0xFF555555;
    private static final int PANEL_BORDER = 0xFF000000;

    private static final int SLOT_DARK = 0xFF373737;
    private static final int SLOT_LIGHT = 0xFFFFFFFF;
    private static final int SLOT_BG = 0xFF8B8B8B;

    private static final int BAR_OUTER = 0xFF404040;
    private static final int BAR_MID = 0xFF606060;
    private static final int BAR_INNER = 0xFF282828;

    private ElnGuiWidgets() {
    }

    /**
     * Draws a standard Minecraft/ELN beveled window panel.
     */
    public static void drawPanel(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL_BG);

        // Outer black border (rounded corners)
        g.fill(x + 2, y, x + width - 2, y + 1, PANEL_BORDER);
        g.fill(x + 2, y + height - 1, x + width - 2, y + height, PANEL_BORDER);
        g.fill(x, y + 2, x + 1, y + height - 2, PANEL_BORDER);
        g.fill(x + width - 1, y + 2, x + width, y + height - 2, PANEL_BORDER);

        // Top/left highlight bevel
        g.fill(x + 2, y + 1, x + width - 2, y + 3, PANEL_LIGHT);
        g.fill(x + 1, y + 2, x + 3, y + height - 2, PANEL_LIGHT);

        // Bottom/right shadow bevel
        g.fill(x + 2, y + height - 3, x + width - 2, y + height - 1, PANEL_SHADOW);
        g.fill(x + width - 3, y + 2, x + width - 1, y + height - 2, PANEL_SHADOW);
    }

    /**
     * Draws an 18x18 inventory slot frame at the slot's top-left item coordinate minus 1.
     */
    public static void drawSlot(GuiGraphics g, int slotX, int slotY) {
        int x = slotX - 1;
        int y = slotY - 1;
        g.fill(x, y, x + 18, y + 18, SLOT_BG);
        g.fill(x, y, x + 17, y + 1, SLOT_DARK);
        g.fill(x, y, x + 1, y + 17, SLOT_DARK);
        g.fill(x + 1, y + 17, x + 18, y + 18, SLOT_LIGHT);
        g.fill(x + 17, y + 1, x + 18, y + 18, SLOT_LIGHT);
    }

    /**
     * Draws the standard 3x9 player inventory and 1x9 hotbar slots.
     */
    public static void drawPlayerInventorySlots(GuiGraphics g, int leftPos, int topPos) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlot(g, leftPos + 8 + col * 18, topPos + 84 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlot(g, leftPos + 8 + col * 18, topPos + 142);
        }
    }

    /**
     * Draws a vertical progress bar (0.0 to 1.0) in the style of 1.7.10 {@code GuiVerticalProgressBar}.
     */
    public static void drawVerticalBar(
            GuiGraphics g,
            int x,
            int y,
            int width,
            int height,
            double fraction,
            int fillColor
    ) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        g.fill(x, y, x + width, y + height, BAR_OUTER);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, BAR_MID);
        g.fill(x + 2, y + 2, x + width - 2, y + height - 2, BAR_INNER);

        int innerHeight = height - 4;
        int filledHeight = (int) Math.round(clamped * innerHeight);
        if (filledHeight > 0) {
            int top = y + height - 2 - filledHeight;
            g.fill(x + 2, top, x + width - 2, y + height - 2, fillColor);
        }
    }

    public static boolean isMouseOver(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public static void renderSimpleTooltip(GuiGraphics g, net.minecraft.client.gui.Font font, int mouseX, int mouseY, List<Component> lines) {
        g.renderTooltip(font, lines, Optional.empty(), mouseX, mouseY);
    }
}
