package dev.lesteoff.celestialskilltree.classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class ClassCatalogs {
    public static final String FOLDER = "class_catalog";
    private static final long LAYOUT_SEED = 0L;
    private static final String CLASS_FILE = "class";
    private static final String RULES_FILE = "rules";
    private static final String THEMES = "themes/";
    private static final String KEYSTONES = "keystones/";
    private static final String UNLOCK_COST = "unlock_cost";
    private static final int DEFAULT_UNLOCK_COST = 10;
    private static final String DEFAULT_ICON = "celestialskilltree:textures/skill_icons/ghost.png";

    private record Sources(Map<String, JsonElement> classes, Map<String, JsonElement> themes, Map<String, JsonElement> keystones,
                           Map<String, JsonElement> rules) {
        Sources() {
            this(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
        }
    }

    private ClassCatalogs() {
    }

    public static Map<String, ClassTree> build(Map<String, JsonElement> files, KnownIds known, ValidationReport report) {
        Map<String, Sources> byClass = new TreeMap<>();
        files.forEach((fileId, json) -> sort(fileId, json, byClass, report));
        Map<String, ClassTree> trees = new LinkedHashMap<>();
        byClass.forEach((classKey, sources) -> tree(classKey, sources, known, report).ifPresent(tree -> trees.put(tree.id(), tree)));
        return Map.copyOf(trees);
    }

    private static void sort(String fileId, JsonElement json, Map<String, Sources> byClass, ValidationReport report) {
        int colon = fileId.indexOf(':');
        int slash = fileId.indexOf('/', colon + 1);
        if (slash < 0) {
            report.error(FOLDER + "/" + fileId, "", "class catalog files belong in a folder named after the class");
            return;
        }
        String classKey = fileId.substring(0, slash);
        String rest = fileId.substring(slash + 1);
        Sources sources = byClass.computeIfAbsent(classKey, key -> new Sources());
        if (rest.equals(CLASS_FILE)) {
            sources.classes().put(classKey, json);
        } else if (rest.equals(RULES_FILE)) {
            sources.rules().put(classKey, json);
        } else if (rest.startsWith(THEMES)) {
            sources.themes().put(classKey + "/" + rest.substring(THEMES.length()), json);
        } else if (rest.startsWith(KEYSTONES)) {
            sources.keystones().put(classKey + "/" + rest.substring(KEYSTONES.length()), json);
        } else {
            report.warn(FOLDER + "/" + fileId, "", "unknown class catalog file, ignored");
        }
    }

    private static Optional<ClassTree> tree(String classKey, Sources sources, KnownIds known, ValidationReport report) {
        String source = FOLDER + "/" + classKey;
        JsonElement classFile = sources.classes().get(classKey);
        if (classFile == null || !classFile.isJsonObject()) {
            report.error(source, "", "missing class.json");
            return Optional.empty();
        }
        JsonObject meta = classFile.getAsJsonObject();
        CatalogParser.Outcome outcome = new CatalogParser(known).parse(new CatalogSources(Map.of(classKey, sectorOnly(meta)), sources.themes(),
                sources.keystones(), Optional.ofNullable(sources.rules().get(classKey))));
        report.addAll(outcome.report());
        Optional<SkillGraphSnapshot> graph = outcome.catalog().flatMap(catalog -> {
            TreeGenerator.Result result = TreeGenerator.generate(classKey.replace(":", ":class/"), catalog, LAYOUT_SEED, TreeDraw.EMPTY);
            report.addAll(result.report());
            return result.graph();
        });
        return graph.map(generated -> new ClassTree(classKey.substring(classKey.indexOf(':') + 1), text(meta, "name", classKey),
                text(meta, "icon", DEFAULT_ICON), meta.has(UNLOCK_COST) ? meta.get(UNLOCK_COST).getAsInt() : DEFAULT_UNLOCK_COST,
                generated));
    }

    private static JsonObject sectorOnly(JsonObject classFile) {
        JsonObject sector = classFile.deepCopy();
        sector.remove(UNLOCK_COST);
        return sector;
    }

    private static String text(JsonObject json, String key, String fallback) {
        return json.has(key) ? json.get(key).getAsString() : fallback;
    }
}
