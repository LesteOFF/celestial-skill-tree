package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class TooltipPanel {
    static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "tooltip");
    static final ResourceLocation DIVIDER = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "tooltip/divider");
    private static final int PADDING = 7;
    private static final int LINE_HEIGHT = 10;
    private static final int TITLE_GAP = 3;
    private static final int CURSOR_OFFSET = 12;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final float IN_FRONT = 400f;
    private static final int BADGE_GAP = 10;
    private static final int SECTION_GAP = 4;
    private static final int DIVIDER_HEIGHT = 3;
    private static final int MARKER_SIZE = 7;
    private static final int MARKER_SPACE = MARKER_SIZE + 4;

    private record Line(Optional<TooltipCard.Marker> marker, FormattedCharSequence text) {
    }

    private record Corner(int x, int y) {
    }

    private record Layout(ResourceLocation background, ResourceLocation divider, int iconX, int iconY, int iconRadius,
                          int textLeft, int textTop, int headerHeight, int decorationWidth, boolean dividesFirstSection) {
        static final Layout PLAIN = new Layout(BACKGROUND, DIVIDER, 9, 9, 9, 23, 0, 19, 0, true);
        static final Layout LEGENDARY = new Layout(
                ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "tooltip_legendary"),
                ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "tooltip/divider_legendary"),
                14, 12, 16, 33, 3, 36, LegendaryHeader.CONSTELLATION_WIDTH, false);

        boolean divides(int section) {
            return section > 0 || dividesFirstSection;
        }
    }

    private static TooltipCard wrappedCard;
    private static int wrappedWidth;
    private static List<List<Line>> wrappedSections = List.of();

    private TooltipPanel() {
    }

    public static void render(GuiGraphics graphics, Font font, List<FormattedCharSequence> lines, int mouseX, int mouseY) {
        render(graphics, font, lines, mouseX, mouseY, graphics.guiWidth());
    }

    public static void render(GuiGraphics graphics, Font font, List<FormattedCharSequence> lines, int mouseX, int mouseY, int rightLimit) {
        if (lines.isEmpty()) {
            return;
        }
        int width = lines.stream().mapToInt(font::width).max().orElse(0) + 2 * PADDING;
        int height = lines.size() * LINE_HEIGHT - 1 + (lines.size() > 1 ? TITLE_GAP : 0) + 2 * PADDING;
        Corner corner = place(graphics, mouseX, mouseY, width, height, rightLimit);
        if (rightLimit < graphics.guiWidth()) {
            HudSprites.fillPanelBackdrop(graphics, corner.x(), corner.y(), width, height);
        }
        begin(graphics, BACKGROUND, corner, width, height);
        int lineY = corner.y() + PADDING;
        for (int index = 0; index < lines.size(); index++) {
            graphics.drawString(font, lines.get(index), corner.x() + PADDING, lineY, TEXT_COLOR, true);
            lineY += LINE_HEIGHT + (index == 0 ? TITLE_GAP : 0);
        }
        end(graphics);
    }

    public static void render(GuiGraphics graphics, Font font, TooltipCard card, int maxWidth, int mouseX, int mouseY) {
        Layout layout = card.legendary() ? Layout.LEGENDARY : Layout.PLAIN;
        List<List<Line>> sections = sections(font, card, maxWidth);
        int titleRowWidth = font.width(card.title()) + BADGE_GAP + font.width(card.badge());
        int headerWidth = layout.textLeft() + Math.max(titleRowWidth, font.width(card.subtitle()) + layout.decorationWidth());
        int bodyWidth = sections.stream().flatMap(List::stream).mapToInt(line -> MARKER_SPACE + font.width(line.text())).max().orElse(0);
        int innerWidth = Math.max(headerWidth, bodyWidth);
        int height = layout.headerHeight() + 2 * PADDING;
        for (int section = 0; section < sections.size(); section++) {
            int lineCount = sections.get(section).size();
            height += layout.divides(section) ? sectionHeight(lineCount) : lineCount * LINE_HEIGHT - 1;
        }
        if (height > graphics.guiHeight()) {
            sections = lastFirst(sections);
        }
        int width = innerWidth + 2 * PADDING;
        Corner corner = place(graphics, mouseX, mouseY, width, height, graphics.guiWidth());
        begin(graphics, layout.background(), corner, width, height);
        if (card.legendary()) {
            LegendaryHeader.draw(graphics, corner.x(), corner.y(), width);
        }
        int left = corner.x() + PADDING;
        int top = corner.y() + PADDING;
        drawHeader(graphics, font, card, layout, left, top, innerWidth);
        int lineY = top + layout.headerHeight();
        for (int section = 0; section < sections.size(); section++) {
            if (layout.divides(section)) {
                lineY += SECTION_GAP;
                graphics.blitSprite(layout.divider(), left, lineY, innerWidth, DIVIDER_HEIGHT);
                lineY += DIVIDER_HEIGHT + SECTION_GAP;
            }
            for (Line line : sections.get(section)) {
                drawLine(graphics, font, line, left, lineY);
                lineY += LINE_HEIGHT;
            }
        }
        end(graphics);
    }

    private static List<List<Line>> lastFirst(List<List<Line>> sections) {
        List<List<Line>> reordered = new ArrayList<>(sections);
        Collections.rotate(reordered, 1);
        return reordered;
    }

    private static void drawHeader(GuiGraphics graphics, Font font, TooltipCard card, Layout layout, int left, int top, int innerWidth) {
        card.icon().draw(graphics, left + layout.iconX(), top + layout.iconY(), layout.iconRadius());
        int textLeft = left + layout.textLeft();
        int textTop = top + layout.textTop();
        graphics.drawString(font, card.title(), textLeft, textTop, TEXT_COLOR, true);
        graphics.drawString(font, card.subtitle(), textLeft, textTop + LINE_HEIGHT, TEXT_COLOR, true);
        graphics.drawString(font, card.badge(), left + innerWidth - font.width(card.badge()), textTop, TEXT_COLOR, true);
    }

    private static void drawLine(GuiGraphics graphics, Font font, Line line, int left, int top) {
        line.marker().ifPresent(marker -> graphics.blitSprite(marker.sprite(), left, top, MARKER_SIZE, MARKER_SIZE));
        graphics.drawString(font, line.text(), left + MARKER_SPACE, top, TEXT_COLOR, true);
    }

    private static List<List<Line>> sections(Font font, TooltipCard card, int maxWidth) {
        if (card != wrappedCard || maxWidth != wrappedWidth) {
            wrappedSections = card.sections().stream().filter(rows -> !rows.isEmpty())
                    .map(rows -> wrap(font, rows, maxWidth - MARKER_SPACE)).toList();
            wrappedCard = card;
            wrappedWidth = maxWidth;
        }
        return wrappedSections;
    }

    private static List<Line> wrap(Font font, List<TooltipCard.Row> rows, int width) {
        List<Line> lines = new ArrayList<>();
        for (TooltipCard.Row row : rows) {
            List<FormattedCharSequence> parts = font.split(row.text(), width);
            for (int index = 0; index < parts.size(); index++) {
                lines.add(new Line(index == 0 ? row.marker() : Optional.empty(), parts.get(index)));
            }
        }
        return lines;
    }

    private static int sectionHeight(int lines) {
        return 2 * SECTION_GAP + DIVIDER_HEIGHT + lines * LINE_HEIGHT - 1;
    }

    private static Corner place(GuiGraphics graphics, int mouseX, int mouseY, int width, int height, int rightLimit) {
        int x = mouseX + CURSOR_OFFSET + width <= rightLimit ? mouseX + CURSOR_OFFSET : Math.max(0, mouseX - CURSOR_OFFSET - width);
        int y = Mth.clamp(mouseY - CURSOR_OFFSET, 0, Math.max(0, graphics.guiHeight() - height));
        return new Corner(x, y);
    }

    private static void end(GuiGraphics graphics) {
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    private static void begin(GuiGraphics graphics, ResourceLocation background, Corner corner, int width, int height) {
        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, IN_FRONT);
        RenderSystem.enableBlend();
        graphics.blitSprite(background, corner.x(), corner.y(), width, height);
    }
}
