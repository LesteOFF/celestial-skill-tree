package dev.lesteoff.celestialskilltree.client.summon;

final class SoulHold {
    static final long TAP_MILLIS = 170;
    private boolean down;
    private boolean open;
    private long pressedAt;

    void press(long now) {
        down = true;
        open = false;
        pressedAt = now;
    }

    void tick(long now) {
        if (down && now - pressedAt >= TAP_MILLIS) {
            open = true;
        }
    }

    void interact() {
        open = down;
    }

    boolean release() {
        boolean tapped = down && !open;
        cancel();
        return tapped;
    }

    void cancel() {
        down = false;
        open = false;
    }

    boolean down() {
        return down;
    }

    boolean open() {
        return open;
    }
}
