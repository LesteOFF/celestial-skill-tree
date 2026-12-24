package dev.lesteoff.celestialskilltree.generation;

public record TreeExtras(boolean legendaries, boolean star, boolean specializations, Bridges bridges) {
    public enum Bridges {
        FULL, PAIRED, OPEN_INNER
    }

    public TreeExtras(boolean legendaries, boolean star, boolean specializations, boolean proceduralBridges) {
        this(legendaries, star, specializations, proceduralBridges ? Bridges.OPEN_INNER : Bridges.FULL);
    }

    public boolean proceduralBridges() {
        return bridges != Bridges.FULL;
    }

    public TreeExtras(boolean legendaries, boolean star) {
        this(legendaries, star, false, false);
    }

    public TreeExtras(boolean legendaries, boolean star, boolean specializations) {
        this(legendaries, star, specializations, false);
    }

    public static final TreeExtras NONE = new TreeExtras(false, false);
}
