package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class NodeClipboard {
    public static final String CLIPBOARD_PREFIX = "celestialskilltree:nodes:";
    private static final String MIRROR_SUFFIX = "_mirror";
    private static final String ROOT_KIND = "root";

    private final List<HandTree.HandNode> nodes = new ArrayList<>();
    private final List<HandTree.HandLink> links = new ArrayList<>();

    public void copy(HandTree tree, Set<String> ids) {
        clear();
        if (tree == null || ids == null || ids.isEmpty()) {
            return;
        }
        List<HandTree.HandNode> selected = tree.nodes().stream()
                .filter(node -> ids.contains(node.id()))
                .toList();
        if (selected.isEmpty()) {
            return;
        }
        double sumX = 0.0;
        double sumY = 0.0;
        for (HandTree.HandNode node : selected) {
            sumX += node.position().x();
            sumY += node.position().y();
        }
        double cx = sumX / selected.size();
        double cy = sumY / selected.size();
        Set<String> copiedIds = new HashSet<>();
        for (HandTree.HandNode node : selected) {
            copiedIds.add(node.id());
            nodes.add(withPosition(node, new Vec2(node.position().x() - cx, node.position().y() - cy)));
        }
        for (HandTree.HandLink link : tree.links()) {
            if (copiedIds.contains(link.a()) && copiedIds.contains(link.b())) {
                links.add(shiftLink(link, -cx, -cy));
            }
        }
    }

    public EditorOperation.Batch paste(HandTree tree, Vec2 at, boolean withLinks) {
        return paste(tree, at, withLinks, false);
    }

    public EditorOperation.Batch pasteAsMirrors(HandTree tree, Vec2 at) {
        return paste(tree, at, true, true);
    }

    private EditorOperation.Batch paste(HandTree tree, Vec2 at, boolean withLinks, boolean asMirrors) {
        if (isEmpty()) {
            return new EditorOperation.Batch(List.of());
        }
        Vec2 target = at == null ? new Vec2(0.0, 0.0) : at;
        Set<String> used = new HashSet<>();
        Set<String> validClasses = new HashSet<>();
        if (tree != null) {
            for (HandTree.HandNode node : tree.nodes()) {
                used.add(node.id());
            }
            for (HandTree.HandClass handClass : tree.classes()) {
                validClasses.add(handClass.id());
            }
        }
        Map<String, String> idMap = new HashMap<>();
        List<EditorOperation> steps = new ArrayList<>();
        Set<String> mirrorable = tree == null ? Set.of() : mirrorable(tree);
        Map<HandTree.HandNode, String> pastedIds = new LinkedHashMap<>();
        for (HandTree.HandNode copied : nodes) {
            String original = copied.mirrorOf().orElse(copied.id());
            if (asMirrors && !mirrorable.contains(original)) {
                continue;
            }
            String newId = HandTreeOperations.nextId(used, asMirrors ? original + MIRROR_SUFFIX : copied.id());
            used.add(newId);
            idMap.put(copied.id(), newId);
            pastedIds.put(copied, newId);
        }
        Map<String, String> groupMap = asMirrors ? Map.of() : newNamesOfCopiedGroups(tree);
        pastedIds.forEach((copied, newId) -> {
            Vec2 position = new Vec2(target.x() + copied.position().x(), target.y() + copied.position().y());
            Optional<String> classId = copied.classId().filter(validClasses::contains);
            HandTree.HandNode pasted = asMirrors ? copied.mirrored(newId, classId, position) : copied.placed(newId, classId, position).relinked(idMap, groupMap);
            steps.add(new EditorOperation.AddNode(pasted));
        });
        if (withLinks) {
            for (HandTree.HandLink link : links) {
                String newA = idMap.get(link.a());
                String newB = idMap.get(link.b());
                if (newA != null && newB != null) {
                    steps.add(new EditorOperation.AddLink(new HandTree.HandLink(
                            newA,
                            newB,
                            link.style(),
                            shiftCurve(link.curve(), target.x(), target.y()),
                            link.hidden()
                    )));
                }
            }
        }
        return new EditorOperation.Batch(steps);
    }

    private Map<String, String> newNamesOfCopiedGroups(HandTree tree) {
        Set<String> used = new HashSet<>();
        if (tree != null) {
            tree.nodes().forEach(node -> node.exclusiveWith().ifPresent(used::add));
        }
        Set<String> seen = new HashSet<>();
        Map<String, String> names = new HashMap<>();
        for (HandTree.HandNode node : nodes) {
            node.exclusiveWith().filter(group -> !seen.add(group) && !names.containsKey(group)).ifPresent(group -> {
                String name = HandTreeOperations.nextId(used, group);
                used.add(name);
                names.put(group, name);
            });
        }
        return names;
    }

    public boolean isEmpty() {
        return nodes.isEmpty();
    }

    public void clear() {
        nodes.clear();
        links.clear();
    }

    public int size() {
        return nodes.size();
    }

    public String toClipboardString() {
        return CLIPBOARD_PREFIX + HandTreeJson.fragmentJson(new HandTreeJson.Fragment(nodes, links));
    }

    public boolean loadFromClipboardString(String raw) {
        if (raw == null || !raw.startsWith(CLIPBOARD_PREFIX)) {
            return false;
        }
        try {
            JsonElement parsed = JsonParser.parseString(raw.substring(CLIPBOARD_PREFIX.length()));
            if (!parsed.isJsonObject()) {
                return false;
            }
            Optional<HandTreeJson.Fragment> fragment = HandTreeJson.parseFragment(parsed.getAsJsonObject());
            if (fragment.isEmpty()) {
                return false;
            }
            clear();
            nodes.addAll(fragment.get().nodes());
            links.addAll(fragment.get().links());
            return true;
        } catch (RuntimeException invalid) {
            return false;
        }
    }

    private static Set<String> mirrorable(HandTree tree) {
        Set<String> ids = new HashSet<>();
        tree.nodes().stream()
                .filter(node -> node.mirrorOf().isEmpty() && !node.kind().equals(ROOT_KIND))
                .forEach(node -> ids.add(node.id()));
        return ids;
    }

    private static HandTree.HandNode withPosition(HandTree.HandNode node, Vec2 position) {
        return node.placed(node.id(), node.classId(), position);
    }

    private static HandTree.HandLink shiftLink(HandTree.HandLink link, double dx, double dy) {
        return new HandTree.HandLink(link.a(), link.b(), link.style(), shiftCurve(link.curve(), dx, dy), link.hidden());
    }

    private static List<Vec2> shiftCurve(List<Vec2> curve, double dx, double dy) {
        if (curve.isEmpty()) {
            return List.of();
        }
        List<Vec2> shifted = new ArrayList<>(curve.size());
        for (Vec2 point : curve) {
            shifted.add(new Vec2(point.x() + dx, point.y() + dy));
        }
        return shifted;
    }
}
