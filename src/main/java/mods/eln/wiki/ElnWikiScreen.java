package mods.eln.wiki;

import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Two-page Engineering Field Manual screen for ElectricalAge 1.20.1.
 * Left page: search field, collapsible chapters, and indexed entries with item icons.
 * Right page: detailed engineering sheet with specs ledger, port schematic notes,
 * field guide, caution stamp, and cross-reference bookmarks.
 */
public class ElnWikiScreen extends Screen {
    private static final int LEFT_PANE_WIDTH = 174;
    private static final int PADDING = 10;
    private static final int SPINE_GAP = 10;
    private static final int HEADER_ROW_HEIGHT = 17;
    private static final int PAGE_ROW_HEIGHT = 20;
    private static final int LINE_HEIGHT = 11;

    private static final int COLOR_INK_DARK = 0xFF231810;
    private static final int COLOR_INK_BODY = 0xFF2F2319;
    private static final int COLOR_INK_MUTED = 0xFF6B5842;
    private static final int COLOR_PAPER_LEFT = 0xFFEBE0C6;
    private static final int COLOR_PAPER_RIGHT = 0xFFF2E8D2;
    private static final int COLOR_RULE = 0xFFAE9874;
    private static final int COLOR_RULE_DARK = 0xFF7D6545;
    private static final int COLOR_SELECTED = 0xFF543C26;
    private static final int COLOR_HOVER = 0xFFDFD1B3;

    private int guiWidth;
    private int guiHeight;
    private int leftPos;
    private int topPos;

    private EditBox searchBox;
    private final Set<WikiCategory> collapsedCategories = EnumSet.noneOf(WikiCategory.class);
    private final List<LeftEntry> leftEntries = new ArrayList<>();
    private final Map<String, ItemStack> iconCache = new HashMap<>();
    private final List<RelatedChip> relatedChips = new ArrayList<>();

    private WikiPage selectedPage;
    private int leftScroll = 0;
    private int leftContentHeight = 0;
    private int rightScroll = 0;
    private int rightContentHeight = 0;

