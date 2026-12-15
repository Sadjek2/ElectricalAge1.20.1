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
 * Two-pane in-game Wiki screen for ElectricalAge 1.20.1.
 * Left pane: search bar, collapsible categories, and page list with item icons.
 * Right pane: scrollable article with specs, connection ports, usage guide, warnings, and related links.
 */
public class ElnWikiScreen extends Screen {
    private static final int LEFT_PANE_WIDTH = 148;
    private static final int PADDING = 8;
    private static final int HEADER_ROW_HEIGHT = 16;
    private static final int PAGE_ROW_HEIGHT = 20;

    private static final int COLOR_TITLE = 0xFF2F2924;
    private static final int COLOR_TEXT = 0xFF3A342E;
    private static final int COLOR_MUTED = 0xFF6E6458;
    private static final int COLOR_LIST_BG = 0xFFD5CCB9;
    private static final int COLOR_ARTICLE_BG = 0xFFEFE9DC;
    private static final int COLOR_SELECTED = 0xFF2B547E;
    private static final int COLOR_HOVER = 0xFFC5B9A3;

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
        this.guiWidth = Math.min(436, this.width - 16);
        this.guiHeight = Math.min(260, this.height - 16);
        this.leftPos = (this.width - this.guiWidth) / 2;
        this.topPos = (this.height - this.guiHeight) / 2;

