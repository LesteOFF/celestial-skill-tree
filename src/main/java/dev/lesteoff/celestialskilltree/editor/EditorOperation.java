package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public sealed interface EditorOperation {
    Set<String> paths();

    void applyTo(Map<String, JsonObject> files);

    record SetField(String path, String pointer, JsonElement value) implements EditorOperation {
        @Override
        public Set<String> paths() {
            return Set.of(path);
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            JsonPointer.set(files.computeIfAbsent(path, missing -> new JsonObject()), pointer, value);
        }
    }

    record ReplaceFile(String path, JsonObject json) implements EditorOperation {
        @Override
        public Set<String> paths() {
            return Set.of(path);
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            files.put(path, json.deepCopy());
        }
    }

    record AddEntry(Folder folder, String id, JsonObject json) implements EditorOperation {
        @Override
        public Set<String> paths() {
            return Set.of(folder.path(id));
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            files.put(folder.path(id), json.deepCopy());
        }
    }

    record RemoveEntry(Folder folder, String id) implements EditorOperation {
        @Override
        public Set<String> paths() {
            return Set.of(folder.path(id));
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            files.put(folder.path(id), EditorDocument.disabledFile());
        }
    }

    record AddNotable(String theme, JsonObject json) implements EditorOperation {
        @Override
        public Set<String> paths() {
            return Set.of(Folder.THEMES.path(theme));
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            JsonArray notables = array(files.get(Folder.THEMES.path(theme)), "notables");
            String id = json.get("id").getAsString();
            removeWhere(notables, notable -> id.equals(text(notable, "id")));
            notables.add(json.deepCopy());
        }
    }

    record RemoveNotable(String theme, String id) implements EditorOperation {
        @Override
        public Set<String> paths() {
            return Set.of(Folder.THEMES.path(theme));
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            removeWhere(array(files.get(Folder.THEMES.path(theme)), "notables"), notable -> id.equals(text(notable, "id")));
        }
    }

    record PinNode(String id, double x, double y) implements LayoutOperation {
        @Override
        public void applyToLayout(JsonObject layout) {
            JsonArray position = new JsonArray();
            position.add(x);
            position.add(y);
            object(layout, LayoutParser.PINS).add(id, position);
        }
    }

    record UnpinNode(String id) implements LayoutOperation {
        @Override
        public void applyToLayout(JsonObject layout) {
            object(layout, LayoutParser.PINS).remove(id);
        }
    }

    record AddLink(String a, String b, String style) implements LayoutOperation {
        @Override
        public void applyToLayout(JsonObject layout) {
            if (!removeWhere(array(layout, LayoutParser.REMOVED_LINKS), joins(a, b))) {
                removeWhere(array(layout, LayoutParser.ADDED_LINKS), joins(a, b));
                JsonObject link = new JsonObject();
                link.addProperty("a", a);
                link.addProperty("b", b);
                link.addProperty("style", style);
                array(layout, LayoutParser.ADDED_LINKS).add(link);
            }
        }
    }

    record RemoveLink(String a, String b) implements LayoutOperation {
        @Override
        public void applyToLayout(JsonObject layout) {
            if (!removeWhere(array(layout, LayoutParser.ADDED_LINKS), joins(a, b))) {
                removeWhere(array(layout, LayoutParser.REMOVED_LINKS), joins(a, b));
                JsonObject link = new JsonObject();
                link.addProperty("a", a);
                link.addProperty("b", b);
                array(layout, LayoutParser.REMOVED_LINKS).add(link);
            }
        }
    }

    record AddLooseNode(JsonObject json) implements LayoutOperation {
        @Override
        public void applyToLayout(JsonObject layout) {
            String id = json.get("id").getAsString();
            removeWhere(array(layout, LayoutParser.LOOSE_NODES), node -> id.equals(text(node, "id")));
            array(layout, LayoutParser.LOOSE_NODES).add(json.deepCopy());
        }
    }

    record RemoveLooseNode(String id) implements LayoutOperation {
        @Override
        public void applyToLayout(JsonObject layout) {
            removeWhere(array(layout, LayoutParser.LOOSE_NODES), node -> id.equals(text(node, "id")));
            removeWhere(array(layout, LayoutParser.ADDED_LINKS), link -> id.equals(text(link, "a")) || id.equals(text(link, "b")));
            object(layout, LayoutParser.PINS).remove(id);
        }
    }

    sealed interface LayoutOperation extends EditorOperation permits PinNode, UnpinNode, AddLink, RemoveLink, AddLooseNode, RemoveLooseNode {
        void applyToLayout(JsonObject layout);

        @Override
        default Set<String> paths() {
            return Set.of(EditorDocument.LAYOUT);
        }

        @Override
        default void applyTo(Map<String, JsonObject> files) {
            applyToLayout(files.computeIfAbsent(EditorDocument.LAYOUT, missing -> new JsonObject()));
        }
    }

    private static Predicate<JsonElement> joins(String a, String b) {
        return link -> {
            String first = text(link, "a");
            String second = text(link, "b");
            return (a.equals(first) && b.equals(second)) || (a.equals(second) && b.equals(first));
        };
    }

    private static String text(JsonElement element, String key) {
        return JsonPointer.string(element, key).orElse(null);
    }

    private static JsonArray array(JsonObject owner, String key) {
        if (!owner.has(key) || !owner.get(key).isJsonArray()) {
            owner.add(key, new JsonArray());
        }
        return owner.getAsJsonArray(key);
    }

    private static JsonObject object(JsonObject owner, String key) {
        if (!owner.has(key) || !owner.get(key).isJsonObject()) {
            owner.add(key, new JsonObject());
        }
        return owner.getAsJsonObject(key);
    }

    private static boolean removeWhere(JsonArray array, Predicate<JsonElement> matches) {
        boolean removed = false;
        for (int index = array.size() - 1; index >= 0; index--) {
            if (matches.test(array.get(index))) {
                array.remove(index);
                removed = true;
            }
        }
        return removed;
    }
}
