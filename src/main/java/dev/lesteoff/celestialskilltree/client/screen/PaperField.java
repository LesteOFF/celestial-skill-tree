package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class PaperField extends EditBox {
    static final int HEIGHT = 14;
    private static final int TEXT_TOP = 4;
    private static final int CARET_ROOM = 2;
    private static final int BLINK_MILLIS = 300;
    private static final int SELECTION = 0x506D49B8;

    private final Font font;
    private final Component hint;
    private final int indent;

    PaperField(Font font, int left, int top, int width, int indent, Component label, Component hint) {
        super(font, left + indent, top, width - indent, HEIGHT, label);
        this.font = font;
        this.hint = hint;
        this.indent = indent;
        setBordered(false);
        setFilter(text -> font.width(text) <= room());
    }

    private int room() {
        return width - CARET_ROOM;
    }

    @Override
    public void setValue(String text) {
        super.setValue(font.plainSubstrByWidth(text, room()));
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        String typed = getValue();
        int top = getY() + TEXT_TOP;
        PaperStyle.rule(graphics, getX() - indent, getX() + width, getY() + HEIGHT - 1, isHoveredOrFocused());
        if (typed.isEmpty()) {
            graphics.drawString(font, GuiText.fitted(font, hint, room()), getX() + CARET_ROOM, top, PaperStyle.DIM, false);
        }
        String marked = getHighlighted();
        int cursor = getCursorPosition();
        int start = typed.startsWith(marked, cursor) ? cursor : cursor - marked.length();
        int from = getX() + font.width(typed.substring(0, start));
        graphics.fill(from, top - 1, from + font.width(marked), top + font.lineHeight, SELECTION);
        graphics.drawString(font, typed, getX(), top, PaperStyle.INK, false);
        if (isFocused() && Util.getMillis() / BLINK_MILLIS % 2 == 0) {
            int caret = getX() + font.width(typed.substring(0, cursor));
            graphics.fill(caret, top - 1, caret + 1, top + font.lineHeight - 1, PaperStyle.INK);
        }
    }
}
