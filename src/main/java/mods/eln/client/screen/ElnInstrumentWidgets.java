package mods.eln.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

/**
 * Handcrafted tactile instrument widgets and live schematic primitives for ElectricalAge GUIs:
 * analog needle dials, physical toggle switches, brass step knobs, DIN-rail buttons,
 * animated schematic conductors, and live scrolling oscilloscope sparklines.
 */
public final class ElnInstrumentWidgets {
    private ElnInstrumentWidgets() {
    }

    /**
     * Physical metallic toggle switch with indicator jewel LED and sliding lever (Concept 1).
     */
    public static final class ToggleSwitchButton extends AbstractButton {
        private final BooleanSupplier stateSupplier;
        private final Runnable onPressAction;

        public ToggleSwitchButton(int x, int y, int width, int height, Component label,
                                  BooleanSupplier stateSupplier, Runnable onPressAction) {
            super(x, y, width, height, label);
            this.stateSupplier = stateSupplier;
            this.onPressAction = onPressAction;
        }

        @Override
        public void onPress() {
            onPressAction.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean on = stateSupplier.getAsBoolean();
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();

            // Outer chamfered brass/iron frame
            int border = isHoveredOrFocused() ? 0xFF3E352B : 0xFF564D43;
            int bg = isHoveredOrFocused() ? 0xFFD9D1C4 : 0xFFCCC4B7;
            g.fill(x, y, x + w, y + h, border);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
            // Top/left bevel highlight, bottom/right shadow
            g.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFFF4EFE6);
            g.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFFF4EFE6);
            g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF8C8276);
            g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, 0xFF8C8276);

            // Recessed toggle lever slot on left (12x8)
            int sx = x + 3;
            int sy = y + (h - 8) / 2;
            g.fill(sx, sy, sx + 12, sy + 8, 0xFF3D3731);
            g.fill(sx + 1, sy + 1, sx + 11, sy + 7, on ? 0xFF2E5936 : 0xFF4F322E);

            // Sliding metal knob (left=OFF, right=ON)
            int kx = on ? sx + 6 : sx + 1;
            g.fill(kx, sy + 1, kx + 5, sy + 7, 0xFFE6DFD2);
            g.fill(kx, sy + 1, kx + 5, sy + 2, 0xFFFFFFFF);
            g.fill(kx, sy + 6, kx + 5, sy + 7, 0xFF8F867A);

            // Indicator jewel dot
            int ledColor = on ? 0xFF4CD964 : 0xFFB84A39;
            g.fill(kx + 2, sy + 3, kx + 4, sy + 5, ledColor);

            // Engraved dark label with automatic fit-scaling so text never overflows button bounds
            Font font = Minecraft.getInstance().font;
            int textX = sx + 15;
            int availW = Math.max(8, (x + w - 3) - textX);
            int textW = font.width(getMessage());
            if (textW <= availW) {
                int textY = y + (h - 8) / 2 + 1;
                g.drawString(font, getMessage(), textX, textY, 0x2F2924, false);
            } else {
                float scale = (float) availW / (float) textW;
                float textY = y + (h - 8.0f * scale) / 2.0f + 0.5f;
                g.pose().pushPose();
                g.pose().translate(textX, textY, 0.0f);
                g.pose().scale(scale, scale, 1.0f);
                g.drawString(font, getMessage(), 0, 0, 0x2F2924, false);
                g.pose().popPose();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }

    /**
     * Compact brass-trimmed step button (- / +) for instrument panels (Concept 1).
     */
    public static final class BrassStepButton extends AbstractButton {
        private final Runnable onPressAction;

        public BrassStepButton(int x, int y, int width, int height, Component label, Runnable onPressAction) {
            super(x, y, width, height, label);
            this.onPressAction = onPressAction;
        }

        @Override
        public void onPress() {
            onPressAction.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();

            int border = !active ? 0xFF8A8278 : (isHoveredOrFocused() ? 0xFF7A5622 : 0xFF5C4B32);
            int fill = !active ? 0xFFB5AEA4 : (isHoveredOrFocused() ? 0xFFE5C98E : 0xFFD4B678);
            int hi = !active ? 0xFFC9C2B8 : 0xFFF7E5BC;
            int sh = !active ? 0xFF8C857C : 0xFF9C7B42;

            g.fill(x + 1, y, x + w - 1, y + h, border);
            g.fill(x, y + 1, x + w, y + h - 1, border);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
            g.fill(x + 1, y + 1, x + w - 2, y + 2, hi);
            g.fill(x + 1, y + 1, x + 2, y + h - 2, hi);
            g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, sh);
            g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, sh);

            Font font = Minecraft.getInstance().font;
            int tw = font.width(getMessage());
            g.drawString(font, getMessage(), x + (w - tw) / 2, y + (h - 8) / 2 + 1,
                    active ? 0x362814 : 0x6E6860, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }

    /**
     * Industrial DIN-rail push button with colored status edge bar (Concept 3).
     */
    public static final class DinPushButton extends AbstractButton {
        private final BooleanSupplier accentActive;
        private final int activeAccent;
        private final int inactiveAccent;
        private final Runnable onPressAction;

        public DinPushButton(int x, int y, int width, int height, Component label,
                             BooleanSupplier accentActive, int activeAccent, int inactiveAccent,
                             Runnable onPressAction) {
            super(x, y, width, height, label);
            this.accentActive = accentActive;
            this.activeAccent = activeAccent;
            this.inactiveAccent = inactiveAccent;
            this.onPressAction = onPressAction;
        }

        @Override
        public void onPress() {
            onPressAction.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            boolean lit = accentActive.getAsBoolean();

            g.fill(x, y, x + w, y + h, 0xFF3E444D);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, isHoveredOrFocused() ? 0xFFDCE2E8 : 0xFFCFD6DE);
            g.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFFF5F8FC);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF8E96A0);

            // Colored status strip on left side of DIN button
            g.fill(x + 2, y + 2, x + 5, y + h - 2, lit ? activeAccent : inactiveAccent);

            Font font = Minecraft.getInstance().font;
            int tw = font.width(getMessage());
            int textX = x + 7 + Math.max(0, (w - 9 - tw) / 2);
            g.drawString(font, getMessage(), textX, y + (h - 8) / 2 + 1, 0x222830, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }

    /**
     * Renders a pixel-art semicircular analog dial meter with brass bezel, ivory scale,
     * red overload zone, and live rotating needle.
     */
    public static void drawAnalogDial(
            GuiGraphics g, int cx, int cy, int radius, double fraction, double redZoneFraction) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));

        // Outer brass bezel & ivory semicircular face
        for (int dy = -radius - 2; dy <= 2; dy++) {
            for (int dx = -radius - 2; dx <= radius + 2; dx++) {
                double d = Math.hypot(dx, dy);
                if (d <= radius + 2.0 && d >= radius) {
                    int rim = (dy < -radius / 2) ? 0xFFD9B872 : 0xFF7A5E2C;
                    g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, rim);
                } else if (d < radius && dy <= 1) {
                    int face = (d > radius - 2.5) ? 0xFFDAD1C0 : 0xFFF4EFE2;
                    g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, face);
                }
            }
        }
        // Bottom bezel bar
        g.fill(cx - radius - 2, cy + 1, cx + radius + 3, cy + 3, 0xFF6B5329);

        // Scale graduation ticks (7 ticks from 165 deg to 15 deg)
        for (int i = 0; i <= 6; i++) {
            double t = i / 6.0;
            double angle = Math.toRadians(165.0 - t * 150.0);
            int x0 = cx + (int) Math.round(Math.cos(angle) * (radius - 4.5));
            int y0 = cy - (int) Math.round(Math.sin(angle) * (radius - 4.5));
            int x1 = cx + (int) Math.round(Math.cos(angle) * (radius - 1.5));
            int y1 = cy - (int) Math.round(Math.sin(angle) * (radius - 1.5));
            int tickCol = t >= redZoneFraction ? 0xFFC9302C : 0xFF4A4238;
            drawPixelLine(g, x0, y0, x1, y1, tickCol);
        }

        // Live needle
        double needleAngle = Math.toRadians(165.0 - clamped * 150.0);
        int nx = cx + (int) Math.round(Math.cos(needleAngle) * (radius - 3.0));
        int ny = cy - (int) Math.round(Math.sin(needleAngle) * (radius - 3.0));
        drawPixelLine(g, cx, cy, nx, ny, 0xFFB82820);

        // Brass pivot cap
        g.fill(cx - 2, cy - 2, cx + 3, cy + 2, 0xFF6B5329);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 1, 0xFFE5C477);
    }

    /**
     * Draws a 2px copper schematic conductor with animated current pulses when powered.
     */
    public static void drawAnimatedConductor(
            GuiGraphics g, int x0, int y0, int x1, int y1, boolean powered, long timeMs) {
        int baseColor = powered ? 0xFFC87432 : 0xFF8C7B6E;
        int shadowColor = 0xFF4F443C;

        if (y0 == y1) {
            int minX = Math.min(x0, x1);
            int maxX = Math.max(x0, x1);
            g.fill(minX, y0, maxX, y0 + 2, baseColor);
            g.fill(minX, y0 + 2, maxX, y0 + 3, shadowColor);
            if (powered) {
                int phase = (int) ((timeMs / 90L) % 8);
                int dir = x1 >= x0 ? 1 : -1;
                for (int px = minX; px < maxX; px++) {
                    int rel = dir > 0 ? (px - minX) : (maxX - px);
                    if (((rel - phase) & 7) < 2) {
                        g.fill(px, y0, px + 1, y0 + 2, 0xFFFFD966);
                    }
                }
            }
        } else if (x0 == x1) {
            int minY = Math.min(y0, y1);
            int maxY = Math.max(y0, y1);
            g.fill(x0, minY, x0 + 2, maxY, baseColor);
            g.fill(x0 + 2, minY, x0 + 3, maxY, shadowColor);
            if (powered) {
                int phase = (int) ((timeMs / 90L) % 8);
                int dir = y1 >= y0 ? 1 : -1;
                for (int py = minY; py < maxY; py++) {
                    int rel = dir > 0 ? (py - minY) : (maxY - py);
                    if (((rel - phase) & 7) < 2) {
                        g.fill(x0, py, x0 + 2, py + 1, 0xFFFFD966);
                    }
                }
            }
        }
    }

    /**
     * Renders a live scrolling oscilloscope/sparkline curve inside a recessed screen (Concept 3).
     */
    public static void drawSparkline(
            GuiGraphics g, int x, int y, int width, int height,
            float[] ringBuffer, int sampleCount, int writeIdx, float maxVal, int curveColor) {
        // Recessed CRT/LCD dark-olive oscilloscope glass
        g.fill(x, y, x + width, y + height, 0xFF47524C);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF1A241E);

        // Subtle graticule grid
        int midY = y + height / 2;
        g.fill(x + 1, midY, x + width - 1, midY + 1, 0xFF25342B);
        for (int gx = x + 16; gx < x + width - 2; gx += 16) {
            g.fill(gx, y + 1, gx + 1, y + height - 1, 0xFF25342B);
        }

        int n = Math.min(sampleCount, ringBuffer.length);
        if (n < 2) {
            return;
        }
        int innerW = width - 4;
        int innerH = height - 4;
        float safeMax = Math.max(1.0f, maxVal);
        int prevX = -1;
        int prevY = -1;
        for (int i = 0; i < n; i++) {
            int idx = (writeIdx - n + i + ringBuffer.length * 2) % ringBuffer.length;
            float frac = Math.max(0.0f, Math.min(1.0f, ringBuffer[idx] / safeMax));
            int px = x + 2 + (i * innerW) / Math.max(1, ringBuffer.length - 1);
            int py = y + height - 2 - Math.round(frac * innerH);
            if (prevX >= 0) {
                drawPixelLine(g, prevX, prevY, px, py, curveColor);
            } else {
                g.fill(px, py, px + 1, py + 1, curveColor);
            }
            prevX = px;
            prevY = py;
        }
    }

    private static void drawPixelLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            g.fill(x0, y0, x0 + 1, y0 + 1, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }
}
