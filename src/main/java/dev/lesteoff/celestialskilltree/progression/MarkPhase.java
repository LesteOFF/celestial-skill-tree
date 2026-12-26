package dev.lesteoff.celestialskilltree.progression;

public enum MarkPhase {
    FILLING, STUCK, FAR, FULL, LOST, TAKEN;

    public static MarkPhase of(boolean near, boolean full, boolean filling) {
        if (full) {
            return FULL;
        }
        if (!near) {
            return FAR;
        }
        return filling ? FILLING : STUCK;
    }

    public boolean active() {
        return this != LOST && this != TAKEN;
    }
}
