package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

final class GuideCard {
    private static final int ICON = HudSprites.TOOL_ICON_SIZE;
    private static final int ICON_GAP = 6;
    private static final int STEP_GAP = 5;
    private static final int TITLE_GAP = 7;
    private static final int BOTTOM_GAP = 12;

    private record Step(ResourceLocation icon, String key) {
    }

    private static final List<Step> STEPS = List.of(new Step(EditorIcons.MOVE, "empty.click"), new Step(EditorIcons.MOVE, "empty.drag"),
            new Step(EditorIcons.PLUS, "empty.create"), new Step(EditorIcons.LINK, "empty.link"),
            new Step(EditorIcons.CHECK, "empty.apply"));

    private int left;
    private int top;
    private int columnOffset;
    private int height;
    private List<List<FormattedCharSequence>> wrapped = List.of();

    void place(Font font, int cardLeft, int cardTop, int columnWidth, int columnGap) {
        left = cardLeft;
        top = cardTop;
        columnOffset = columnWidth + columnGap;
        int textWidth = columnWidth - ICON - ICON_GAP;
        wrapped = STEPS.stream().map(step -> font.split(EditorGui.text(step.key()), textWidth)).toList();
        int stepsHeight = Math.max(columnHeight(font, 0, firstColumnSize()), columnHeight(font, firstColumnSize(), STEPS.size()));
        height = font.lineHeight + TITLE_GAP + stepsHeight + BOTTOM_GAP;
    }

    int height() {
        return height;
    }

    void render(GuiGraphics graphics, Font font) {
        graphics.drawString(font, EditorGui.text("shortcuts.col.start"), left, top, Palette.HEADING, false);
        renderColumn(graphics, font, 0, firstColumnSize(), left);
        renderColumn(graphics, font, firstColumnSize(), STEPS.size(), left + columnOffset);
    }

    private static int firstColumnSize() {
        return (STEPS.size() + 1) / 2;
    }

    private int stepHeight(Font font, int index) {
        return Math.max(ICON, wrapped.get(index).size() * font.lineHeight) + STEP_GAP;
    }

    private int columnHeight(Font font, int from, int to) {
        int total = 0;
        for (int index = from; index < to; index++) {
            total += stepHeight(font, index);
        }
        return total - STEP_GAP;
    }

    private void renderColumn(GuiGraphics graphics, Font font, int from, int to, int x) {
        int y = top + font.lineHeight + TITLE_GAP;
        for (int index = from; index < to; index++) {
            EditorGui.icon(graphics, STEPS.get(index).icon(), x, y - (ICON - font.lineHeight) / 2 - 1, ICON);
            int lineY = y;
            for (FormattedCharSequence line : wrapped.get(index)) {
                graphics.drawString(font, line, x + ICON + ICON_GAP, lineY, Palette.TEXT, false);
                lineY += font.lineHeight;
            }
            y += stepHeight(font, index);
        }
    }
}
