package dev.lesteoff.celestialskilltree.client.screen;

final class SoulPages {
    static final int COLUMNS = 4;
    static final int TILE = 46;
    static final int GRID_TOP = 74;
    private static final int FOOT = 34;
    private static final int FEWEST_ROWS = 2;

    private SoulPages() {
    }

    static int pageCount(int found, int rows) {
        return Math.max(1, Math.ceilDiv(found, rows * COLUMNS));
    }

    static int rows(int bookHeight) {
        return Math.max(FEWEST_ROWS, (bookHeight - FOOT - GRID_TOP) / TILE);
    }
}
