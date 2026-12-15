package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.Optional;

public final class JsonPointer {
    private JsonPointer() {
    }

    public static Optional<JsonElement> get(JsonElement root, String pointer) {
        if (pointer.isEmpty()) {
            return Optional.of(root);
        }
        JsonElement node = root;
        for (String key : keys(pointer)) {
            node = child(node, key);
            if (node == null) {
                return Optional.empty();
            }
        }
        return Optional.of(node);
    }

    public static Optional<String> string(JsonElement root, String pointer) {
        return get(root, pointer).filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString);
    }

    public static void set(JsonObject root, String pointer, JsonElement value) {
        String[] keys = keys(pointer);
        JsonElement parent = root;
        for (int index = 0; index < keys.length - 1; index++) {
            JsonElement next = child(parent, keys[index]);
            if (next == null || !holds(next, keys[index + 1])) {
                next = isIndex(keys[index + 1]) ? new JsonArray() : new JsonObject();
                put(parent, keys[index], next);
            }
            parent = next;
        }
        String last = keys[keys.length - 1];
        if (value == null || value.isJsonNull()) {
            remove(parent, last);
        } else {
            put(parent, last, value.deepCopy());
        }
    }

    private static String[] keys(String pointer) {
        return pointer.startsWith("/") ? pointer.substring(1).split("/") : pointer.split("/");
    }

    private static boolean isIndex(String key) {
        return !key.isEmpty() && key.chars().allMatch(Character::isDigit);
    }

    private static boolean holds(JsonElement node, String key) {
        return node.isJsonObject() || (node.isJsonArray() && isIndex(key));
    }

    private static JsonElement child(JsonElement node, String key) {
        if (node.isJsonObject()) {
            return node.getAsJsonObject().get(key);
        }
        if (node.isJsonArray() && isIndex(key) && Integer.parseInt(key) < node.getAsJsonArray().size()) {
            return node.getAsJsonArray().get(Integer.parseInt(key));
        }
        return null;
    }

    private static void put(JsonElement parent, String key, JsonElement value) {
        if (parent.isJsonObject()) {
            parent.getAsJsonObject().add(key, value);
            return;
        }
        JsonArray array = parent.getAsJsonArray();
        int index = Integer.parseInt(key);
        while (array.size() <= index) {
            array.add(JsonNull.INSTANCE);
        }
        array.set(index, value);
    }

    private static void remove(JsonElement parent, String key) {
        if (parent.isJsonObject()) {
            parent.getAsJsonObject().remove(key);
        } else if (parent.isJsonArray() && isIndex(key) && Integer.parseInt(key) < parent.getAsJsonArray().size()) {
            parent.getAsJsonArray().remove(Integer.parseInt(key));
        }
    }
}
