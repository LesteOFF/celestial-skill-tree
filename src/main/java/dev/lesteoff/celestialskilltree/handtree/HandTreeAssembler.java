package dev.lesteoff.celestialskilltree.handtree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.ExclusiveGroup;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.GraphValidator;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public final class HandTreeAssembler {
    public static final String NO_CLASS = "celestialskilltree:none";
    private static final String EXCLUSIVE_PAIR_NAME = "gui.celestialskilltree.exclusive_pair";
    private static final int ONE_ACTIVE = 1;
    private static final Map<NodeType, String> FRAMES = Map.of(
            NodeType.ROOT, "class",
            NodeType.MINOR, "lesser",
            NodeType.NOTABLE, "notable",
            NodeType.KEYSTONE, "keystone",
            NodeType.LEGENDARY, "keystone",
            NodeType.STAR, "star",
            NodeType.PORTAL, "gateway",
            NodeType.MAJOR, "major"
    );

    private HandTreeAssembler() {
    }

    public static Optional<SkillGraphSnapshot> assemble(HandTree tree, KnownIds known, ValidationReport report) {
        String treeSource = "skill_trees/" + SkillTreeManager.TREE_ID;
        Map<String, HandTree.HandClass> classesById = new LinkedHashMap<>();
        for (HandTree.HandClass handClass : tree.classes()) {
            if (classesById.put(handClass.id(), handClass) != null) {
                report.error(treeSource, "classes", "duplicate class '" + handClass.id() + "'");
            }
        }

        Map<String, SkillNodeDefinition> nodesById = new LinkedHashMap<>();
        Map<String, HandTree.HandNode> handNodesById = new LinkedHashMap<>();
        Set<String> seenNodeIds = new HashSet<>();
        Map<String, String> classRoots = new HashMap<>();
        List<String> allRoots = new ArrayList<>();
        Map<String, List<String>> exclusiveGroups = new LinkedHashMap<>();
        EffectParser effectParser = EffectParser.keepingEntries(known);

        for (HandTree.HandNode node : tree.nodes()) {
            String source = "skill_nodes/" + node.id();
            if (node.id() == null || !Ids.isValid(node.id())) {
                report.error(source, "id", "invalid node id '" + node.id() + "'");
                continue;
            }
            if (!seenNodeIds.add(node.id())) {
                report.error(source, "id", "duplicate node id");
                continue;
            }
            NodeType type = parseType(node.kind(), source, report);
            if (node.classId().isPresent() && !classesById.containsKey(node.classId().get())) {
                report.error(source, "class", "unknown class '" + node.classId().get() + "'");
            }

            if (!(node.size() > 0 && Double.isFinite(node.size()))) {
                report.error(source, "size", "size must be positive");
            }
            if (node.shape().isPresent() && !HandTreeJson.isShape(node.shape().get())) {
                report.error(source, "shape", "unknown shape '" + node.shape().get() + "'");
            }

            String sector = node.classId().orElse(NO_CLASS);
            JsonObject effectsWrapper = new JsonObject();
            effectsWrapper.add("effects", node.effects());
            JsonFields effectFields = new JsonFields(effectsWrapper, source, "", report);
            List<SkillEffect> effects = effectParser.parseAll(effectFields);
            effectFields.warnUnknown();
            NodeTraits traits = new NodeTraits(node.neighbourMultiplier(), node.hiddenUntil(), node.toggleable());
            Requirements requirements = parseRequirements(node, source, report);
            node.exclusiveWith().filter(unused -> node.mirrorOf().isEmpty()).ifPresent(groupId ->
                    exclusiveGroups.computeIfAbsent(groupId, unused -> new ArrayList<>()).add(node.id()));

            if (type == null) {
                continue;
            }
            if (type == NodeType.ROOT && node.mirrorOf().isEmpty()) {
                allRoots.add(node.id());
                node.classId().ifPresent(classId ->
                        classRoots.merge(classId, node.id(), (a, b) -> a.compareTo(b) <= 0 ? a : b));
            }
            String sectorPath = Ids.isValid(sector) ? Ids.path(sector) : sector;
            Set<String> tags = Collections.unmodifiableSet(new TreeSet<>(List.of(type.serializedName(), sectorPath)));
            SkillNodeDefinition definition = new SkillNodeDefinition(
                    node.id(),
                    SkillTreeManager.TREE_ID,
                    sector,
                    type,
                    node.position(),
                    node.name(),
                    node.text(),
                    node.icon(),
                    node.shape().orElse(defaultFrame(type)),
                    node.cost(),
                    node.maxRank(),
                    requirements,
                    effects,
                    tags,
                    sector,
                    node.exclusiveWith(),
                    traits,
                    node.size(),
                    node.color(),
                    node.mirrorOf()
            );
            nodesById.put(node.id(), definition);
            handNodesById.put(node.id(), node);
        }

        resolveMirrors(nodesById, handNodesById, report);
        if (allRoots.isEmpty()) {
            report.error(treeSource, "roots", "tree has no root nodes");
        }

        List<Sector> sectors = new ArrayList<>();
        for (HandTree.HandClass handClass : classesById.values()) {
            String root = classRoots.get(handClass.id());
            sectors.add(root != null
                    ? new Sector(handClass.id(), root, handClass.name())
                    : Sector.rootless(handClass.id(), handClass.name()));
        }
        if (!classesById.containsKey(NO_CLASS)) {
            sectors.add(Sector.rootless(NO_CLASS, ""));
        }

        List<SkillConnection> connections = new ArrayList<>();
        Map<String, List<String>> adjacency = new HashMap<>();
        Set<String> seenPairs = new HashSet<>();
        for (HandTree.HandLink link : tree.links()) {
            String source = "skill_connections/" + link.a() + "--" + link.b();
            boolean hasA = nodesById.containsKey(link.a());
            boolean hasB = nodesById.containsKey(link.b());
            if (!hasA) {
                report.error(source, "a", "unknown node '" + link.a() + "'");
            }
            if (!hasB) {
                report.error(source, "b", "unknown node '" + link.b() + "'");
            }
            if (link.a().equals(link.b())) {
                report.error(source, "b", "self edge on '" + link.a() + "'");
            }
            String pair = link.a().compareTo(link.b()) <= 0 ? link.a() + "|" + link.b() : link.b() + "|" + link.a();
            if (!seenPairs.add(pair)) {
                report.error(source, "", "duplicate edge between '" + link.a() + "' and '" + link.b() + "'");
            }
            if (link.style() == null || !HandTreeJson.LINK_STYLES.contains(link.style())) {
                report.error(source, "style", "unknown link style '" + link.style() + "'");
            }
            if (!hasA || !hasB || link.a().equals(link.b())) {
                continue;
            }
            adjacency.computeIfAbsent(link.a(), unused -> new ArrayList<>()).add(link.b());
            adjacency.computeIfAbsent(link.b(), unused -> new ArrayList<>()).add(link.a());
            boolean crossSector = !nodesById.get(link.a()).sector().equals(nodesById.get(link.b()).sector());
            connections.add(new SkillConnection(
                    GraphParser.derivedId(link.a(), link.b()),
                    link.a(),
                    link.b(),
                    false,
                    link.style(),
                    link.curve(),
                    crossSector,
                    Optional.empty(),
                    link.hidden()
            ));
        }

        nodesById.values().forEach(node -> node.mirrorOf().filter(nodesById::containsKey).ifPresent(original -> {
            adjacency.computeIfAbsent(node.id(), unused -> new ArrayList<>()).add(original);
            adjacency.computeIfAbsent(original, unused -> new ArrayList<>()).add(node.id());
        }));
        if (!allRoots.isEmpty()) {
            Set<String> reachable = reachableFromRoots(allRoots, adjacency);
            for (HandTree.HandNode node : handNodesById.values()) {
                if (!reachable.contains(node.id()) && !NodeType.STAR.serializedName().equals(node.kind())) {
                    if (node.hiddenUntil().isPresent()) {
                        report.warn("skill_nodes/" + node.id(), "", "not reachable from any root");
                    } else {
                        report.error("skill_nodes/" + node.id(), "", "not reachable from any root");
                    }
                }
            }
        }

        Optional<String> startView = tree.startView().filter(nodesById::containsKey);
        if (tree.startView().isPresent() && startView.isEmpty()) {
            report.warn(treeSource, "start_view", "unknown start_view node '" + tree.startView().get() + "'");
        }

        List<TreeImage> images = new ArrayList<>();
        Set<String> seenImageIds = new HashSet<>();
        for (HandTree.HandImage image : tree.images()) {
            if (!seenImageIds.add(image.id())) {
                report.error(treeSource, "images", "duplicate image '" + image.id() + "'");
                continue;
            }
            images.add(new TreeImage(image.id(), image.texture(), image.text(), image.position(),
                    image.width(), image.height(), image.rotation(), image.align()));
        }

        if (report.hasErrors()) {
            return Optional.empty();
        }

        List<ExclusiveGroup> groups = exclusiveGroups.entrySet().stream()
                .map(entry -> new ExclusiveGroup(entry.getKey(), EXCLUSIVE_PAIR_NAME, ONE_ACTIVE, List.copyOf(entry.getValue())))
                .toList();

        SkillGraphSnapshot graph = new SkillGraphSnapshot(
                SkillTreeManager.TREE_ID,
                nodesById.values(),
                connections,
                sectors,
                groups,
                startView,
                images
        );
        report.addAll(new GraphValidator().validate(graph));
        return report.hasErrors() ? Optional.empty() : Optional.of(graph);
    }

    public static String defaultFrame(NodeType type) {
        return FRAMES.get(type);
    }

    private static void resolveMirrors(Map<String, SkillNodeDefinition> nodesById, Map<String, HandTree.HandNode> handNodesById,
                                       ValidationReport report) {
        for (SkillNodeDefinition mirror : List.copyOf(nodesById.values())) {
            if (mirror.mirrorOf().isEmpty()) {
                continue;
            }
            String source = "skill_nodes/" + mirror.id();
            SkillNodeDefinition original = nodesById.get(mirror.mirrorOf().get());
            if (original == null) {
                report.error(source, "mirror_of", "unknown node '" + mirror.mirrorOf().get() + "'");
            } else if (original.mirrorOf().isPresent()) {
                report.error(source, "mirror_of", "a mirror cannot copy another mirror");
            } else if (original.isRoot()) {
                report.error(source, "mirror_of", "a mirror cannot copy a root");
            } else {
                String frame = handNodesById.get(mirror.id()).shape().orElse(original.frame());
                nodesById.put(mirror.id(), new SkillNodeDefinition(mirror.id(), mirror.tree(), mirror.sector(), original.type(),
                        mirror.position(), original.nameKey(), original.descriptionKey(), original.icon(), frame, original.cost(),
                        original.maxRank(), original.requirements(), original.effects(), mirror.tags(), mirror.cluster(),
                        Optional.empty(), original.traits(), mirror.size(), mirror.color(), mirror.mirrorOf()));
            }
        }
    }

    private static NodeType parseType(String kind, String source, ValidationReport report) {
        if (kind == null || !HandTreeJson.KINDS.contains(kind)) {
            report.error(source, "kind", "unknown kind '" + kind + "'");
            return null;
        }
        return NodeType.parse(kind);
    }

    private static Requirements parseRequirements(HandTree.HandNode node, String source, ValidationReport report) {
        JsonObject requires = node.requires();
        List<String> allOf = parseTerms(requires, "all_of", source, report);
        List<String> anyOf = parseTerms(requires, "any_of", source, report);
        int classPoints = parseClassPoints(node, requires, source, report);
        new JsonFields(requires, source, "requires.", report).expect("all_of", "any_of", "class_points").warnUnknown();
        return new Requirements(allOf, anyOf, classPoints);
    }

    private static List<String> parseTerms(JsonObject requires, String key, String source, ValidationReport report) {
        if (!requires.has(key)) {
            return List.of();
        }
        JsonElement element = requires.get(key);
        if (!element.isJsonArray()) {
            report.error(source, "requires." + key, "must be an array");
            return List.of();
        }
        JsonArray array = element.getAsJsonArray();
        List<String> terms = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            JsonElement item = array.get(i);
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) {
                report.error(source, "requires." + key + "[" + i + "]", "must be a string");
                continue;
            }
            String term = item.getAsString();
            if (term.startsWith("#")) {
                if (term.length() <= 1 || term.substring(1).isBlank()) {
                    report.error(source, "requires." + key + "[" + i + "]", "invalid tag '" + term + "'");
                    continue;
                }
            } else if (!Ids.isValid(term)) {
                report.error(source, "requires." + key + "[" + i + "]", "invalid node id '" + term + "'");
                continue;
            }
            terms.add(term);
        }
        return List.copyOf(terms);
    }

    private static int parseClassPoints(HandTree.HandNode node, JsonObject requires, String source, ValidationReport report) {
        if (!requires.has("class_points")) {
            return 0;
        }
        JsonElement element = requires.get("class_points");
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            report.error(source, "requires.class_points", "must be an integer >= 0");
            return 0;
        }
        int classPoints;
        try {
            classPoints = new BigDecimal(element.getAsString()).intValueExact();
        } catch (NumberFormatException | ArithmeticException invalid) {
            report.error(source, "requires.class_points", "must be an integer >= 0");
            return 0;
        }
        if (classPoints < 0) {
            report.error(source, "requires.class_points", "must be an integer >= 0");
            return 0;
        }
        if (classPoints > 0 && node.classId().isEmpty()) {
            report.error(source, "requires.class_points", "classless node cannot require class points");
        }
        return classPoints;
    }

    private static Set<String> reachableFromRoots(List<String> roots, Map<String, List<String>> adjacency) {
        Set<String> seen = new HashSet<>();
        Deque<String> frontier = new ArrayDeque<>();
        for (String root : roots) {
            if (seen.add(root)) {
                frontier.add(root);
            }
        }
        while (!frontier.isEmpty()) {
            String current = frontier.poll();
            for (String next : adjacency.getOrDefault(current, List.of())) {
                if (seen.add(next)) {
                    frontier.add(next);
                }
            }
        }
        return seen;
    }
}
