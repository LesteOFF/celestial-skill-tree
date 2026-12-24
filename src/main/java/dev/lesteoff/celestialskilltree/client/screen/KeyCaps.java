package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

final class KeyCaps {
    static final int HEIGHT = 11;
    private static final int PAD = 2;
    private static final int MAX_LABEL = 30;
    private static final int EDGE = 0xFF120C18;
    private static final int FACE = 0xFF2C2038;
    private static final int LIGHT = 0xFF4E3D63;

    private KeyCaps() {
    }

    static String label(Font font, KeyMapping key) {
        return font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), MAX_LABEL);
    }

    static int width(Font font, String label) {
        return Math.max(HEIGHT, font.width(label) + 2 * PAD + 1);
    }

    static int draw(GuiGraphics graphics, Font font, String label, int left, int top, boolean ready) {
        int width = width(font, label);
        graphics.fill(left, top, left + width, top + HEIGHT, EDGE);
        graphics.fill(left + 1, top + 1, left + width - 1, top + HEIGHT - 2, FACE);
        graphics.fill(left + 1, top + 1, left + width - 1, top + 2, LIGHT);
        graphics.drawString(font, label, left + (width - font.width(label)) / 2 + 1, top + (HEIGHT - 2 - font.lineHeight) / 2 + 2,
                ready ? Palette.TEXT : Palette.faint(), false);
        return width;
    }
}
