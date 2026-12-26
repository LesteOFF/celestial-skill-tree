package dev.lesteoff.celestialskilltree.client.screen;

import java.util.Locale;

enum PoolShape {
    CLOSED(66, 10), OPEN(112, 13), CLOSED_SMALL(42, 6), OPEN_SMALL(66, 8), ROW(30, 3), ORB(14, 7);

    static final int COLUMNS = 6;
    static final int LINES = 10;
    static final double ROOM = 1.34;
    private static final int GRAIN = 2;
    private static final int FRAMES = COLUMNS * LINES;
    private static final int FRAME_MILLIS = 90;
    static final long LOOP_MILLIS = (long) FRAMES * FRAME_MILLIS;

    private final int width;
    private final int halfHeight;

    PoolShape(int width, int halfHeight) {
        this.width = width;
        this.halfHeight = halfHeight;
    }

    static int frame(long millis) {
        return (int) (Math.floorMod(millis, LOOP_MILLIS) / FRAME_MILLIS);
    }

    int width() {
        return width;
    }

    int halfHeight() {
        return halfHeight;
    }

    int frameWidth() {
        return (int) Math.ceil(width * ROOM * GRAIN);
    }

    int frameHeight() {
        return (int) Math.ceil(halfHeight * 2 * ROOM * GRAIN);
    }

    String sheet() {
        return "pool_" + name().toLowerCase(Locale.ROOT);
    }
}
