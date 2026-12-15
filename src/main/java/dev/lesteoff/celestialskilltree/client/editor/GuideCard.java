package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

final class GuideCard {
    private static final int PAD = 8;
    private static final int ICON = HudSprites.TOOL_ICON_SIZE;
    private static final int ICON_GAP = 6;
    private static final int STEP_GAP = 5;
    private static final int TITLE_GAP = 8;

    private record Step(ResourceLocation icon, String key) {
    }

    private static final List<Step> STEPS = List.of(new Step(HudSprites.EDITOR_MOVE, "empty.click"), new Step(HudSprites.EDITOR_PIN, "empty.drag"),
            new Step(HudSprites.EDITOR_ADD, "empty.create"), new Step(HudSprites.EDITOR_LINK, "empty.link"),
            new Step(HudSprites.EDITOR_CATALOG, "empty.catalog"), new Step(HudSprites.EDITOR_APPLY, "empty.apply"));

    private int left;
    private int top;
    private int width;
    private int height;
    private List<List<FormattedCharSequence>> wrapped = List.of();

    void place(Font font, int cardLeft, int cardTop, int cardWidth) {
        left = cardLeft;
        top = cardTop;
        width = cardWidth;
        int textWidth = width - 2 * PAD - ICON - ICON_GAP;
        wrapped = STEPS.stream().map(step -> font.split(EditorGui.text(step.key()), textWidth)).toList();
        height = 2 * PAD + font.lineHeight + TITLE_GAP + wrapped.stream().mapToInt(lines -> Math.max(ICON, lines.size() * font.lineHeight) + STEP_GAP)
                .sum() - STEP_GAP;
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height;
    }

    void render(GuiGraphics graphics, Font font) {
        EditorGui.panel(graphics, left, top, width, height);
        graphics.drawString(font, EditorGui.text("empty.title"), left + PAD, top + PAD, Palette.HEADING, true);
        int y = top + PAD + font.lineHeight + TITLE_GAP;
        for (int index = 0; index < STEPS.size(); index++) {
            List<FormattedCharSequence> lines = wrapped.get(index);
            EditorGui.icon(graphics, STEPS.get(index).icon(), left + PAD, y - (ICON - font.lineHeight) / 2 - 1, ICON);
            int lineY = y;
            for (FormattedCharSequence line : lines) {
                graphics.drawString(font, line, left + PAD + ICON + ICON_GAP, lineY, index == STEPS.size() - 1 ? Palette.GOLD : Palette.TEXT, false);
                lineY += font.lineHeight;
            }
            y += Math.max(ICON, lines.size() * font.lineHeight) + STEP_GAP;
        }
    }
}
