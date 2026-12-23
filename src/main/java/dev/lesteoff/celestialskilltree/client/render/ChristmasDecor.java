package dev.lesteoff.celestialskilltree.client.render;

import net.minecraft.client.gui.GuiGraphics;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.util.Random;

final class ChristmasDecor {
    private static final MonthDay FIRST_DAY = MonthDay.of(Month.DECEMBER, 1);
    private static final MonthDay LAST_DAY = MonthDay.of(Month.JANUARY, 6);
    private static final int HAT_WIDTH = 40;
    private static final int HAT_HEIGHT = 36;
    private static final int HAT_OFFSET_X = 18;
    private static final int HAT_OFFSET_Y = -74;
    private static final int FLAKES = 48;
    private static final long SNOW_SEED = 1225L;
    private static final int SNOW_COLOR = 0xDCE8F8;

    private ChristmasDecor() {
    }

    static boolean isSeason(LocalDate date) {
        MonthDay day = MonthDay.from(date);
        return !day.isBefore(FIRST_DAY) || !day.isAfter(LAST_DAY);
    }

    static void hat(GuiGraphics graphics, double planetX, double planetY, double texel) {
        BackgroundRenderer.sprite(graphics, BackgroundRenderer.SANTA_HAT,
                planetX + HAT_OFFSET_X * texel, planetY + HAT_OFFSET_Y * texel, HAT_WIDTH * texel, HAT_HEIGHT * texel,
                0, 0, HAT_WIDTH, HAT_HEIGHT, HAT_WIDTH, HAT_HEIGHT);
    }

    static void snow(GuiGraphics graphics, int w, int h, double seconds) {
        graphics.drawManaged(() -> {
            Random random = new Random(SNOW_SEED);
            for (int i = 0; i < FLAKES; i++) {
                double column = random.nextDouble();
                double start = random.nextDouble();
                double depth = random.nextDouble();
                double x = (column + Math.sin(seconds * 0.35 + i) * 0.008) * w;
                double y = (start + seconds * (0.015 + 0.02 * depth)) % 1.0 * h;
                flake(graphics, x, y, (2 + 2 * depth) * h / 540.0, 0.2 + 0.3 * depth);
            }
        });
    }

    private static void flake(GuiGraphics graphics, double x, double y, double size, double opacity) {
        int alpha = (int) Math.round(255 * opacity);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale((float) size, (float) size, 1f);
        graphics.fill(0, 0, 1, 1, alpha << 24 | SNOW_COLOR);
        graphics.pose().popPose();
    }
}
