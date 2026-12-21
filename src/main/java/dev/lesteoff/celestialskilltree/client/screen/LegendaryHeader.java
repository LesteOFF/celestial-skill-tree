package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class LegendaryHeader {
    static final int CONSTELLATION_WIDTH = 60;
    private static final int INSET = 3;
    private static final int BAND_BOTTOM = 35;
    private static final int BAND_TOP_COLOR = 0xFF1A8092;
    private static final int BAND_BOTTOM_COLOR = 0xFF104254;
    private static final int EDGE_COLOR = 0xFF6EF0FA;
    private static final int LINK_COLOR = 0xFF268294;
    private static final int STAR_COLOR = 0xFFC8FCFF;

    private record Star(int fromRight, int y, int arm) {
    }

    private static final Star[] CONSTELLATION = {
            new Star(62, 28, 1), new Star(48, 21, 2), new Star(33, 30, 1), new Star(24, 22, 2), new Star(10, 26, 1)
    };

    private LegendaryHeader() {
    }

    static void draw(GuiGraphics graphics, int x, int y, int width) {
        int left = x + INSET;
        int right = x + width - INSET;
        graphics.fillGradient(left, y + INSET, right, y + BAND_BOTTOM, BAND_TOP_COLOR, BAND_BOTTOM_COLOR);
        graphics.fill(left, y + BAND_BOTTOM, right, y + BAND_BOTTOM + 1, EDGE_COLOR);
        for (int index = 1; index < CONSTELLATION.length; index++) {
            link(graphics, x + width, y, CONSTELLATION[index - 1], CONSTELLATION[index]);
        }
        for (Star star : CONSTELLATION) {
            sparkle(graphics, x + width - star.fromRight(), y + star.y(), star.arm());
        }
    }

    private static void link(GuiGraphics graphics, int right, int top, Star from, Star to) {
        int across = from.fromRight() - to.fromRight();
        int down = to.y() - from.y();
        int steps = Math.max(Math.abs(across), Math.abs(down));
        for (int step = 0; step <= steps; step++) {
            int pixelX = right - from.fromRight() + Math.round((float) across * step / steps);
            int pixelY = top + from.y() + Math.round((float) down * step / steps);
            graphics.fill(pixelX, pixelY, pixelX + 1, pixelY + 1, LINK_COLOR);
        }
    }

    private static void sparkle(GuiGraphics graphics, int centerX, int centerY, int arm) {
        graphics.fill(centerX - arm, centerY, centerX + arm + 1, centerY + 1, STAR_COLOR);
        graphics.fill(centerX, centerY - arm, centerX + 1, centerY + arm + 1, STAR_COLOR);
        graphics.fill(centerX - 1, centerY - 1, centerX + 2, centerY + 2, STAR_COLOR);
    }
}
