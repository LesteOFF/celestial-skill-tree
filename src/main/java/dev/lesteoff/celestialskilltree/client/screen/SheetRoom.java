package dev.lesteoff.celestialskilltree.client.screen;

record SheetRoom(int picture, boolean colors, boolean attack) {
    static final int COLORS_HEIGHT = 28;
    static final int ATTACK_HEIGHT = 18;
    private static final int SMALLEST_PICTURE = 48;

    static SheetRoom of(int free, int preferred, boolean colored, boolean attacks) {
        boolean colors = colored && free - COLORS_HEIGHT >= SMALLEST_PICTURE;
        int left = colors ? free - COLORS_HEIGHT : free;
        boolean attack = attacks && colors && left - ATTACK_HEIGHT >= SMALLEST_PICTURE;
        return new SheetRoom(Math.clamp(attack ? left - ATTACK_HEIGHT : left, SMALLEST_PICTURE, preferred), colors, attack);
    }
}