    public ElnWikiScreen() {
        super(Component.translatable("wiki.eln.screen.title"));
        List<WikiPage> all = WikiRegistry.getAllPages();
        this.selectedPage = all.isEmpty() ? null : all.get(0);
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new ElnWikiScreen());
    }

    @Override
    protected void init() {
        this.guiWidth = Math.min(488, this.width - 12);
        this.guiHeight = Math.min(284, this.height - 12);
        this.leftPos = (this.width - this.guiWidth) / 2;
        this.topPos = (this.height - this.guiHeight) / 2;

        String prevQuery = this.searchBox != null ? this.searchBox.getValue() : "";
        this.searchBox = new EditBox(
                this.font,
                leftListX() + 14,
                this.topPos + 27,
                LEFT_PANE_WIDTH - 30,
                12,
                Component.translatable("wiki.eln.search")
        );
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(COLOR_INK_DARK);
        this.searchBox.setTextColorUneditable(COLOR_INK_MUTED);
        this.searchBox.setHint(Component.translatable("wiki.eln.search"));
        this.searchBox.setMaxLength(64);
        this.searchBox.setValue(prevQuery);
        this.searchBox.setResponder(q -> {
            this.leftScroll = 0;
            rebuildLeftEntries();
        });
        this.addRenderableWidget(this.searchBox);

        this.addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                this.leftPos + this.guiWidth - 22, this.topPos + 5, 14, 14,
                Component.literal("×"), this::onClose));

        rebuildLeftEntries();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void rebuildLeftEntries() {
        leftEntries.clear();
        String query = searchBox != null ? searchBox.getValue().trim().toLowerCase(Locale.ROOT) : "";
        boolean searching = !query.isEmpty();

        int y = 0;
        for (WikiCategory category : WikiCategory.values()) {
            List<WikiPage> catPages = WikiRegistry.getPagesByCategory(category);
            List<WikiPage> matched = new ArrayList<>();
            for (WikiPage page : catPages) {
                if (!searching || matchesQuery(page, query)) {
                    matched.add(page);
                }
            }
            if (matched.isEmpty()) {
                continue;
            }
            leftEntries.add(LeftEntry.header(category, y));
            y += HEADER_ROW_HEIGHT;

            if (searching || !collapsedCategories.contains(category)) {
                for (WikiPage page : matched) {
                    leftEntries.add(LeftEntry.page(page, y));
                    y += PAGE_ROW_HEIGHT;
                }
            }
        }
        leftContentHeight = y;
        clampLeftScroll();
    }

    private boolean matchesQuery(WikiPage page, String query) {
        String title = Component.translatable(page.titleKey()).getString().toLowerCase(Locale.ROOT);
        String summary = Component.translatable(page.summaryKey()).getString().toLowerCase(Locale.ROOT);
        String specs = Component.translatable(page.specsKey()).getString().toLowerCase(Locale.ROOT);
        String cat = Component.translatable(page.category().translationKey).getString().toLowerCase(Locale.ROOT);
        return title.contains(query) || summary.contains(query) || specs.contains(query) || cat.contains(query)
                || page.id().toLowerCase(Locale.ROOT).contains(query);
    }

    private int leftListX() {
        return leftPos + PADDING;
    }

    private int leftListY() {
        return topPos + 44;
    }

    private int leftListWidth() {
        return LEFT_PANE_WIDTH - 4;
    }

    private int leftListHeight() {
        return guiHeight - 54;
    }

    private int rightPaneX() {
        return leftPos + PADDING + LEFT_PANE_WIDTH + SPINE_GAP;
    }

    private int rightPaneY() {
        return topPos + 22;
    }

    private int rightPaneWidth() {
        return guiWidth - LEFT_PANE_WIDTH - PADDING * 2 - SPINE_GAP;
    }

    private int rightPaneHeight() {
        return guiHeight - 32;
    }

    private int rightBodyY() {
        return rightPaneY() + 30;
    }

    private int rightBodyHeight() {
        return rightPaneHeight() - 34;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        drawBookBinding(g, leftPos, topPos, guiWidth, guiHeight);

        // Engraved cover header
        g.drawString(this.font, Component.translatable("wiki.eln.screen.title"), leftPos + PADDING + 2, topPos + 8, 0xFFF5E6C8, true);

        // Search field inset on left page
        int sx = leftListX();
        int sy = topPos + 23;
        int sw = leftListWidth();
        g.fill(sx, sy, sx + sw, sy + 16, COLOR_RULE_DARK);
        g.fill(sx + 1, sy + 1, sx + sw - 1, sy + 15, 0xFFF8F1E1);
        g.drawString(this.font, "›", sx + 5, sy + 4, COLOR_INK_MUTED, false);

        if (searchBox != null && !searchBox.getValue().isEmpty()) {
            int cx = sx + sw - 11;
            int cy = sy + 4;
            boolean clearHover = mouseX >= cx - 2 && mouseX <= cx + 8 && mouseY >= sy && mouseY <= sy + 16;
            g.drawString(this.font, "×", cx, cy, clearHover ? 0xFF8A2B1D : COLOR_INK_MUTED, false);
        }

        renderLeftList(g, mouseX, mouseY);
        renderRightArticle(g, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawBookBinding(GuiGraphics g, int x, int y, int w, int h) {
        // Outer dark leather outline
        g.fill(x, y, x + w, y + h, 0xFF2B1B0E);
        // Leather cover body
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF6B4426);
        // Subtle stitched bevel highlight & shadow
        g.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFF9C6D43);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFF9C6D43);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF472C17);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, 0xFF472C17);

        // Recessed cream page block (both pages together)
        int px = x + 6;
        int py = y + 20;
        int pw = w - 12;
        int ph = h - 26;
        g.fill(px, py, px + pw, py + ph, 0xFF4E3621);
        g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, COLOR_PAPER_LEFT);

        // Right page slightly brighter parchment
        int spineX = leftPos + PADDING + LEFT_PANE_WIDTH;
        g.fill(spineX + 3, py + 1, px + pw - 1, py + ph - 1, COLOR_PAPER_RIGHT);

        // Inner parchment page-edge margin rule
        g.fill(px + 2, py + 2, px + pw - 2, py + 3, 0xFFE2D3B4);
        g.fill(px + 2, py + ph - 3, px + pw - 2, py + ph - 2, 0xFFD9C8A6);

        // Central stitched book spine shadow
        g.fill(spineX - 2, py + 1, spineX + 6, py + ph - 1, 0xFFCDBB98);
        g.fill(spineX, py + 1, spineX + 4, py + ph - 1, 0xFFA58E69);
        g.fill(spineX + 1, py + 1, spineX + 3, py + ph - 1, 0xFF7D6545);

        // Brass corner brackets
        drawBrassCorner(g, x + 2, y + 2);
        drawBrassCorner(g, x + w - 6, y + 2);
        drawBrassCorner(g, x + 2, y + h - 6);
        drawBrassCorner(g, x + w - 6, y + h - 6);
    }

    private void drawBrassCorner(GuiGraphics g, int rx, int ry) {
        g.fill(rx, ry, rx + 4, ry + 4, 0xFF5A4221);
        g.fill(rx, ry, rx + 3, ry + 3, 0xFFD3B05F);
        g.fill(rx + 1, ry + 1, rx + 2, ry + 2, 0xFFF2DC99);
    }

    private void renderLeftList(GuiGraphics g, int mouseX, int mouseY) {
        int lx = leftListX();
        int ly = leftListY();
        int lw = leftListWidth();
        int lh = leftListHeight();

        g.fill(lx, ly, lx + lw, ly + lh, COLOR_PAPER_LEFT);
        g.fill(lx, ly, lx + lw, ly + 1, COLOR_RULE);

        g.enableScissor(lx, ly + 1, lx + lw, ly + lh);
        for (LeftEntry entry : leftEntries) {
            int rowY = ly + 3 + entry.yOffset - leftScroll;
            int rowH = entry.isHeader() ? HEADER_ROW_HEIGHT : PAGE_ROW_HEIGHT;
            if (rowY + rowH < ly || rowY > ly + lh) {
                continue;
            }
            boolean hovered = mouseX >= lx && mouseX < lx + lw - 5 && mouseY >= Math.max(ly, rowY) && mouseY < Math.min(ly + lh, rowY + rowH);

            if (entry.isHeader()) {
                WikiCategory cat = entry.category;
                if (hovered) {
                    g.fill(lx + 1, rowY, lx + lw - 6, rowY + rowH - 2, 0xFFE2D4B7);
                }
                boolean collapsed = collapsedCategories.contains(cat) && searchBox.getValue().trim().isEmpty();
                String arrow = collapsed ? "▸ " : "▾ ";
                String label = Component.translatable(cat.translationKey).getString();
                g.drawString(this.font, arrow + label, lx + 3, rowY + 4, 0xFF523C26, false);
                g.fill(lx + 3, rowY + rowH - 3, lx + lw - 7, rowY + rowH - 2, COLOR_RULE);
            } else {
                WikiPage page = entry.page;
                boolean selected = selectedPage != null && selectedPage.id().equals(page.id());
                if (selected) {
                    g.fill(lx + 1, rowY, lx + lw - 6, rowY + rowH - 1, COLOR_SELECTED);
                    g.fill(lx + 1, rowY, lx + 3, rowY + rowH - 1, 0xFFD9B664);
                } else if (hovered) {
                    g.fill(lx + 1, rowY, lx + lw - 6, rowY + rowH - 1, COLOR_HOVER);
                }
                ItemStack icon = resolveIcon(page);
                g.renderItem(icon, lx + 5, rowY + 2);
                String title = Component.translatable(page.titleKey()).getString();
                String clipped = this.font.plainSubstrByWidth(title, lw - 31);
                if (!clipped.equals(title) && clipped.length() > 1) {
                    clipped = clipped.substring(0, clipped.length() - 1) + "…";
                }
                int textColor = selected ? 0xFFFFF4DC : COLOR_INK_DARK;
                g.drawString(this.font, clipped, lx + 24, rowY + 6, textColor, false);
            }
        }
        g.disableScissor();

        drawScrollbar(g, lx + lw - 4, ly + 2, 3, lh - 3, leftScroll, leftContentHeight, lh - 5);
    }

    private void renderRightArticle(GuiGraphics g, int mouseX, int mouseY) {
        int rx = rightPaneX();
        int ry = rightPaneY();
        int rw = rightPaneWidth();
        int rh = rightPaneHeight();

        if (selectedPage == null) {
            return;
        }

        // Article Header on parchment with framed icon and double sepia rule
        g.fill(rx + 2, ry + 3, rx + 22, ry + 23, COLOR_RULE_DARK);
        g.fill(rx + 3, ry + 4, rx + 21, ry + 22, 0xFFE3D4B6);
        g.renderItem(resolveIcon(selectedPage), rx + 4, ry + 5);

        Component titleComp = Component.translatable(selectedPage.titleKey()).withStyle(ChatFormatting.BOLD);
        String clippedTitle = this.font.plainSubstrByWidth(titleComp.getString(), rw - 32);
        g.drawString(this.font, clippedTitle, rx + 26, ry + 4, COLOR_INK_DARK, false);

        Component catComp = Component.translatable(selectedPage.category().translationKey);
        g.drawString(this.font, catComp, rx + 26, ry + 15, COLOR_INK_MUTED, false);

        // Double hairline rule under header
        g.fill(rx + 2, ry + 26, rx + rw - 4, ry + 27, COLOR_RULE_DARK);
        g.fill(rx + 2, ry + 28, rx + rw - 4, ry + 29, COLOR_RULE);

        // Scrollable Body
        int by = rightBodyY();
        int bh = rightBodyHeight();
        int textWidth = rw - 16;
        int curY = by + 4 - rightScroll;

        relatedChips.clear();
        g.enableScissor(rx + 1, by, rx + rw - 2, by + bh);

        // 1. Summary
        curY = drawEditorialSection(g, null, Component.translatable(selectedPage.summaryKey()), rx + 4, curY, textWidth, 0, COLOR_INK_BODY, false);
        curY += 7;

        // 2. Specifications Ledger
        curY = drawFramedNote(
                g,
                "◆ " + Component.translatable("wiki.eln.section.specs").getString(),
                Component.translatable(selectedPage.specsKey()),
                rx + 4, curY, textWidth,
                0xFFE7DABF, COLOR_RULE_DARK, 0xFF47331D, COLOR_INK_BODY, false
        );
        curY += 7;

        // 3. Ports & Connections Schematic Note
        curY = drawFramedNote(
                g,
                "◈ " + Component.translatable("wiki.eln.section.ports").getString(),
                Component.translatable(selectedPage.portsKey()),
                rx + 4, curY, textWidth,
                0xFFE4DDD0, 0xFF7D7B70, 0xFF2D434E, COLOR_INK_BODY, false
        );
        curY += 7;

        // 4. How to Use (Field Guide)
        curY = drawEditorialSection(
                g,
                Component.translatable("wiki.eln.section.guide").withStyle(ChatFormatting.BOLD),
                Component.translatable(selectedPage.guideKey()),
                rx + 4, curY, textWidth,
                COLOR_INK_DARK, COLOR_INK_BODY, true
        );

        // 5. Caution Stamp
        if (selectedPage.hasWarning()) {
            curY += 7;
            curY = drawFramedNote(
                    g,
                    "▲ " + Component.translatable("wiki.eln.section.warning").getString(),
                    Component.translatable(selectedPage.warningKey()),
                    rx + 4, curY, textWidth,
                    0xFFECD8C7, 0xFF8C3628, 0xFF732116, 0xFF421712, true
            );
        }

        // 6. Related Cross-Reference Bookmarks
        if (!selectedPage.relatedPageIds().isEmpty()) {
            curY += 9;
            g.fill(rx + 4, curY, rx + 4 + textWidth, curY + 1, COLOR_RULE);
            curY += 5;
            g.drawString(this.font, Component.translatable("wiki.eln.section.related"), rx + 4, curY, COLOR_INK_MUTED, false);
            curY += 12;
            int chipX = rx + 4;
            for (String relId : selectedPage.relatedPageIds()) {
                var opt = WikiRegistry.getPage(relId);
                if (opt.isEmpty()) continue;
                WikiPage rel = opt.get();
                String label = "→ " + Component.translatable(rel.titleKey()).getString();
                int chipW = Math.min(textWidth, this.font.width(label) + 10);
                if (chipX + chipW > rx + 4 + textWidth) {
                    chipX = rx + 4;
                    curY += 17;
                }
                boolean chipHover = mouseX >= chipX && mouseX < chipX + chipW && mouseY >= Math.max(by, curY) && mouseY < Math.min(by + bh, curY + 14);
                g.fill(chipX, curY, chipX + chipW, curY + 14, COLOR_RULE_DARK);
                g.fill(chipX + 1, curY + 1, chipX + chipW - 1, curY + 13, chipHover ? 0xFFD8C59F : 0xFFE6D9BC);
                g.drawString(this.font, this.font.plainSubstrByWidth(label, chipW - 8), chipX + 5, curY + 3, COLOR_INK_DARK, false);
                relatedChips.add(new RelatedChip(rel, chipX, curY, chipW, 14));
                chipX += chipW + 4;
            }
            curY += 18;
        }

        g.disableScissor();

        rightContentHeight = (curY + rightScroll) - (by + 4);
        clampRightScroll();

        int maxRightScroll = Math.max(0, rightContentHeight - (bh - 8));
        if (rightScroll < maxRightScroll) {
            g.fill(rx + 2, by + bh - 10, rx + rw - 8, by + bh, 0x99EADBC0);
            g.drawString(this.font, "▾", rx + rw / 2 - 3, by + bh - 9, COLOR_INK_MUTED, false);
        }

        drawScrollbar(g, rx + rw - 5, by + 1, 3, bh - 2, rightScroll, rightContentHeight, bh - 8);
    }

    private int drawEditorialSection(
            GuiGraphics g,
            Component heading,
            Component body,
            int x,
            int y,
            int width,
            int headingColor,
            int bodyColor,
            boolean underlineHeading
    ) {
        if (heading != null) {
            g.drawString(this.font, heading, x, y, headingColor, false);
            y += 11;
            if (underlineHeading) {
                g.fill(x, y, x + Math.min(width, this.font.width(heading) + 12), y + 1, COLOR_RULE);
                y += 3;
            }
        }
        List<FormattedCharSequence> lines = this.font.split(body, width);
        for (FormattedCharSequence line : lines) {
            g.drawString(this.font, line, x, y, bodyColor, false);
            y += LINE_HEIGHT;
        }
        return y;
    }

    private int drawFramedNote(
            GuiGraphics g,
            String heading,
            Component body,
            int x,
            int y,
            int width,
            int paperBg,
            int borderColor,
            int headingColor,
            int bodyColor,
            boolean cornerTicks
    ) {
        List<FormattedCharSequence> lines = this.font.split(body, width - 12);
        int boxH = 19 + lines.size() * LINE_HEIGHT + 4;

        g.fill(x, y, x + width, y + boxH, borderColor);
        g.fill(x + 1, y + 1, x + width - 1, y + boxH - 1, paperBg);

        if (cornerTicks) {
            g.fill(x, y, x + 3, y + 3, borderColor);
            g.fill(x + width - 3, y, x + width, y + 3, borderColor);
            g.fill(x, y + boxH - 3, x + 3, y + boxH, borderColor);
            g.fill(x + width - 3, y + boxH - 3, x + width, y + boxH, borderColor);
        }

        g.drawString(this.font, Component.literal(heading).withStyle(ChatFormatting.BOLD), x + 6, y + 4, headingColor, false);
        g.fill(x + 6, y + 14, x + width - 6, y + 15, COLOR_RULE);

        int lineY = y + 18;
        for (FormattedCharSequence line : lines) {
            g.drawString(this.font, line, x + 6, lineY, bodyColor, false);
            lineY += LINE_HEIGHT;
        }
        return y + boxH;
    }

    private void drawScrollbar(GuiGraphics g, int x, int y, int w, int h, int scroll, int contentH, int viewH) {
        if (contentH <= viewH || viewH <= 0) {
            return;
        }
        g.fill(x, y, x + w, y + h, 0xFFD4C4A3);
        int thumbH = Math.max(12, (int) ((double) viewH / contentH * h));
        int maxScroll = Math.max(1, contentH - viewH);
        int thumbY = y + (int) ((double) scroll / maxScroll * (h - thumbH));
        g.fill(x, thumbY, x + w, thumbY + thumbH, 0xFF6B4E31);
        g.fill(x, thumbY, x + w, thumbY + 1, 0xFFD3B05F);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // Search clear button click
            if (searchBox != null && !searchBox.getValue().isEmpty()) {
                int sx = leftListX();
                int sy = topPos + 23;
                int sw = leftListWidth();
                int cx = sx + sw - 13;
                if (mouseX >= cx && mouseX <= sx + sw && mouseY >= sy && mouseY <= sy + 16) {
                    searchBox.setValue("");
                    return true;
                }
            }

            // Left list click
            int lx = leftListX();
            int ly = leftListY();
            int lw = leftListWidth();
            int lh = leftListHeight();
            if (mouseX >= lx && mouseX < lx + lw && mouseY >= ly && mouseY < ly + lh) {
                for (LeftEntry entry : leftEntries) {
                    int rowY = ly + 3 + entry.yOffset - leftScroll;
                    int rowH = entry.isHeader() ? HEADER_ROW_HEIGHT : PAGE_ROW_HEIGHT;
                    if (mouseY >= rowY && mouseY < rowY + rowH) {
                        if (entry.isHeader()) {
                            if (searchBox.getValue().trim().isEmpty()) {
                                if (!collapsedCategories.add(entry.category)) {
                                    collapsedCategories.remove(entry.category);
                                }
                                rebuildLeftEntries();
                            }
                        } else {
                            this.selectedPage = entry.page;
                            this.rightScroll = 0;
                        }
                        return true;
                    }
                }
            }

            // Related chip click
            int rx = rightPaneX();
            int by = rightBodyY();
            int rw = rightPaneWidth();
            int bh = rightBodyHeight();
            if (mouseX >= rx && mouseX < rx + rw && mouseY >= by && mouseY < by + bh) {
                for (RelatedChip chip : relatedChips) {
                    if (mouseX >= chip.x && mouseX < chip.x + chip.w && mouseY >= chip.y && mouseY < chip.y + chip.h) {
                        this.selectedPage = chip.page;
                        this.rightScroll = 0;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int step = (int) (-delta * 16);
        int lx = leftListX();
        int ly = leftListY();
        if (mouseX >= lx && mouseX < lx + leftListWidth() && mouseY >= ly && mouseY < ly + leftListHeight()) {
            leftScroll += step;
            clampLeftScroll();
            return true;
        }
        int rx = rightPaneX();
        int by = rightBodyY();
        if (mouseX >= rx && mouseX < rx + rightPaneWidth() && mouseY >= by && mouseY < by + rightBodyHeight()) {
            rightScroll += step;
            clampRightScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private void clampLeftScroll() {
        int max = Math.max(0, leftContentHeight - (leftListHeight() - 5));
        leftScroll = Math.max(0, Math.min(max, leftScroll));
    }

    private void clampRightScroll() {
        int max = Math.max(0, rightContentHeight - (rightBodyHeight() - 8));
        rightScroll = Math.max(0, Math.min(max, rightScroll));
    }

    private ItemStack resolveIcon(WikiPage page) {
        return iconCache.computeIfAbsent(page.id(), id -> {
            Item item = lookupItem(page.iconItemId());
            if (item == null || item == Items.AIR) {
                item = lookupItem(page.fallbackItemId());
            }
            if (item == null || item == Items.AIR) {
                item = Items.BOOK;
            }
            return new ItemStack(item);
        });
    }

    private static Item lookupItem(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null ? ForgeRegistries.ITEMS.getValue(rl) : null;
    }

    private record LeftEntry(WikiCategory category, WikiPage page, int yOffset) {
        static LeftEntry header(WikiCategory category, int y) {
            return new LeftEntry(category, null, y);
        }

        static LeftEntry page(WikiPage page, int y) {
            return new LeftEntry(null, page, y);
        }

        boolean isHeader() {
            return category != null;
        }
    }

    private record RelatedChip(WikiPage page, int x, int y, int w, int h) {
    }
}
