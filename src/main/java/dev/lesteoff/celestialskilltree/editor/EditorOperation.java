package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public sealed interface EditorOperation {
    void applyTo(Map<String, JsonObject> files);

    record SetField(String path, String pointer, JsonElement value) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            JsonPointer.set(files.computeIfAbsent(path, missing -> new JsonObject()), pointer, value);
        }
    }

    record ReplaceFile(String path, JsonObject json) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            files.put(path, json.deepCopy());
        }
    }

    record RemoveFile(String path) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            files.remove(path);
        }
    }

    record AddNode(HandTree.HandNode node) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.addNode(files, node);
        }
    }

    record RemoveNode(String id) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.removeNode(files, id);
        }
    }

    record MoveNodes(Set<String> ids, Vec2 by) implements EditorOperation {
        public MoveNodes {
            ids = Set.copyOf(ids);
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.moveNodes(files, ids, by);
        }
    }

    record SetNodeField(String id, String field, JsonElement value) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.setNodeField(files, id, field, value);
        }
    }

    record AppendNodeEffect(String id, JsonObject effect) implements EditorOperation {
        public AppendNodeEffect {
            effect = effect == null ? null : effect.deepCopy();
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.appendNodeEffect(files, id, effect);
        }
    }

    record MoveNodeEffect(String id, int index, int delta) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.moveNodeEffect(files, id, index, delta);
        }
    }

    record SetNodeClass(String id, Optional<String> classId) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.setNodeClass(files, id, classId);
        }
    }

    record AddLink(HandTree.HandLink link) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.addLink(files, link);
        }
    }

    record RemoveLink(String a, String b) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.removeLink(files, a, b);
        }
    }

    record SetLinkField(String a, String b, String field, JsonElement value) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.setLinkField(files, a, b, field, value);
        }
    }

    record AddClass(HandTree.HandClass handClass) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.addClass(files, handClass);
        }
    }

    record SetClassField(String id, String field, JsonElement value) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.setClassField(files, id, field, value);
        }
    }

    record ReorderClass(String id, int delta) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.reorderClass(files, id, delta);
        }
    }

    record RemoveClass(String id, Optional<String> moveNodesTo) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.removeClass(files, id, moveNodesTo);
        }
    }

    record SetStartView(Optional<String> nodeId) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.setStartView(files, nodeId);
        }
    }

    record AddImage(HandTree.HandImage image) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.addImage(files, image);
        }
    }

    record SetImageField(String id, String field, JsonElement value) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.setImageField(files, id, field, value);
        }
    }

    record RemoveImage(String id) implements EditorOperation {
        @Override
        public void applyTo(Map<String, JsonObject> files) {
            HandTreeOperations.removeImage(files, id);
        }
    }

    record Batch(List<EditorOperation> steps) implements EditorOperation {
        public Batch {
            steps = List.copyOf(steps);
        }

        @Override
        public void applyTo(Map<String, JsonObject> files) {
            for (EditorOperation step : steps) {
                step.applyTo(files);
            }
        }
    }
}
