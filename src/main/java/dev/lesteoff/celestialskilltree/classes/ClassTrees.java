package dev.lesteoff.celestialskilltree.classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class ClassTrees {
    private static volatile Map<String, ClassTree> trees = Map.of();
    private static volatile Map<String, String> sources = Map.of();
    private static volatile Optional<AscensionTree> ascension = Optional.empty();
    private static volatile String ascensionSource = "";

    private ClassTrees() {
    }

    public static ValidationReport install(Map<String, JsonElement> files, KnownIds known) {
        ValidationReport report = new ValidationReport();
        trees = ClassCatalogs.build(files, known, report);
        Map<String, String> raw = new TreeMap<>();
        files.forEach((fileId, json) -> raw.put(fileId, json.toString()));
        sources = Map.copyOf(raw);
        return report;
    }

    public static Map<String, ClassTree> parseSynced(Map<String, String> rawFiles) {
        Map<String, JsonElement> files = new TreeMap<>();
        rawFiles.forEach((fileId, json) -> files.put(fileId, JsonParser.parseString(json)));
        return ClassCatalogs.build(files, KnownIds.PERMISSIVE, new ValidationReport());
    }

    public static ValidationReport installAscension(Optional<JsonElement> file) {
        ValidationReport report = new ValidationReport();
        ascension = file.flatMap(json -> AscensionTree.parse(json, report));
        ascensionSource = file.map(JsonElement::toString).orElse("");
        return report;
    }

    public static Optional<AscensionTree> parseSyncedAscension(String raw) {
        return raw.isEmpty() ? Optional.empty() : AscensionTree.parse(JsonParser.parseString(raw), new ValidationReport());
    }

    public static Optional<AscensionTree> ascension() {
        return ascension;
    }

    public static String ascensionSource() {
        return ascensionSource;
    }

    public static Optional<ClassTree> get(String id) {
        return Optional.ofNullable(trees.get(id));
    }

    public static Collection<ClassTree> all() {
        return trees.values();
    }

    public static Map<String, String> sources() {
        return sources;
    }
}
