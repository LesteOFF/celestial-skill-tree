package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeShape.Link;
import dev.lesteoff.celestialskilltree.generation.TreeShape.LinkKind;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

public final class ProceduralBridges {
    private static final long V1_SALT = 0x4252494447455331L;

    private ProceduralBridges() {
    }

    public static TreeShape apply(TreeShape full, long effectiveSeed) {
        return apply(full, effectiveSeed, TreeExtras.Bridges.PAIRED);
    }

    public static TreeShape apply(TreeShape full, long effectiveSeed, TreeExtras.Bridges mode) {
        List<ClassShape> classes = full.classes();
        int count = classes.size();
        if (count < 2 || mode == TreeExtras.Bridges.FULL) {
            return full;
        }
        Set<Link> existingBridges = bridgeSet(full.links());
        if (existingBridges.isEmpty()) {
            return full;
        }
        Set<Link> removed = new HashSet<>();
        for (int border = 0; border < count; border++) {
            ClassShape from = classes.get(border);
            ClassShape to = classes.get((border + 1) % count);
            collectRemovals(borderBridges(from, to, existingBridges), border, effectiveSeed, mode, removed);
        }
        if (removed.isEmpty()) {
            return full;
        }
        List<Link> kept = full.links().stream().filter(link -> !removed.contains(link)).toList();
        return new TreeShape(classes, kept);
    }

    private static Set<Link> bridgeSet(List<Link> links) {
        Set<Link> bridges = new HashSet<>();
        for (Link link : links) {
            if (link.kind() == LinkKind.BRIDGE) {
                bridges.add(link);
            }
        }
        return bridges;
    }

    private static List<Link> borderBridges(ClassShape from, ClassShape to, Set<Link> existing) {
        List<Link> bridges = new ArrayList<>();
        addExistingBridge(from.inner(), to.inner(), existing, bridges);
        int shared = Math.min(from.arcs().size(), to.arcs().size());
        for (int level = 0; level < shared; level++) {
            addExistingBridge(from.arcs().get(level), to.arcs().get(level), existing, bridges);
        }
        return bridges;
    }

    private static void addExistingBridge(List<Slot> fromRing, List<Slot> toRing, Set<Link> existing, List<Link> bridges) {
        if (fromRing.isEmpty() || toRing.isEmpty()) {
            return;
        }
        Link candidate = new Link(fromRing.get(fromRing.size() - 1).key(), toRing.get(0).key(), LinkKind.BRIDGE);
        if (existing.contains(candidate)) {
            bridges.add(candidate);
        }
    }

    private static void collectRemovals(List<Link> bridges, int border, long effectiveSeed, TreeExtras.Bridges mode, Set<Link> removed) {
        int pairs = bridges.size() / 2;
        for (int pairIndex = 0; pairIndex < pairs; pairIndex++) {
            boolean keepInner = keepInner(effectiveSeed, border, pairIndex);
            if (pairIndex == 0 && !keepInner && mode == TreeExtras.Bridges.OPEN_INNER) {
                continue;
            }
            removed.add(bridges.get(pairIndex * 2 + (keepInner ? 1 : 0)));
        }
    }

    private static boolean keepInner(long effectiveSeed, int border, int pairIndex) {
        return new SplittableRandom(effectiveSeed ^ V1_SALT ^ ((long) border << 32) ^ pairIndex).nextBoolean();
    }
}
