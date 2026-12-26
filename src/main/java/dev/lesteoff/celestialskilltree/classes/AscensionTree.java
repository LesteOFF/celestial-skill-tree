package dev.lesteoff.celestialskilltree.classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.graph.ExclusiveGroup;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record AscensionTree(SkillGraphSnapshot graph, Map<String, String> classUnlocks) {
    private static final String ID_PREFIX = "celestialskilltree:ascension/";
    private static final String ROOT_KEY = "root";
    public static final String ROOT = ID_PREFIX + ROOT_KEY;
    public static final String FOLDER = "ascension_tree";
    private static final String TREE_ID = "celestialskilltree:ascension";
    private static final String SECTOR = "celestialskilltree:ascension";
    private static final String SOURCE = FOLDER + "/main";
    private static final String DEFAULT_ICON = "celestialskilltree:textures/skill_icons/ghost.png";
    private static final Map<NodeType, String> FRAMES = Map.of(NodeType.ROOT, "class", NodeType.MINOR, "lesser",
            NodeType.NOTABLE, "notable", NodeType.KEYSTONE, "keystone");

    public Optional<String> classUnlockedBy(String nodeId) {
        return Optional.ofNullable(classUnlocks.get(nodeId));
    }

    public Optional<String> nodeUnlocking(String classId) {
        return classUnlocks.entrySet().stream().filter(entry -> entry.getValue().equals(classId)).map(Map.Entry::getKey).findFirst();
    }

    public Set<String> held(ClassProgress progress) {
        Set<String> held = new HashSet<>(graph.roots());
        classUnlocks.forEach((nodeId, classId) -> {
            if (progress.isUnlocked(classId)) {
                held.add(nodeId);
            }
        });
        return held;
    }

    public boolean reachable(String nodeId, Set<String> held) {
        return graph.accessFrom(nodeId).stream().anyMatch(held::contains);
    }

    public static Optional<AscensionTree> parse(JsonElement element, ValidationReport report) {
        if (!element.isJsonObject()) {
            report.error(SOURCE, "", "the ascension tree must be a JSON object");
            return Optional.empty();
        }
        int errorsBefore = report.errors().size();
        try {
            JsonFields file = new JsonFields(element.getAsJsonObject(), SOURCE, "", report);
            List<SkillNodeDefinition> nodes = new ArrayList<>();
            List<SkillConnection> connections = new ArrayList<>();
            Map<String, String> classUnlocks = new HashMap<>();
            file.object(ROOT_KEY).ifPresent(root -> nodes.add(node(ROOT, root, NodeType.ROOT)));
            JsonObject others = file.object("nodes").map(JsonFields::json).orElseGet(JsonObject::new);
            for (String key : others.keySet()) {
                String id = ID_PREFIX + key;
                JsonFields fields = file.child(others.getAsJsonObject(key), "nodes." + key + ".");
                nodes.add(node(id, fields, NodeType.valueOf(fields.rawText("type", "notable").toUpperCase(Locale.ROOT))));
                fields.optionalRawText("unlocks_class").ifPresent(classId -> classUnlocks.put(id, classId));
                links(fields).stream().map(link -> ID_PREFIX + link).forEach(other -> connections.add(new SkillConnection(GraphParser.derivedId(other, id), other, id, false,
                        "path", List.of(), false, Optional.empty())));
            }
            Set<String> ids = new HashSet<>();
            nodes.forEach(node -> ids.add(node.id()));
            if (!ids.contains(ROOT)) {
                report.error(SOURCE, ROOT_KEY, "the ascension tree needs a root");
            }
            connections.stream().filter(link -> !ids.contains(link.a()))
                    .forEach(link -> report.error(SOURCE, "nodes." + link.b() + ".links", "unknown node '" + link.a() + "'"));
            if (report.errors().size() > errorsBefore) {
                return Optional.empty();
            }
            SkillGraphSnapshot graph = new SkillGraphSnapshot(TREE_ID, nodes, connections,
                    List.of(new Sector(SECTOR, ROOT, "gui.celestialskilltree.ascension")), List.<ExclusiveGroup>of());
            return Optional.of(new AscensionTree(graph, Map.copyOf(classUnlocks)));
        } catch (RuntimeException unreadable) {
            report.error(SOURCE, "", "unreadable ascension tree: " + unreadable.getMessage());
            return Optional.empty();
        }
    }

    private static SkillNodeDefinition node(String id, JsonFields fields, NodeType type) {
        return new SkillNodeDefinition(id, TREE_ID, SECTOR, type, new Vec2(fields.number("x"), fields.number("y")),
                fields.rawText("name", ""), fields.rawText("description", ""), fields.rawText("icon", DEFAULT_ICON), FRAMES.get(type),
                fields.integer("cost", 0), SkillNodeDefinition.SINGLE_RANK, Requirements.NONE, List.of(), Set.of(), "",
                Optional.empty(), NodeTraits.NONE);
    }

    private static List<String> links(JsonFields fields) {
        List<String> links = new ArrayList<>();
        if (fields.has("links")) {
            fields.array("links").ifPresent(array -> array.forEach(link -> links.add(link.getAsString())));
        }
        return links;
    }
}
