package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.handtree.HandTree;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class GroupActions {
    public static final List<Double> SIZES = List.of(0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 2.25, 2.5, 2.75, 3.0);

    private GroupActions() {
    }

    public static EditorOperation.Batch linkAllTo(String target, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            if (!id.equals(target)) {
                steps.add(new EditorOperation.AddLink(new HandTree.HandLink(id, target, "path", List.of(), false)));
            }
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch linkToAll(String source, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            if (!id.equals(source)) {
                steps.add(new EditorOperation.AddLink(new HandTree.HandLink(source, id, "path", List.of(), false)));
            }
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch unlinkFrom(String target, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            if (!id.equals(target)) {
                steps.add(new EditorOperation.RemoveLink(id, target));
            }
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch addEffectToAll(JsonObject effect, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.AppendNodeEffect(id, effect.deepCopy()));
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch setSizeOfAll(double size, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        JsonPrimitive value = size == 1.0 ? null : new JsonPrimitive(size);
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.SetNodeField(id, "size", value));
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch setShapeOfAll(String shape, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        JsonPrimitive value = (shape == null || shape.isEmpty()) ? null : new JsonPrimitive(shape);
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.SetNodeField(id, "shape", value));
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch setColorOfAll(Optional<Integer> color, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        JsonPrimitive value = color.map(JsonPrimitive::new).orElse(null);
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.SetNodeField(id, "color", value));
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch setClassOfAll(Optional<String> classId, Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.SetNodeClass(id, classId));
        }
        return new EditorOperation.Batch(steps);
    }

    public static EditorOperation.Batch makeExclusive(Set<String> ids) {
        String group = "group_" + UUID.randomUUID().toString().substring(0, 8);
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.SetNodeField(id, "exclusive_with", new JsonPrimitive(group)));
        }
        return new EditorOperation.Batch(steps);
    }

    public static List<String> partnersOf(HandTree tree, String id) {
        Optional<String> group = tree.nodes().stream().filter(node -> node.id().equals(id)).findFirst().flatMap(HandTree.HandNode::exclusiveWith);
        return tree.nodes().stream()
                .filter(node -> group.isPresent() && node.exclusiveWith().equals(group) && node.mirrorOf().isEmpty())
                .map(HandTree.HandNode::id).filter(other -> !other.equals(id)).toList();
    }

    public static EditorOperation.Batch joinExclusive(HandTree tree, String id, String partner) {
        Set<String> members = new TreeSet<>(List.of(id, partner));
        members.addAll(partnersOf(tree, id));
        members.addAll(partnersOf(tree, partner));
        return makeExclusive(members);
    }

    public static EditorOperation.Batch leaveExclusive(HandTree tree, String id) {
        Set<String> leaving = new TreeSet<>(List.of(id));
        List<String> partners = partnersOf(tree, id);
        if (partners.size() == 1) {
            leaving.addAll(partners);
        }
        return new EditorOperation.Batch(leaving.stream()
                .<EditorOperation>map(member -> new EditorOperation.SetNodeField(member, "exclusive_with", null)).toList());
    }

    public static EditorOperation.Batch deleteAll(Set<String> ids) {
        List<EditorOperation> steps = new ArrayList<>();
        for (String id : sorted(ids)) {
            steps.add(new EditorOperation.RemoveNode(id));
        }
        return new EditorOperation.Batch(steps);
    }

    private static List<String> sorted(Set<String> ids) {
        return ids == null ? List.of() : List.copyOf(new TreeSet<>(ids));
    }
}
