package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.Locale;

final class MouseIcon {
    enum Part {
        LEFT, RIGHT, WHEEL;

        private final ResourceLocation lit = HudSprites.summoner("mouse_" + name().toLowerCase(Locale.ROOT) + "_lit");
    }

    static final int WIDTH = 11;
    static final int HEIGHT = 14;
    private static final ResourceLocation BODY = HudSprites.summoner("mouse");
    private static final ResourceLocation BODY_WITH_WHEEL = HudSprites.summoner("mouse_wheel");
    private static final int WHEEL_LEFT = 4;
    private static final int WHEEL_TOP = 2;
    private static final int WHEEL_WIDTH = 3;
    private static final int WHEEL_HEIGHT = 5;
    private static final int NOTCH_GAP = 3;
    private static final int NOTCH_MILLIS = 170;
    private static final double BEAT_MILLIS = 260;

    private MouseIcon() {
    }

    static void draw(GuiGraphics graphics, Part part, int left, int top, double struck, int rgb) {
        double beat = 0.5 + 0.5 * Math.sin(Ink.clock() / BEAT_MILLIS);
        graphics.fill(left + 3, top + HEIGHT, left + WIDTH - 3, top + HEIGHT + 1, KeyCaps.SHADOW);
        SummonHud.sprite(graphics, part == Part.WHEEL ? BODY_WITH_WHEEL : BODY, left, top, WIDTH, HEIGHT);
        int glow = Ink.blend(rgb, Ink.PALE, struck * 0.7 + beat * 0.18);
        graphics.setColor(FastColor.ARGB32.red(glow) / 255f, FastColor.ARGB32.green(glow) / 255f, FastColor.ARGB32.blue(glow) / 255f, Ink.alpha());
        SummonHud.sprite(graphics, part.lit, left, top, WIDTH, HEIGHT);
        graphics.setColor(1, 1, 1, Ink.alpha());
        if (part == Part.WHEEL) {
            int wheelTop = top + WHEEL_TOP;
            for (int notch = (int) (Ink.clock() / NOTCH_MILLIS % NOTCH_GAP); notch < WHEEL_HEIGHT; notch += NOTCH_GAP) {
                graphics.fill(left + WHEEL_LEFT, wheelTop + notch, left + WHEEL_LEFT + WHEEL_WIDTH, wheelTop + notch + 1, Ink.PALE);
            }
        }
    }
}
