package dev.lesteoff.celestialskilltree.generation;

public record TreeRules(int nodesPerClass, int maxClasses, int minThemesForOwnClass, int maxCopiesPerSkill, boolean varyBySeed,
                        boolean portals, int maxSpecializedCopies, int wheelSlices) {
    public TreeRules(int nodesPerClass, int maxClasses, int minThemesForOwnClass, int maxCopiesPerSkill, boolean varyBySeed,
                     boolean portals, int maxSpecializedCopies) {
        this(nodesPerClass, maxClasses, minThemesForOwnClass, maxCopiesPerSkill, varyBySeed, portals, maxSpecializedCopies, ONE_SLICE_PER_CLASS);
    }

    public TreeRules(int nodesPerClass, int maxClasses, int minThemesForOwnClass, int maxCopiesPerSkill, boolean varyBySeed,
                     boolean portals) {
        this(nodesPerClass, maxClasses, minThemesForOwnClass, maxCopiesPerSkill, varyBySeed, portals, specializedLimit(maxCopiesPerSkill));
    }

    static int specializedLimit(int common) {
        return common == 5 ? 7 : common;
    }

    public static final int ONE_SLICE_PER_CLASS = 0;
    public static final int MIN_NODES_PER_CLASS = 12;
    public static final int MAX_NODES_PER_CLASS = 180;
    public static final int DEFAULT_NODES_PER_CLASS = 100;
    public static final int MAX_CLASSES = 16;
    public static final int MAX_THEMES_FOR_OWN_CLASS = 32;
    public static final int MAX_COPIES_PER_SKILL = 20;
    public static final TreeRules DEFAULT = new TreeRules(DEFAULT_NODES_PER_CLASS, 10, 4, 5, true, true);
}
