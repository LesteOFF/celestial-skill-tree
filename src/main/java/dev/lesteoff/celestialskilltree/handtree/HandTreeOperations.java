package dev.lesteoff.celestialskilltree.handtree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public final class HandTreeOperations {
    public record Location(String path, int index) {
    }

    private HandTreeOperations() {
    }

    public static Optional<HandTree> tree(EditorDocument document) {
        return Optional.ofNullable(document).flatMap(EditorDocument::tree);
    }

    public static Map<String, Location> nodeLocations(Map<String, JsonObject> files) {
        Map<String, Location> locations = new HashMap<>();
        for (String path : classPaths(files)) {
            JsonArray nodes = arrayOrNull(files.get(path), "nodes");
            for (int index = 0; nodes != null && index < nodes.size(); index++) {
                if (nodes.get(index).isJsonObject()) {
                    String id = text(nodes.get(index).getAsJsonObject(), "id");
                    if (id != null) {
                        locations.putIfAbsent(id, new Location(path, index));
                    }
                }
            }
        }
        return locations;
    }

    public static Optional<HandTree> tree(EditorDocument document, ValidationReport report) {
        if (document == null) {
            return Optional.empty();
        }
        return HandTreeJson.parse(document.files(), report);
    }

    public static String nextId(HandTree tree, String base) {
        Set<String> used = new HashSet<>();
        if (tree != null) {
            for (HandTree.HandNode node : tree.nodes()) {
                used.add(node.id());
            }
        }
        return nextId(used, base);
    }

    public static String nextId(Set<String> used, String base) {
        if (used == null || !used.contains(base)) {
            return base;
        }
        int suffix = 2;
        while (used.contains(base + "_" + suffix)) {
            suffix++;
        }
        return base + "_" + suffix;
    }

    public static Optional<Location> locateNode(Map<String, JsonObject> files, String nodeId) {
        if (files == null || nodeId == null) {
            return Optional.empty();
        }
        for (String path : classPaths(files)) {
            int index = indexOfId(arrayOrNull(files.get(path), "nodes"), nodeId);
            if (index >= 0) {
                return Optional.of(new Location(path, index));
            }
        }
        return Optional.empty();
    }

    public static Optional<Location> locateClass(Map<String, JsonObject> files, String classId) {
        if (files == null || classId == null) {
            return Optional.empty();
        }
        int index = indexOfId(arrayOrNull(files.get(HandTreeJson.TREE_FILE), "classes"), classId);
        return index >= 0 ? Optional.of(new Location(HandTreeJson.TREE_FILE, index)) : Optional.empty();
    }

    public static Optional<Integer> locateImageIndex(Map<String, JsonObject> files, String id) {
        if (files == null || id == null) {
            return Optional.empty();
        }
        int index = indexOfId(arrayOrNull(files.get(HandTreeJson.TREE_FILE), "images"), id);
        return index >= 0 ? Optional.of(index) : Optional.empty();
    }

    public static void addNode(Map<String, JsonObject> files, HandTree.HandNode node) {
        if (files == null || node == null) {
            return;
        }
        Optional<Location> existing = locateNode(files, node.id());
        String target = node.classId().map(HandTreeJson::classFile).orElse(HandTreeJson.NO_CLASS_FILE);
        JsonObject serialized = HandTreeJson.serializeNode(node);
        if (existing.isPresent() && existing.get().path().equals(target)) {
            array(files.get(target), "nodes").set(existing.get().index(), serialized);
            return;
        }
        existing.ifPresent(location -> array(files.get(location.path()), "nodes").remove(location.index()));
        array(files.computeIfAbsent(target, key -> HandTreeJson.emptyClassFile()), "nodes").add(serialized);
        relocateLinksTouching(files, node.id());
        pruneEmptyNoClassFile(files);
    }

    public static void removeNode(Map<String, JsonObject> files, String id) {
        if (files == null || id == null) {
            return;
        }
        locateNode(files, id).ifPresent(location -> array(files.get(location.path()), "nodes").remove(location.index()));
        for (String path : classPaths(files)) {
            JsonArray links = arrayOrNull(files.get(path), "links");
            if (links == null) {
                continue;
            }
            for (int i = links.size() - 1; i >= 0; i--) {
                JsonElement item = links.get(i);
                if (item.isJsonObject() && (id.equals(text(item.getAsJsonObject(), "a")) || id.equals(text(item.getAsJsonObject(), "b")))) {
                    links.remove(i);
                }
            }
        }
        JsonObject tree = files.get(HandTreeJson.TREE_FILE);
        if (tree != null && id.equals(text(tree, "start_view"))) {
            tree.remove("start_view");
        }
        removeRequirementsOn(files, id);
        mirrorsOf(files, id).forEach(mirror -> removeNode(files, mirror));
        pruneEmptyNoClassFile(files);
    }

    private static List<String> mirrorsOf(Map<String, JsonObject> files, String id) {
        return nodeObjects(files).stream().filter(node -> id.equals(text(node, "mirror_of")))
                .map(node -> text(node, "id")).filter(Objects::nonNull).toList();
    }

    private static void removeRequirementsOn(Map<String, JsonObject> files, String id) {
        for (JsonObject node : nodeObjects(files)) {
            if (!node.has("requires") || !node.get("requires").isJsonObject()) {
                continue;
            }
            JsonObject requires = node.getAsJsonObject("requires");
            for (String rule : HandTree.REQUIRED_SKILL_RULES) {
                JsonArray required = arrayOrNull(requires, rule);
                if (required != null && required.remove(new JsonPrimitive(id)) && required.isEmpty()) {
                    requires.remove(rule);
                }
            }
            if (requires.isEmpty()) {
                node.remove("requires");
            }
        }
    }

    private static List<JsonObject> nodeObjects(Map<String, JsonObject> files) {
        List<JsonObject> found = new ArrayList<>();
        for (String path : classPaths(files)) {
            JsonArray nodes = arrayOrNull(files.get(path), "nodes");
            if (nodes != null) {
                nodes.asList().stream().filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject).forEach(found::add);
            }
        }
        return found;
    }

    public static void moveNodes(Map<String, JsonObject> files, Set<String> ids, Vec2 by) {
        ids.forEach(id -> nodeObject(files, id).ifPresent(node -> movePoint(arrayOrNull(node, "position"), by)));
        for (String path : classPaths(files)) {
            JsonArray links = arrayOrNull(files.get(path), "links");
            if (links == null) {
                continue;
            }
            links.asList().stream().filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject)
                    .filter(link -> joins(link, ids)).map(link -> arrayOrNull(link, "curve")).filter(Objects::nonNull)
                    .forEach(curve -> curve.asList().stream().filter(JsonElement::isJsonArray)
                            .forEach(point -> movePoint(point.getAsJsonArray(), by)));
        }
    }

    private static boolean joins(JsonObject link, Set<String> ids) {
        String a = text(link, "a");
        String b = text(link, "b");
        return a != null && b != null && ids.contains(a) && ids.contains(b);
    }

    private static void movePoint(JsonArray point, Vec2 by) {
        if (point == null || point.size() != 2 || !isNumber(point.get(0)) || !isNumber(point.get(1))) {
            return;
        }
        point.set(0, new JsonPrimitive(point.get(0).getAsDouble() + by.x()));
        point.set(1, new JsonPrimitive(point.get(1).getAsDouble() + by.y()));
    }

    private static boolean isNumber(JsonElement element) {
        return element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
    }

    public static void setNodeField(Map<String, JsonObject> files, String id, String field, JsonElement value) {
        if (files == null || id == null || field == null) {
            return;
        }
        nodeObject(files, id).ifPresent(node -> setOrRemoveField(node, field, value));
    }

    public static void appendNodeEffect(Map<String, JsonObject> files, String id, JsonObject effect) {
        if (files == null || id == null || effect == null) {
            return;
        }
        nodeObject(files, id).ifPresent(node -> array(node, "effects").add(effect.deepCopy()));
    }

    public static void moveNodeEffect(Map<String, JsonObject> files, String id, int index, int delta) {
        if (files == null || id == null || delta == 0) {
            return;
        }
        nodeObject(files, id).ifPresent(node -> {
            JsonArray effects = arrayOrNull(node, "effects");
            if (effects == null || index < 0 || index >= effects.size()) {
                return;
            }
            int target = Math.max(0, Math.min(effects.size() - 1, index + delta));
            if (target == index) {
                return;
            }
            List<JsonElement> items = new ArrayList<>(effects.size());
            effects.forEach(items::add);
            JsonElement moved = items.remove(index);
            items.add(target, moved);
            JsonArray reordered = new JsonArray();
            items.forEach(reordered::add);
            node.add("effects", reordered);
        });
    }

    public static void setNodeClass(Map<String, JsonObject> files, String id, Optional<String> classId) {
        if (files == null || id == null) {
            return;
        }
        Optional<Location> existing = locateNode(files, id);
        if (existing.isEmpty()) {
            return;
        }
        Location location = existing.get();
        JsonArray oldNodes = array(files.get(location.path()), "nodes");
        JsonObject nodeJson = oldNodes.remove(location.index()).getAsJsonObject();
        if (classId != null && classId.isPresent()) {
            nodeJson.addProperty("class", classId.get());
        } else {
            nodeJson.remove("class");
        }
        String target = classId != null ? classId.map(HandTreeJson::classFile).orElse(HandTreeJson.NO_CLASS_FILE) : HandTreeJson.NO_CLASS_FILE;
        array(files.computeIfAbsent(target, key -> HandTreeJson.emptyClassFile()), "nodes").add(nodeJson);
        relocateLinksTouching(files, id);
        pruneEmptyNoClassFile(files);
    }

    public static void addLink(Map<String, JsonObject> files, HandTree.HandLink link) {
        if (files == null || link == null || linkObject(files, link.a(), link.b()).isPresent()) {
            return;
        }
        String target = linkTargetFile(files, link.a(), link.b());
        array(files.computeIfAbsent(target, key -> HandTreeJson.emptyClassFile()), "links").add(HandTreeJson.serializeLink(link));
        pruneEmptyNoClassFile(files);
    }

    public static void removeLink(Map<String, JsonObject> files, String a, String b) {
        if (files == null || a == null || b == null) {
            return;
        }
        removeLinkEntries(files, a, b);
        pruneEmptyNoClassFile(files);
    }

    public static void setLinkField(Map<String, JsonObject> files, String a, String b, String field, JsonElement value) {
        if (files == null || a == null || b == null || field == null) {
            return;
        }
        linkObject(files, a, b).ifPresent(link -> setOrRemoveField(link, field, value));
    }

    public static void addClass(Map<String, JsonObject> files, HandTree.HandClass handClass) {
        if (files == null || handClass == null) {
            return;
        }
        JsonObject tree = treeObject(files);
        JsonArray classes = array(tree, "classes");
        JsonObject serialized = HandTreeJson.serializeClass(handClass);
        int index = indexOfId(classes, handClass.id());
        if (index >= 0) {
            classes.set(index, serialized);
        } else {
            classes.add(serialized);
        }
        files.computeIfAbsent(HandTreeJson.classFile(handClass.id()), key -> HandTreeJson.emptyClassFile());
    }

    public static void setClassField(Map<String, JsonObject> files, String id, String field, JsonElement value) {
        if (files == null || id == null || field == null) {
            return;
        }
        locateClass(files, id).ifPresent(location -> {
            JsonObject entry = array(files.get(location.path()), "classes").get(location.index()).getAsJsonObject();
            setOrRemoveField(entry, field, value);
        });
    }

    public static void reorderClass(Map<String, JsonObject> files, String id, int delta) {
        if (files == null || id == null || delta == 0) {
            return;
        }
        JsonObject tree = files.get(HandTreeJson.TREE_FILE);
        JsonArray classes = arrayOrNull(tree, "classes");
        if (classes == null || classes.size() < 2) {
            return;
        }
        int index = indexOfId(classes, id);
        if (index < 0) {
            return;
        }
        int target = Math.max(0, Math.min(classes.size() - 1, index + delta));
        if (target == index) {
            return;
        }
        List<JsonElement> items = new ArrayList<>(classes.size());
        classes.forEach(items::add);
        JsonElement moved = items.remove(index);
        items.add(target, moved);
        JsonArray reordered = new JsonArray();
        items.forEach(reordered::add);
        tree.add("classes", reordered);
    }

    public static void removeClass(Map<String, JsonObject> files, String id, Optional<String> moveNodesTo) {
        if (files == null || id == null) {
            return;
        }
        Optional<String> destination = moveNodesTo == null ? Optional.empty() : moveNodesTo.filter(target -> !target.equals(id));
        String oldFilePath = HandTreeJson.classFile(id);
        Set<String> nodeIds = new LinkedHashSet<>();
        JsonObject oldFile = files.get(oldFilePath);
        collectNodeIds(arrayOrNull(oldFile, "nodes"), nodeIds, null);
        for (String path : classPaths(files)) {
            collectNodeIds(arrayOrNull(files.get(path), "nodes"), nodeIds, id);
        }
        for (String nodeId : nodeIds) {
            setNodeClass(files, nodeId, destination);
        }
        JsonObject remainingOld = files.get(oldFilePath);
        JsonArray remainingLinks = arrayOrNull(remainingOld, "links");
        if (remainingLinks != null) {
            for (int i = remainingLinks.size() - 1; i >= 0; i--) {
                JsonElement item = remainingLinks.remove(i);
                if (!item.isJsonObject()) {
                    continue;
                }
                JsonObject link = item.getAsJsonObject();
                String a = text(link, "a");
                String b = text(link, "b");
                if (a != null && b != null && locateNode(files, a).isPresent() && locateNode(files, b).isPresent()) {
                    String target = linkTargetFile(files, a, b);
                    if (!target.equals(oldFilePath)) {
                        array(files.computeIfAbsent(target, key -> HandTreeJson.emptyClassFile()), "links").add(link);
                    }
                }
            }
        }
        locateClass(files, id).ifPresent(location -> array(files.get(location.path()), "classes").remove(location.index()));
        files.remove(oldFilePath);
        pruneEmptyNoClassFile(files);
    }

    public static void setStartView(Map<String, JsonObject> files, Optional<String> nodeId) {
        if (files == null) {
            return;
        }
        JsonObject tree = files.get(HandTreeJson.TREE_FILE);
        if (tree == null) {
            if (nodeId == null || nodeId.isEmpty() || nodeId.get().isEmpty()) {
                return;
            }
            tree = treeObject(files);
        }
        if (nodeId != null && nodeId.isPresent() && !nodeId.get().isEmpty()) {
            tree.addProperty("start_view", nodeId.get());
        } else {
            tree.remove("start_view");
        }
    }

    public static void addImage(Map<String, JsonObject> files, HandTree.HandImage image) {
        if (files == null || image == null) {
            return;
        }
        JsonObject tree = treeObject(files);
        JsonArray images = array(tree, "images");
        JsonObject serialized = HandTreeJson.serializeImage(image);
        int index = indexOfId(images, image.id());
        if (index >= 0) {
            images.set(index, serialized);
        } else {
            images.add(serialized);
        }
    }

    public static void setImageField(Map<String, JsonObject> files, String id, String field, JsonElement value) {
        if (files == null || id == null || field == null) {
            return;
        }
        JsonArray images = arrayOrNull(files.get(HandTreeJson.TREE_FILE), "images");
        int index = indexOfId(images, id);
        if (index >= 0) {
            setOrRemoveField(images.get(index).getAsJsonObject(), field, value);
        }
    }

    public static void removeImage(Map<String, JsonObject> files, String id) {
        if (files == null || id == null) {
            return;
        }
        JsonObject tree = files.get(HandTreeJson.TREE_FILE);
        JsonArray images = arrayOrNull(tree, "images");
        if (images == null) {
            return;
        }
        int index = indexOfId(images, id);
        if (index >= 0) {
            images.remove(index);
            if (images.isEmpty()) {
                tree.remove("images");
            }
        }
    }

    private static void collectNodeIds(JsonArray nodes, Set<String> out, String requiredClassId) {
        if (nodes == null) {
            return;
        }
        for (int i = 0; i < nodes.size(); i++) {
            JsonElement item = nodes.get(i);
            if (!item.isJsonObject()) {
                continue;
            }
            JsonObject node = item.getAsJsonObject();
            String nodeId = text(node, "id");
            if (nodeId == null) {
                continue;
            }
            if (requiredClassId == null || requiredClassId.equals(text(node, "class"))) {
                out.add(nodeId);
            }
        }
    }

    private static void relocateLinksTouching(Map<String, JsonObject> files, String nodeId) {
        List<JsonObject> toRelocate = new ArrayList<>();
        for (String path : classPaths(files)) {
            JsonArray links = arrayOrNull(files.get(path), "links");
            if (links == null) {
                continue;
            }
            for (int i = links.size() - 1; i >= 0; i--) {
                JsonElement item = links.get(i);
                if (!item.isJsonObject()) {
                    continue;
                }
                JsonObject link = item.getAsJsonObject();
                String a = text(link, "a");
                String b = text(link, "b");
                if (nodeId.equals(a) || nodeId.equals(b)) {
                    String expected = linkTargetFile(files, a, b);
                    if (!expected.equals(path)) {
                        links.remove(i);
                        toRelocate.add(link);
                    }
                }
            }
        }
        for (JsonObject link : toRelocate) {
            String target = linkTargetFile(files, text(link, "a"), text(link, "b"));
            array(files.computeIfAbsent(target, key -> HandTreeJson.emptyClassFile()), "links").add(link);
        }
    }

    private static String linkTargetFile(Map<String, JsonObject> files, String a, String b) {
        if (a == null && b == null) {
            return HandTreeJson.NO_CLASS_FILE;
        }
        if (a == null) {
            return locateNode(files, b).map(Location::path).orElse(HandTreeJson.NO_CLASS_FILE);
        }
        if (b == null) {
            return locateNode(files, a).map(Location::path).orElse(HandTreeJson.NO_CLASS_FILE);
        }
        String fileA = locateNode(files, a).map(Location::path).orElse(HandTreeJson.NO_CLASS_FILE);
        String fileB = locateNode(files, b).map(Location::path).orElse(HandTreeJson.NO_CLASS_FILE);
        if (fileA.equals(fileB)) {
            return fileA;
        }
        return a.compareTo(b) <= 0 ? fileA : fileB;
    }

    private static void removeLinkEntries(Map<String, JsonObject> files, String a, String b) {
        for (String path : classPaths(files)) {
            JsonArray links = arrayOrNull(files.get(path), "links");
            if (links == null) {
                continue;
            }
            for (int i = links.size() - 1; i >= 0; i--) {
                JsonElement item = links.get(i);
                if (item.isJsonObject() && linkMatches(item.getAsJsonObject(), a, b)) {
                    links.remove(i);
                }
            }
        }
    }

    private static Optional<JsonObject> nodeObject(Map<String, JsonObject> files, String id) {
        return locateNode(files, id).map(location -> array(files.get(location.path()), "nodes").get(location.index()).getAsJsonObject());
    }

    private static Optional<JsonObject> linkObject(Map<String, JsonObject> files, String a, String b) {
        for (String path : classPaths(files)) {
            JsonArray links = arrayOrNull(files.get(path), "links");
            if (links == null) {
                continue;
            }
            for (int i = 0; i < links.size(); i++) {
                JsonElement item = links.get(i);
                if (item.isJsonObject() && linkMatches(item.getAsJsonObject(), a, b)) {
                    return Optional.of(item.getAsJsonObject());
                }
            }
        }
        return Optional.empty();
    }

    private static boolean linkMatches(JsonObject link, String a, String b) {
        String first = text(link, "a");
        String second = text(link, "b");
        return (a.equals(first) && b.equals(second)) || (a.equals(second) && b.equals(first));
    }

    private static void pruneEmptyNoClassFile(Map<String, JsonObject> files) {
        JsonObject none = files.get(HandTreeJson.NO_CLASS_FILE);
        if (none == null) {
            return;
        }
        JsonArray nodes = arrayOrNull(none, "nodes");
        JsonArray links = arrayOrNull(none, "links");
        boolean emptyNodes = nodes == null || nodes.isEmpty();
        boolean emptyLinks = links == null || links.isEmpty();
        if (emptyNodes && emptyLinks) {
            files.remove(HandTreeJson.NO_CLASS_FILE);
        }
    }

    private static List<String> classPaths(Map<String, JsonObject> files) {
        List<String> paths = new ArrayList<>();
        for (String path : new TreeSet<>(files.keySet())) {
            if (path.startsWith(HandTreeJson.CLASSES_DIR)) {
                paths.add(path);
            }
        }
        return paths;
    }

    private static JsonObject treeObject(Map<String, JsonObject> files) {
        return files.computeIfAbsent(HandTreeJson.TREE_FILE, key -> {
            JsonObject tree = new JsonObject();
            tree.addProperty("version", HandTree.VERSION);
            tree.add("classes", new JsonArray());
            return tree;
        });
    }

    private static void setOrRemoveField(JsonObject target, String field, JsonElement value) {
        if (value == null || value.isJsonNull()) {
            target.remove(field);
        } else {
            target.add(field, value.deepCopy());
        }
    }

    private static int indexOfId(JsonArray array, String id) {
        if (array == null) {
            return -1;
        }
        for (int i = 0; i < array.size(); i++) {
            JsonElement item = array.get(i);
            if (item.isJsonObject() && id.equals(text(item.getAsJsonObject(), "id"))) {
                return i;
            }
        }
        return -1;
    }

    private static String text(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString()
                : null;
    }

    private static JsonArray array(JsonObject owner, String key) {
        if (!owner.has(key) || !owner.get(key).isJsonArray()) {
            owner.add(key, new JsonArray());
        }
        return owner.getAsJsonArray(key);
    }

    private static JsonArray arrayOrNull(JsonObject owner, String key) {
        if (owner == null || !owner.has(key) || !owner.get(key).isJsonArray()) {
            return null;
        }
        return owner.getAsJsonArray(key);
    }
}
