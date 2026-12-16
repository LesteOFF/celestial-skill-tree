package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Field;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

final class ReportFixes {
    record Fix(Component label, EditorOperation operation) {
    }

    private ReportFixes() {
    }

    static Optional<Fix> of(EditorDocument document, LocalIssues.Located located, String nodeId) {
        Optional<JsonObject> file = document.file(located.path());
        if (file.isEmpty() || located.pointer().isEmpty()) {
            return Optional.empty();
        }
        return outOfRange(file.get(), located).or(() -> unknownClass(document, file.get(), located, nodeId));
    }

    private static Optional<Fix> outOfRange(JsonObject file, LocalIssues.Located located) {
        Optional<Field> field = fieldAt(file, located.pointer()).filter(Field::isNumeric);
        Optional<JsonElement> value = JsonPointer.get(file, located.pointer())
                .filter(element -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber());
        if (field.isEmpty() || value.isEmpty() || field.get().accepts(value.get().getAsDouble())) {
            return Optional.empty();
        }
        double clamped = Math.max(field.get().min(), Math.min(field.get().max(), value.get().getAsDouble()));
        if (!field.get().accepts(clamped)) {
            return Optional.empty();
        }
        JsonPrimitive fixed = field.get().kind() == EffectSchema.Kind.INTEGER ? new JsonPrimitive(Math.round(clamped)) : new JsonPrimitive(clamped);
        return Optional.of(new Fix(EditorGui.text("fix.limit"), new EditorOperation.SetField(located.path(), located.pointer(), fixed)));
    }

    private static Optional<Fix> unknownClass(EditorDocument document, JsonObject file, LocalIssues.Located located, String nodeId) {
        if (nodeId == null || !located.pointer().matches("/nodes/\\d+/class")) {
            return Optional.empty();
        }
        Optional<String> classId = JsonPointer.string(file, located.pointer());
        boolean known = classId.isEmpty() || HandTreeOperations.tree(document).map(HandTree::classes).orElse(List.of()).stream()
                .anyMatch(handClass -> handClass.id().equals(classId.get()));
        return known ? Optional.empty()
                : Optional.of(new Fix(EditorGui.text("fix.no_class"), new EditorOperation.SetNodeClass(nodeId, Optional.empty())));
    }

    private static Optional<Field> fieldAt(JsonObject file, String pointer) {
        int cut = pointer.lastIndexOf('/');
        String name = pointer.substring(cut + 1);
        String parent = pointer.substring(0, cut);
        String type = JsonPointer.string(file, parent + "/type").orElse("");
        List<Field> fields;
        if (parent.matches("/nodes/\\d+")) {
            fields = EntrySchema.NODE.fields();
        } else if (parent.matches(".*/effects/\\d+")) {
            fields = schema(EffectSchema.EFFECTS, type);
        } else if (parent.endsWith("/action")) {
            fields = schema(EffectSchema.ACTIONS, type);
        } else if (parent.endsWith("/condition")) {
            fields = schema(EffectSchema.CONDITIONS, type);
        } else {
            fields = List.of();
        }
        return fields.stream().filter(field -> field.name().equals(name)).findFirst();
    }

    private static List<Field> schema(Map<String, List<Field>> types, String type) {
        return types.getOrDefault(type, List.of());
    }
}
