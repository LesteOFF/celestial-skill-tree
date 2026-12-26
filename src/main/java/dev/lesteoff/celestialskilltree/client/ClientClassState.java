package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.classes.AscensionTree;
import dev.lesteoff.celestialskilltree.classes.ClassTree;
import dev.lesteoff.celestialskilltree.classes.ClassTrees;
import dev.lesteoff.celestialskilltree.classes.Milestones;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ClientClassState {
    private static ClassProgress progress = new ClassProgress();
    private static Map<String, ClassTree> trees = Map.of();
    private static Map<String, String> treeSources = Map.of();
    private static List<Milestones.Milestone> milestones = List.of();
    private static long revision;
    private static Optional<AscensionTree> ascension = Optional.empty();
    private static String ascensionSource = "";

    private ClientClassState() {
    }

    public static void reset() {
        progress = new ClassProgress();
        trees = Map.of();
        treeSources = Map.of();
        milestones = List.of();
        ascension = Optional.empty();
        ascensionSource = "";
        revision++;
    }

    public static long revision() {
        return revision;
    }

    public static void onProgress(ClassProgress received) {
        revision++;
        progress = received;
    }

    public static void onTrees(Map<String, String> sources, String ascensionRaw, List<String> milestoneEntries) {
        revision++;
        if (!ascensionRaw.equals(ascensionSource)) {
            ascensionSource = ascensionRaw;
            ascension = ClassTrees.parseSyncedAscension(ascensionRaw);
        }
        if (!sources.equals(treeSources)) {
            treeSources = Map.copyOf(sources);
            trees = ClassTrees.parseSynced(treeSources);
        }
        milestones = milestoneEntries.stream().filter(Milestones::isValid).map(Milestones::parse).toList();
    }

    public static ClassProgress progress() {
        return progress;
    }

    public static Optional<AscensionTree> ascension() {
        return ascension;
    }

    public static Collection<ClassTree> trees() {
        return trees.values();
    }

    public static Optional<ClassTree> tree(String id) {
        return Optional.ofNullable(trees.get(id));
    }

    public static Optional<ClassTree> activeTree() {
        return progress.active().stream().findFirst().flatMap(ClientClassState::tree);
    }

    public static List<Milestones.Milestone> milestones() {
        return milestones;
    }
}
