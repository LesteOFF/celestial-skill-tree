package dev.lesteoff.celestialskilltree.generation;

public record TreeExtras(boolean legendaries, boolean star) {
    public static final TreeExtras NONE = new TreeExtras(false, false);
}
