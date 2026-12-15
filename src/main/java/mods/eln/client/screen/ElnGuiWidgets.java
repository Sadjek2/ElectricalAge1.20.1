package mods.eln.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/**
 * Reusable ELN-style GUI drawing primitives for 1.20.1 {@link GuiGraphics}.
 * Supports per-device industrial themes ({@link ElnGuiTheme}) with metallic bevels,
 * hardware motifs (louvers, hazard stripes, DIN rails, rivets, solar grids),
 * recessed CRT/OLED displays, calibrated gauges, and status LEDs.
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
     * Draws a standard Minecraft/ELN beveled window panel (legacy fallback).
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
     * Draws a themed industrial faceplate panel with chamfered bevels, header nameplate band,
     * accent stripe, corner fasteners, and theme-specific hardware motif.
     */
    public static void drawThemedPanel(GuiGraphics g, int x, int y, int width, int height, ElnGuiTheme theme) {
        // Base chassis fill
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, theme.bodyBg);

        // Subtle horizontal brushed-metal texture lines on body
        int stripeColor = (theme.bevelDark & 0x00FFFFFF) | 0x22000000;
        for (int sy = y + 20; sy < y + height - 4; sy += 4) {
            g.fill(x + 3, sy, x + width - 3, sy + 1, stripeColor);
        }

        // Header nameplate band (top 16 px inside bevel)
        int headerBottom = Math.min(y + 17, y + height - 4);
        g.fill(x + 3, y + 3, x + width - 3, headerBottom, theme.headerBg);
        g.fill(x + 3, headerBottom, x + width - 3, headerBottom + 1, theme.accent);
        g.fill(x + 3, headerBottom + 1, x + width - 3, headerBottom + 2, theme.bevelDark);

        // Theme-specific hardware motif in header right corner / chassis trim
        drawHeaderMotif(g, x, y, width, height, theme);

        // Outer border (chamfered corners)
        g.fill(x + 2, y, x + width - 2, y + 1, theme.outerBorder);
        g.fill(x + 2, y + height - 1, x + width - 2, y + height, theme.outerBorder);
        g.fill(x, y + 2, x + 1, y + height - 2, theme.outerBorder);
        g.fill(x + width - 1, y + 2, x + width, y + height - 2, theme.outerBorder);
        // Corner bevel pixels
        g.fill(x + 1, y + 1, x + 2, y + 2, theme.outerBorder);
        g.fill(x + width - 2, y + 1, x + width - 1, y + 2, theme.outerBorder);
        g.fill(x + 1, y + height - 2, x + 2, y + height - 1, theme.outerBorder);
        g.fill(x + width - 2, y + height - 2, x + width - 1, y + height - 1, theme.outerBorder);

        // Top/left metallic highlight bevel
        g.fill(x + 2, y + 1, x + width - 2, y + 3, theme.bevelLight);
        g.fill(x + 1, y + 2, x + 3, y + height - 2, theme.bevelLight);

        // Bottom/right shadow bevel
        g.fill(x + 2, y + height - 3, x + width - 2, y + height - 1, theme.bevelDark);
        g.fill(x + width - 3, y + 2, x + width - 1, y + height - 2, theme.bevelDark);

        // Four corner hex-bolts / rivets
        drawRivet(g, x + 4, y + 4, theme);
        drawRivet(g, x + width - 7, y + 4, theme);
        drawRivet(g, x + 4, y + height - 7, theme);
        drawRivet(g, x + width - 7, y + height - 7, theme);
    }

    private static void drawHeaderMotif(GuiGraphics g, int x, int y, int width, int height, ElnGuiTheme theme) {
        switch (theme.motif) {
            case VENT_LOUVERS -> {
                // Cast-iron heat dissipation slots in header right
                for (int i = 0; i < 4; i++) {
                    int lx = x + width - 30 + i * 5;
                    g.fill(lx, y + 6, lx + 3, y + 14, theme.outerBorder);
                    g.fill(lx, y + 13, lx + 3, y + 14, theme.bevelLight);
                }
            }
            case HAZARD_STRIPE -> {
                // Substation yellow/black caution bar at top right
                drawHazardStripe(g, x + width - 36, y + 6, 26, 7);
            }
            case SOLAR_GRID -> {
                // Silicon cell busbar grid accent in header right
                int gx = x + width - 32;
                int gy = y + 5;
                g.fill(gx, gy, gx + 22, gy + 9, 0xFF142942);
                for (int dx = 0; dx <= 22; dx += 7) {
                    g.fill(gx + dx, gy, gx + dx + 1, gy + 9, 0xFF88BBE0);
                }
                g.fill(gx, gy + 4, gx + 22, gy + 5, 0xFF88BBE0);
            }
            case CELL_RIBS -> {
                // Lead-acid battery cell ribs along bottom trim
                for (int cx = x + 14; cx < x + width - 14; cx += 16) {
                    g.fill(cx, y + height - 5, cx + 8, y + height - 3, theme.bevelDark);
                }
                // Mini + / - terminal caps in header right
                g.fill(x + width - 22, y + 7, x + width - 18, y + 11, 0xFFD94C4C);
                g.fill(x + width - 15, y + 7, x + width - 11, y + 11, 0xFF4C8CD9);
            }
            case CRT_BEZEL -> {
                // Oscilloscope calibration ticks in header right
                for (int i = 0; i < 6; i++) {
                    int tx = x + width - 32 + i * 4;
                    int h = (i % 2 == 0) ? 6 : 3;
                    g.fill(tx, y + 13 - h, tx + 1, y + 13, theme.accent);
                }
            }
            case DIN_RAIL -> {
                // DIN-rail telemetry status bar dots
                drawStatusLed(g, x + width - 24, y + 8, true, theme.accent, theme.bevelDark);
                drawStatusLed(g, x + width - 16, y + 8, true, 0xFF4CE07A, theme.bevelDark);
            }
            case WARM_TRIM -> {
                // Architectural brass double-fillet accent
                g.fill(x + width - 32, y + 7, x + width - 11, y + 8, theme.accent);
                g.fill(x + width - 28, y + 10, x + width - 11, y + 11, 0xFF8F6A2E);
            }
            case RIVET_BAR -> {
                // Stamped chassis ventilation dots
                for (int i = 0; i < 4; i++) {
                    int rx = x + width - 28 + i * 5;
                    g.fill(rx, y + 8, rx + 2, y + 10, theme.bevelDark);
                    g.fill(rx, y + 10, rx + 2, y + 11, theme.bevelLight);
                }
            }
        }
    }

    private static void drawRivet(GuiGraphics g, int x, int y, ElnGuiTheme theme) {
        g.fill(x, y, x + 3, y + 3, theme.bevelDark);
        g.fill(x, y, x + 2, y + 2, theme.bevelLight);
        g.fill(x + 1, y + 1, x + 2, y + 2, theme.bodyBg);
    }

    /**
     * Draws a recessed instrument CRT/OLED/meter display bay.
     */
    public static void drawRecessedDisplay(GuiGraphics g, int x, int y, int width, int height, ElnGuiTheme theme) {
        g.fill(x, y, x + width, y + height, theme.displayBorder);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, theme.displayBg);
        // Inner top shadow for depth
        g.fill(x + 1, y + 1, x + width - 1, y + 2, theme.outerBorder);
        g.fill(x + 1, y + 1, x + 2, y + height - 1, theme.outerBorder);
        // Subtle CRT/OLED scanline grid
        int gridColor = (theme.accent & 0x00FFFFFF) | 0x14000000;
        for (int gy = y + 4; gy < y + height - 2; gy += 4) {
            g.fill(x + 2, gy, x + width - 2, gy + 1, gridColor);
        }
    }

    /**
     * Draws a subtle recessed inventory tray separator behind player inventory slots.
     */
    public static void drawInventorySeparator(GuiGraphics g, int leftPos, int topPos, int width, int yOffset, ElnGuiTheme theme) {
        int y = topPos + yOffset;
        g.fill(leftPos + 6, y, leftPos + width - 6, y + 1, theme.bevelDark);
        g.fill(leftPos + 6, y + 1, leftPos + width - 6, y + 2, theme.bevelLight);
    }

    /**
     * Draws a recessed industrial status LED with specular highlight.
     */
    public static void drawStatusLed(GuiGraphics g, int x, int y, boolean active, int onColor, int offColor) {
        g.fill(x - 1, y - 1, x + 5, y + 5, 0xFF0E1012);
        int color = active ? onColor : offColor;
        g.fill(x, y, x + 4, y + 4, color);
        if (active) {
            g.fill(x + 1, y + 1, x + 2, y + 2, 0xFFFFFFFF);
        }
    }

    /**
     * Draws a crisp diagonal yellow/black industrial hazard stripe.
     */
    public static void drawHazardStripe(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, 0xFF1A1A1A);
        for (int dx = 0; dx < width; dx++) {
            for (int dy = 0; dy < height; dy++) {
                if (((dx + dy) / 3) % 2 == 0) {
                    g.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, 0xFFD9A326);
                }
            }
        }
    }

    /**
     * Draws an 18x18 inventory slot frame (legacy vanilla style).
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
     * Draws an 18x18 machined slot well matching the device's {@link ElnGuiTheme}.
     */
    public static void drawThemedSlot(GuiGraphics g, int slotX, int slotY, ElnGuiTheme theme) {
        int x = slotX - 1;
        int y = slotY - 1;
        g.fill(x, y, x + 18, y + 18, theme.slotBg);
        g.fill(x, y, x + 17, y + 1, theme.slotDark);
        g.fill(x, y, x + 1, y + 17, theme.slotDark);
        g.fill(x + 1, y + 17, x + 18, y + 18, theme.slotLight);
        g.fill(x + 17, y + 1, x + 18, y + 18, theme.slotLight);
    }

    /**
     * Draws a highlighted accent slot well (for special bulb/fuel/booster/upgrade slots).
     */
    public static void drawAccentSlot(GuiGraphics g, int slotX, int slotY, ElnGuiTheme theme) {
        drawThemedSlot(g, slotX, slotY, theme);
        int x = slotX - 1;
        int y = slotY - 1;
        int tint = (theme.accent & 0x00FFFFFF) | 0x44000000;
        g.fill(x + 1, y + 1, x + 17, y + 2, tint);
        g.fill(x + 1, y + 16, x + 17, y + 17, tint);
    }

    /**
     * Draws the standard 3x9 player inventory and 1x9 hotbar slots (legacy vanilla style).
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
     * Draws the standard 3x9 player inventory and 1x9 hotbar slots styled with {@link ElnGuiTheme}.
     */
    public static void drawThemedPlayerInventorySlots(GuiGraphics g, int leftPos, int topPos, ElnGuiTheme theme) {
        drawThemedPlayerInventorySlots(g, leftPos, topPos, 84, 142, theme);
    }

    /**
     * Draws themed 3x9 player inventory and 1x9 hotbar slots at custom Y offsets.
     */
    public static void drawThemedPlayerInventorySlots(
            GuiGraphics g, int leftPos, int topPos, int invY, int hotbarY, ElnGuiTheme theme) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawThemedSlot(g, leftPos + 8 + col * 18, topPos + invY + row * 18, theme);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawThemedSlot(g, leftPos + 8 + col * 18, topPos + hotbarY, theme);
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

    /**
     * Draws a calibrated vertical instrument gauge with specular glass highlight and graduation ticks.
     */
    public static void drawThemedVerticalGauge(
            GuiGraphics g,
            int x,
            int y,
            int width,
            int height,
            double fraction,
            int fillColor,
            ElnGuiTheme theme
    ) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        g.fill(x, y, x + width, y + height, theme.displayBorder);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, theme.displayBg);

        int innerHeight = height - 4;
        int filledHeight = (int) Math.round(clamped * innerHeight);
        if (filledHeight > 0) {
            int top = y + height - 2 - filledHeight;
            g.fill(x + 2, top, x + width - 2, y + height - 2, fillColor);
            // Left glass specular highlight
            g.fill(x + 2, top, x + 3, y + height - 2, 0x44FFFFFF);
        }

        // Calibration graduation ticks on right edge
        for (int i = 1; i <= 3; i++) {
            int ty = y + 2 + (innerHeight * i) / 4;
            g.fill(x + width - 4, ty, x + width - 2, ty + 1, 0x66FFFFFF);
        }
    }

    /**
     * Draws a calibrated horizontal progress/energy bar with graduation ticks.
     */
    public static void drawThemedHorizontalGauge(
            GuiGraphics g,
            int x,
            int y,
            int width,
            int height,
            double fraction,
            int fillColor,
            ElnGuiTheme theme
    ) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        g.fill(x, y, x + width, y + height, theme.displayBorder);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, theme.displayBg);

        int innerWidth = width - 4;
        int filledWidth = (int) Math.round(clamped * innerWidth);
        if (filledWidth > 0) {
            g.fill(x + 2, y + 2, x + 2 + filledWidth, y + height - 2, fillColor);
            g.fill(x + 2, y + 2, x + 2 + filledWidth, y + 3, 0x44FFFFFF);
        }

        // Quarter graduation ticks
        for (int i = 1; i <= 3; i++) {
            int tx = x + 2 + (innerWidth * i) / 4;
            g.fill(tx, y + height - 4, tx + 1, y + height - 2, 0x55FFFFFF);
        }
    }

    public static boolean isMouseOver(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public static void renderSimpleTooltip(GuiGraphics g, net.minecraft.client.gui.Font font, int mouseX, int mouseY, List<Component> lines) {
        g.renderTooltip(font, lines, Optional.empty(), mouseX, mouseY);
    }
}
