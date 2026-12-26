package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

final class KeyCaps {
    enum State {
        READY("key", Ink.PALE, 0), DOWN("key_down", Ink.PALE, 2), SPENT("key_spent", 0xFF847A9F, 0);

        private final ResourceLocation sprite;
        private final int letter;
        private final int pressed;

        State(String sprite, int letter, int pressed) {
            this.sprite = HudSprites.summoner(sprite);
            this.letter = letter;
            this.pressed = pressed;
        }
    }

    static final int HEIGHT = 14;
    static final int SHADOW = 0x730D0918;
    private static final int SMALLEST_WIDTH = 13;
    private static final int PAD = 4;
    private static final int LETTER_TOP = 2;
    private static final int MAX_LABEL = 54;
    private static final int LETTER_SHADE = 0xFF171124;

    private KeyCaps() {
    }

    static Optional<String> label(Font font, KeyMapping key) {
        return key.isUnbound() ? Optional.empty() : Optional.of(font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), MAX_LABEL));
    }

    static int width(Font font, String label) {
        return Math.max(SMALLEST_WIDTH, font.width(label) - 1 + 2 * PAD);
    }

    static int draw(GuiGraphics graphics, Font font, String label, int left, int top, State state) {
        int width = width(font, label);
        graphics.fill(left + 2, top + HEIGHT, left + width - 2, top + HEIGHT + 1, SHADOW);
        SummonHud.sprite(graphics, state.sprite, left, top, width, HEIGHT);
        int letterLeft = left + (width - font.width(label) + 1) / 2;
        int letterTop = top + LETTER_TOP + state.pressed;
        graphics.drawString(font, label, letterLeft, letterTop + 1, LETTER_SHADE, false);
        graphics.drawString(font, label, letterLeft, letterTop, state.letter, false);
        return width;
    }
}
