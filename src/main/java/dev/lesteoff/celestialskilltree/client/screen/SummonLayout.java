package dev.lesteoff.celestialskilltree.client.screen;

record SummonLayout(boolean small, int width, int bottom, int poolX, int poolY, PoolShape closed, PoolShape opened, int figureWidth, int figureHeight, int orbit,
                    int textLeft, int shift, int right, int listFloor, int pitch, int helpLeft, int helpTop, int helpPitch) {
    private static final int SMALL_BELOW = 300;
    private static final int HOTBAR_HALF = 91;
    private static final int LIFT = 38;

    static SummonLayout of(int width, int height) {
        SummonLayout wanted = height < SMALL_BELOW ? small(width, height) : normal(width, height);
        boolean overHotbar = wanted.poolX - wanted.opened.width() / 2 < width / 2 + HOTBAR_HALF;
        return !overHotbar ? wanted : height < SMALL_BELOW ? small(width, height - LIFT) : normal(width, height - LIFT);
    }

    private static SummonLayout normal(int width, int floor) {
        return new SummonLayout(false, width, floor, width - 160, floor - 14, PoolShape.CLOSED, PoolShape.OPEN, 44, 46, 37, width - 120, 32, width - 6,
                floor - 57, 22, width - 114, floor - 106, 17);
    }

    private static SummonLayout small(int width, int floor) {
        return new SummonLayout(true, width, floor, width - 110, floor - 9, PoolShape.CLOSED_SMALL, PoolShape.OPEN_SMALL, 28, 23, 23, width - 87, 21, width - 3,
                floor - 53, 11, width - 108, floor - 96, 14);
    }
}
