package dev.lesteoff.celestialskilltree.progression;

public enum AllyMode {
    FOLLOW, GUARD, PASSIVE;

    public AllyMode next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
