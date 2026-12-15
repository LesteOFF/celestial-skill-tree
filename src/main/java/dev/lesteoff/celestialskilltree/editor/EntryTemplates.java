package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public final class EntryTemplates {
    public static final String DEFAULT_EFFECT = "{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":1}";
    private static final String DEFAULT_ICON = "minecraft:nether_star";

    private EntryTemplates() {
    }

    public static JsonObject effect() {
        return JsonParser.parseString(DEFAULT_EFFECT).getAsJsonObject();
    }

    public static JsonObject withEffect(JsonObject entry) {
        JsonArray effects = new JsonArray();
        effects.add(effect());
        entry.add("effects", effects);
        return entry;
    }

    public static String uniqueId(String base, Predicate<String> taken) {
        String candidate = base;
        for (int number = 2; taken.test(candidate); number++) {
            candidate = base + "_" + number;
        }
        return candidate;
    }

    public static String classPath(String classId) {
        return classId.substring(classId.indexOf(':') + 1);
    }

    public static EditorOperation.AddEntry newClass(EditorDocument document) {
        String id = uniqueId(EditorDocument.NAMESPACE + ":new_class", taken(document, Folder.CLASSES));
        JsonObject entry = new JsonObject();
        entry.addProperty("name", "New class");
        entry.addProperty("icon", DEFAULT_ICON);
        entry.add("hub", withEffect(new JsonObject()));
        JsonObject trunk = withEffect(new JsonObject());
        trunk.addProperty("name", "New class trunk");
        entry.add("trunk", trunk);
        return new EditorOperation.AddEntry(Folder.CLASSES, id, entry);
    }

    public static EditorOperation.AddEntry newTheme(EditorDocument document, String classId) {
        String id = uniqueId(EditorDocument.NAMESPACE + ":" + classPath(classId) + "/new_theme", taken(document, Folder.THEMES));
        JsonObject entry = new JsonObject();
        entry.addProperty("class", classId);
        entry.addProperty("name", "New theme");
        entry.addProperty("icon", DEFAULT_ICON);
        entry.add("minor", withEffect(new JsonObject()));
        entry.add("notables", new JsonArray());
        return new EditorOperation.AddEntry(Folder.THEMES, id, entry);
    }

    public static EditorOperation.AddEntry newKeystone(EditorDocument document, String classId) {
        String id = uniqueId(EditorDocument.NAMESPACE + ":" + classPath(classId) + "/new_keystone", taken(document, Folder.KEYSTONES));
        JsonObject entry = withEffect(new JsonObject());
        entry.addProperty("class", classId);
        entry.addProperty("name", "New keystone");
        entry.addProperty("text", "Describe what this keystone does.");
        return new EditorOperation.AddEntry(Folder.KEYSTONES, id, entry);
    }

    public static EditorOperation.AddNotable newNotable(EditorDocument document, String themeId) {
        Set<String> used = new HashSet<>();
        document.entry(Folder.THEMES, themeId).map(theme -> theme.get("notables")).filter(JsonElement::isJsonArray)
                .ifPresent(notables -> notables.getAsJsonArray().forEach(notable -> JsonPointer.string(notable, "id").ifPresent(used::add)));
        JsonObject notable = withEffect(new JsonObject());
        notable.addProperty("id", uniqueId("new_notable", used::contains));
        notable.addProperty("name", "New notable");
        return new EditorOperation.AddNotable(themeId, notable);
    }

    public static EditorOperation.AddLooseNode newLooseNode(EditorDocument document, String classId, Vec2 position, Set<String> treeIds) {
        Set<String> used = new HashSet<>(treeIds);
        document.file(EditorDocument.LAYOUT).map(layout -> layout.get(LayoutParser.LOOSE_NODES)).filter(JsonElement::isJsonArray)
                .ifPresent(nodes -> nodes.getAsJsonArray().forEach(node -> JsonPointer.string(node, "id").ifPresent(used::add)));
        JsonObject node = withEffect(new JsonObject());
        node.addProperty("id", uniqueId(classId + "/loose", used::contains));
        node.addProperty("sector", classId);
        node.addProperty("kind", "notable");
        JsonArray at = new JsonArray();
        at.add(Math.round(position.x()));
        at.add(Math.round(position.y()));
        node.add("position", at);
        node.addProperty("name", "Loose skill");
        node.addProperty("icon", DEFAULT_ICON);
        return new EditorOperation.AddLooseNode(node);
    }

    public static EditorOperation.AddEntry duplicate(EditorDocument document, Folder folder, String id) {
        JsonObject copy = document.entry(folder, id).orElseThrow().deepCopy();
        return new EditorOperation.AddEntry(folder, uniqueId(id + "_copy", taken(document, folder)), copy);
    }

    private static Predicate<String> taken(EditorDocument document, Folder folder) {
        return id -> document.file(folder.path(id)).isPresent();
    }
}
