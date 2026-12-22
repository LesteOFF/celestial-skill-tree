package dev.lesteoff.celestialskilltree.generation;

public record TreeLayout(boolean shuffleClasses, boolean seededPaths) {
    public static final TreeLayout LEGACY = new TreeLayout(false, false);
    public static final TreeLayout PINNED = new TreeLayout(false, true);
    public static final TreeLayout SEEDED = new TreeLayout(true, true);
}
