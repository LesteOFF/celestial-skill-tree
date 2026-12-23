package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

public final class NodeSources {
    public static final String EFFECTS = "/effects";
    public static final String LAYOUT_PATH = "celestialskilltree/skill_layout/main.json";
    private static final String TRUNK = "/trunk_";
    private static final String GATE = "/gate_";

    public record Source(String path, String pointer, boolean hasEffects) {
        public String field(String name) {
            return pointer + "/" + name;
        }
    }

    private NodeSources() {
    }

    public static String classPath(String id) {
        return entryPath("skill_classes", id);
    }

    public static String themePath(String id) {
        return entryPath("skill_themes", id);
    }

    public static String keystonePath(String id) {
        return entryPath("skill_keystones", id);
    }

    public static String legendaryPath(String id) {
        if (id == null) {
            return "";
        }
        String path = Ids.path(id);
        String stripped = path.startsWith("legendary/") ? Ids.namespace(id) + ":" + path.substring("legendary/".length()) : id;
        return entryPath("skill_legendaries", stripped);
    }

    public static List<Source> of(EditorDocument document, SkillNodeDefinition node) {
        return ofLookup(path -> document.file(path).orElse(null), node);
    }

    public static List<Source> of(Map<String, JsonObject> files, SkillNodeDefinition node) {
        return ofLookup(files == null ? path -> null : files::get, node);
    }

    public static JsonArray effectsOf(Map<String, JsonObject> files, SkillNodeDefinition node) {
        if (files == null || node == null) {
            return new JsonArray();
        }
        List<Source> sources = of(files, node);
        for (int index = sources.size() - 1; index >= 0; index--) {
            Source source = sources.get(index);
            if (!source.hasEffects()) {
                continue;
            }
            JsonObject file = files.get(source.path());
            if (file == null) {
                continue;
            }
            Optional<JsonElement> found = JsonPointer.get(file, source.pointer() + EFFECTS);
            if (found.isPresent() && found.get().isJsonArray()) {
                return found.get().getAsJsonArray().deepCopy();
            }
        }
        return new JsonArray();
    }

    private static List<Source> ofLookup(Function<String, JsonObject> lookup, SkillNodeDefinition node) {
        OptionalInt loose = indexById(field(lookup, LAYOUT_PATH, LayoutParser.LOOSE_NODES), node.id());
        if (loose.isPresent()) {
            return List.of(new Source(LAYOUT_PATH, "/" + LayoutParser.LOOSE_NODES + "/" + loose.getAsInt(), true));
        }
        String classFile = classPath(node.sector());
        if (node.type() == NodeType.ROOT) {
            return List.of(new Source(classFile, "", false), new Source(classFile, "/hub", true));
        }
        if (node.type() == NodeType.PORTAL || node.type() == NodeType.STAR) {
            return List.of();
        }
        if (node.type() == NodeType.KEYSTONE) {
            return List.of(new Source(keystonePath(node.id()), "", true));
        }
        if (node.type() == NodeType.LEGENDARY) {
            return List.of(new Source(legendaryPath(node.id()), "", true));
        }
        if (node.id().contains(TRUNK)) {
            return List.of(new Source(classFile, "/trunk", true));
        }
        if (node.id().contains(GATE) && node.cluster().equals(node.sector())) {
            return List.of(new Source(classFile, "/gate", true));
        }
        String themeFile = themePath(node.cluster());
        if (node.type() == NodeType.MINOR) {
            return List.of(new Source(themeFile, "", false), new Source(themeFile, "/minor", true));
        }
        String localId = node.id().substring(node.id().lastIndexOf('/') + 1);
        OptionalInt notable = indexById(field(lookup, themeFile, "notables"), localId);
        return notable.isPresent() ? List.of(new Source(themeFile, "/notables/" + notable.getAsInt(), true)) : List.of();
    }

    private static String entryPath(String directory, String id) {
        if (id == null) {
            return "";
        }
        int colon = id.indexOf(':');
        if (colon <= 0 || colon == id.length() - 1) {
            return "";
        }
        return id.substring(0, colon) + "/" + directory + "/" + id.substring(colon + 1) + ".json";
    }

    private static JsonElement field(Function<String, JsonObject> lookup, String path, String member) {
        JsonObject file = lookup.apply(path);
        return file == null ? null : file.get(member);
    }

    private static OptionalInt indexById(JsonElement array, String id) {
        if (array == null || !array.isJsonArray()) {
            return OptionalInt.empty();
        }
        JsonArray entries = array.getAsJsonArray();
        for (int index = 0; index < entries.size(); index++) {
            if (JsonPointer.string(entries.get(index), "id").filter(id::equals).isPresent()) {
                return OptionalInt.of(index);
            }
        }
        return OptionalInt.empty();
    }
}