        String prevQuery = this.searchBox != null ? this.searchBox.getValue() : "";
        this.searchBox = new EditBox(
                this.font,
                this.leftPos + PADDING + 4,
                this.topPos + 25,
                LEFT_PANE_WIDTH - 12,
                12,
                Component.translatable("wiki.eln.search")
        );
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(COLOR_TITLE);
        this.searchBox.setTextColorUneditable(COLOR_MUTED);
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
        return topPos + 42;
    }

    private int leftListWidth() {
        return LEFT_PANE_WIDTH - 4;
    }

    private int leftListHeight() {
        return guiHeight - 50;
    }

    private int rightPaneX() {
        return leftPos + PADDING + LEFT_PANE_WIDTH + 6;
    }

    private int rightPaneY() {
        return topPos + 22;
    }

    private int rightPaneWidth() {
        return guiWidth - LEFT_PANE_WIDTH - PADDING * 2 - 6;
    }

    private int rightPaneHeight() {
        return guiHeight - 30;
    }

    private int rightBodyY() {
        return rightPaneY() + 28;
    }

    private int rightBodyHeight() {
        return rightPaneHeight() - 32;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        drawHandbookFrame(g, leftPos, topPos, guiWidth, guiHeight);

        // Engraved brass nameplate title
        g.drawString(this.font, Component.translatable("wiki.eln.screen.title"), leftPos + PADDING + 4, topPos + 8, 0xFFF3E4CE, true);

        // Recessed search box bay
        int sx = leftPos + PADDING;
        int sy = topPos + 22;
        int sw = LEFT_PANE_WIDTH - 4;
        g.fill(sx, sy, sx + sw, sy + 16, 0xFF7D7262);
        g.fill(sx + 1, sy + 1, sx + sw - 1, sy + 15, 0xFFEAE3D5);
        g.fill(sx + 1, sy + 15, sx + sw, sy + 16, 0xFFF3ECE0);

        renderLeftList(g, mouseX, mouseY);
        renderRightArticle(g, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawHandbookFrame(GuiGraphics g, int x, int y, int w, int h) {
        // Outer dark iron/wood border
        g.fill(x, y, x + w, y + h, 0xFF402E1C);
        // Oak workbench / leather cover body
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF9E7A54);
        // Top/left bevel highlight, bottom/right shadow
        g.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFFD6B68E);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFFD6B68E);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF6B4F33);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, 0xFF6B4F33);

        // Inner warm limestone instrument plate
        int px = x + 4;
        int py = y + 20;
        int pw = w - 8;
        int ph = h - 24;
        g.fill(px, py, px + pw, py + ph, 0xFF564D43);
        g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFFC6BEB2);
        g.fill(px + 1, py + 1, px + pw - 2, py + 2, 0xFFE4DDD1);
        g.fill(px + 1, py + 1, px + 2, py + ph - 2, 0xFFE4DDD1);

        // 4 corner brass rivets
        drawRivet(g, x + 3, y + 3);
        drawRivet(g, x + w - 6, y + 3);
        drawRivet(g, x + 3, y + h - 6);
        drawRivet(g, x + w - 6, y + h - 6);
    }

    private void drawRivet(GuiGraphics g, int rx, int ry) {
        g.fill(rx, ry, rx + 3, ry + 3, 0xFF6E5534);
        g.fill(rx, ry, rx + 2, ry + 2, 0xFFD9BC7A);
    }

    private void renderLeftList(GuiGraphics g, int mouseX, int mouseY) {
        int lx = leftListX();
        int ly = leftListY();
        int lw = leftListWidth();
        int lh = leftListHeight();

        g.fill(lx, ly, lx + lw, ly + lh, COLOR_LIST_BG);
        g.fill(lx, ly, lx + lw, ly + 1, 0xFF7D7262);
        g.fill(lx, ly, lx + 1, ly + lh, 0xFF7D7262);
        g.fill(lx + 1, ly + lh - 1, lx + lw, ly + lh, 0xFFEDE6D8);
        g.fill(lx + lw - 1, ly + 1, lx + lw, ly + lh, 0xFFEDE6D8);

        g.enableScissor(lx + 1, ly + 1, lx + lw - 1, ly + lh - 1);
        for (LeftEntry entry : leftEntries) {
            int rowY = ly + 2 + entry.yOffset - leftScroll;
            int rowH = entry.isHeader() ? HEADER_ROW_HEIGHT : PAGE_ROW_HEIGHT;
            if (rowY + rowH < ly || rowY > ly + lh) {
                continue;
            }
            boolean hovered = mouseX >= lx + 1 && mouseX < lx + lw - 5 && mouseY >= Math.max(ly, rowY) && mouseY < Math.min(ly + lh, rowY + rowH);

            if (entry.isHeader()) {
                WikiCategory cat = entry.category;
                int bg = hovered ? 0xFFC7BCA6 : 0xFFB8AD99;
                g.fill(lx + 2, rowY, lx + lw - 6, rowY + rowH - 1, bg);
                g.fill(lx + 2, rowY, lx + 5, rowY + rowH - 1, cat.accentColor);
                boolean collapsed = collapsedCategories.contains(cat) && searchBox.getValue().trim().isEmpty();
                String arrow = collapsed ? "▸ " : "▾ ";
                g.drawString(this.font, arrow + Component.translatable(cat.translationKey).getString(), lx + 8, rowY + 4, COLOR_TITLE, false);
            } else {
                WikiPage page = entry.page;
                boolean selected = selectedPage != null && selectedPage.id().equals(page.id());
                if (selected) {
                    g.fill(lx + 2, rowY, lx + lw - 6, rowY + rowH - 1, COLOR_SELECTED);
                } else if (hovered) {
                    g.fill(lx + 2, rowY, lx + lw - 6, rowY + rowH - 1, COLOR_HOVER);
                }
                ItemStack icon = resolveIcon(page);
                g.renderItem(icon, lx + 4, rowY + 2);
                String title = Component.translatable(page.titleKey()).getString();
                String clipped = this.font.plainSubstrByWidth(title, lw - 32);
                if (!clipped.equals(title) && clipped.length() > 2) {
                    clipped = clipped.substring(0, clipped.length() - 2) + "..";
                }
                int textColor = selected ? 0xFFFFFFFF : COLOR_TITLE;
                g.drawString(this.font, clipped, lx + 23, rowY + 6, textColor, false);
            }
        }
        g.disableScissor();

        drawScrollbar(g, lx + lw - 4, ly + 1, 3, lh - 2, leftScroll, leftContentHeight, lh - 4);
    }

    private void renderRightArticle(GuiGraphics g, int mouseX, int mouseY) {
        int rx = rightPaneX();
        int ry = rightPaneY();
        int rw = rightPaneWidth();
        int rh = rightPaneHeight();

        g.fill(rx, ry, rx + rw, ry + rh, COLOR_ARTICLE_BG);
        g.fill(rx, ry, rx + rw, ry + 1, 0xFF7D7262);
        g.fill(rx, ry, rx + 1, ry + rh, 0xFF7D7262);
        g.fill(rx + 1, ry + rh - 1, rx + rw, ry + rh, 0xFFF7F2E8);
        g.fill(rx + rw - 1, ry + 1, rx + rw, ry + rh, 0xFFF7F2E8);

        if (selectedPage == null) {
            return;
        }

        // Article Header (brushed brass-limestone nameplate)
        g.fill(rx + 1, ry + 1, rx + rw - 1, ry + 26, 0xFFDCD3C2);
        g.fill(rx + 1, ry + 26, rx + rw - 1, ry + 27, 0xFF9C8F7C);
        g.renderItem(resolveIcon(selectedPage), rx + 6, ry + 5);

        Component titleComp = Component.translatable(selectedPage.titleKey()).withStyle(ChatFormatting.BOLD);
        String clippedTitle = this.font.plainSubstrByWidth(titleComp.getString(), rw - 36);
        g.drawString(this.font, clippedTitle, rx + 26, ry + 5, COLOR_TITLE, false);

        Component catComp = Component.translatable(selectedPage.category().translationKey);
        g.drawString(this.font, catComp, rx + 26, ry + 15, selectedPage.category().accentColor, false);

        // Scrollable Body
        int by = rightBodyY();
        int bh = rightBodyHeight();
        int textWidth = rw - 18;
        int curY = by + 4 - rightScroll;

        relatedChips.clear();
        g.enableScissor(rx + 1, by, rx + rw - 1, by + bh);

        // 1. Summary
        curY = drawWrappedSection(g, null, Component.translatable(selectedPage.summaryKey()), rx + 6, curY, textWidth, 0, COLOR_TEXT);
        curY += 6;

        // 2. Specifications
        curY = drawBoxedSection(
                g,
                Component.translatable("wiki.eln.section.specs").withStyle(ChatFormatting.BOLD),
                Component.translatable(selectedPage.specsKey()),
                rx + 6, curY, textWidth,
                0xFFD7E2EC, 0xFF2B547E, 0xFF1A365D
        );
        curY += 6;

        // 3. Ports & Connections
        curY = drawBoxedSection(
                g,
                Component.translatable("wiki.eln.section.ports").withStyle(ChatFormatting.BOLD),
                Component.translatable(selectedPage.portsKey()),
                rx + 6, curY, textWidth,
                0xFFD5E6D9, 0xFF33734E, 0xFF1C4532
        );
        curY += 6;

        // 4. How to Use
        curY = drawWrappedSection(
                g,
                Component.translatable("wiki.eln.section.guide").withStyle(ChatFormatting.BOLD),
                Component.translatable(selectedPage.guideKey()),
                rx + 6, curY, textWidth,
                COLOR_TITLE, COLOR_TEXT
        );

        // 5. Warnings
        if (selectedPage.hasWarning()) {
            curY += 6;
            curY = drawBoxedSection(
                    g,
                    Component.translatable("wiki.eln.section.warning").withStyle(ChatFormatting.BOLD),
                    Component.translatable(selectedPage.warningKey()),
                    rx + 6, curY, textWidth,
                    0xFFF0D5D0, 0xFFA84238, 0xFF742A2A
            );
        }

        // 6. Related Pages
        if (!selectedPage.relatedPageIds().isEmpty()) {
            curY += 8;
            g.drawString(this.font, Component.translatable("wiki.eln.section.related").withStyle(ChatFormatting.BOLD), rx + 6, curY, COLOR_MUTED, false);
            curY += 12;
            int chipX = rx + 6;
            for (String relId : selectedPage.relatedPageIds()) {
                var opt = WikiRegistry.getPage(relId);
                if (opt.isEmpty()) continue;
                WikiPage rel = opt.get();
                String label = Component.translatable(rel.titleKey()).getString();
                int chipW = Math.min(textWidth, this.font.width(label) + 10);
                if (chipX + chipW > rx + 6 + textWidth) {
                    chipX = rx + 6;
                    curY += 16;
                }
                boolean chipHover = mouseX >= chipX && mouseX < chipX + chipW && mouseY >= Math.max(by, curY) && mouseY < Math.min(by + bh, curY + 14);
                g.fill(chipX, curY, chipX + chipW, curY + 14, 0xFF7D7262);
                g.fill(chipX + 1, curY + 1, chipX + chipW - 1, curY + 13, chipHover ? 0xFFC5B9A3 : 0xFFD5CCB9);
                g.drawString(this.font, this.font.plainSubstrByWidth(label, chipW - 8), chipX + 5, curY + 3, COLOR_TITLE, false);
                relatedChips.add(new RelatedChip(rel, chipX, curY, chipW, 14));
                chipX += chipW + 4;
            }
            curY += 18;
        }

        g.disableScissor();

        rightContentHeight = (curY + rightScroll) - (by + 4);
        clampRightScroll();

        drawScrollbar(g, rx + rw - 5, by + 1, 3, bh - 2, rightScroll, rightContentHeight, bh - 8);
    }

    private int drawWrappedSection(
            GuiGraphics g,
            Component heading,
            Component body,
            int x,
            int y,
            int width,
            int headingColor,
            int bodyColor
    ) {
        if (heading != null) {
            g.drawString(this.font, heading, x, y, headingColor, false);
            y += 11;
        }
        List<FormattedCharSequence> lines = this.font.split(body, width);
        for (FormattedCharSequence line : lines) {
            g.drawString(this.font, line, x, y, bodyColor, false);
            y += 10;
        }
        return y;
    }

    private int drawBoxedSection(
            GuiGraphics g,
            Component heading,
            Component body,
            int x,
            int y,
            int width,
            int bgColor,
            int barColor,
            int headingColor
    ) {
        List<FormattedCharSequence> lines = this.font.split(body, width - 12);
        int boxH = 16 + lines.size() * 10 + 4;
        g.fill(x, y, x + width, y + boxH, bgColor);
        g.fill(x, y, x + 3, y + boxH, barColor);
        g.drawString(this.font, heading, x + 7, y + 4, headingColor, false);
        int lineY = y + 15;
        for (FormattedCharSequence line : lines) {
            g.drawString(this.font, line, x + 7, lineY, COLOR_TEXT, false);
            lineY += 10;
        }
        return y + boxH;
    }

    private void drawScrollbar(GuiGraphics g, int x, int y, int w, int h, int scroll, int contentH, int viewH) {
        if (contentH <= viewH || viewH <= 0) {
            return;
        }
        g.fill(x, y, x + w, y + h, 0xFFB8AD99);
        int thumbH = Math.max(12, (int) ((double) viewH / contentH * h));
        int maxScroll = Math.max(1, contentH - viewH);
        int thumbY = y + (int) ((double) scroll / maxScroll * (h - thumbH));
        g.fill(x, thumbY, x + w, thumbY + thumbH, 0xFF6E5D4A);
        g.fill(x, thumbY, x + w, thumbY + 1, 0xFFD9CBB3);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // Left list click
            int lx = leftListX();
            int ly = leftListY();
            int lw = leftListWidth();
            int lh = leftListHeight();
            if (mouseX >= lx && mouseX < lx + lw && mouseY >= ly && mouseY < ly + lh) {
                for (LeftEntry entry : leftEntries) {
                    int rowY = ly + 2 + entry.yOffset - leftScroll;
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
        int max = Math.max(0, leftContentHeight - (leftListHeight() - 4));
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
