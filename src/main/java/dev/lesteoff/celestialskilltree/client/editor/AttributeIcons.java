package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;

import java.util.HashMap;
import java.util.Map;

final class AttributeIcons {
    private AttributeIcons() {
    }

    static IconPreview.Painter painter(EditorDocument document) {
        Map<String, String> icons = mostUsed(document);
        return (graphics, raw, x, y) -> icons.containsKey(raw) && IconPreview.draw(graphics, icons.get(raw), x, y, EditorIcons.SIZE);
    }

    private static Map<String, String> mostUsed(EditorDocument document) {
        Map<String, Map<String, Integer>> counts = new HashMap<>();
        HandTreeOperations.tree(document).ifPresent(tree -> tree.nodes().forEach(node -> count(node, counts)));
        Map<String, String> icons = new HashMap<>();
        counts.forEach((attribute, byIcon) -> byIcon.entrySet().stream().max(Map.Entry.comparingByValue())
                .ifPresent(best -> icons.put(attribute, best.getKey())));
        return icons;
    }

    private static void count(HandTree.HandNode node, Map<String, Map<String, Integer>> counts) {
        for (JsonElement effect : node.effects()) {
            if (effect.isJsonObject()) {
                JsonObject object = effect.getAsJsonObject();
                if (object.has("attribute") && object.get("attribute").isJsonPrimitive()) {
                    counts.computeIfAbsent(object.get("attribute").getAsString(), missing -> new HashMap<>()).merge(node.icon(), 1, Integer::sum);
                }
            }
        }
    }
}
