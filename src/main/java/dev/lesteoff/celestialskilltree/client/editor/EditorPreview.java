package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class EditorPreview {
    private final SkillGraphSnapshot served;
    private Optional<HandTree> handTree = Optional.empty();
    private SkillGraphSnapshot graph;
    private ValidationReport report = new ValidationReport();
    private List<LocalIssues.Located> issues = List.of();
    private int cachedVersion = -1;

    EditorPreview(SkillGraphSnapshot served) {
        this.served = served;
        this.graph = served;
    }

    private void refresh(EditorDocument document) {
        if (cachedVersion == document.version()) {
            return;
        }
        cachedVersion = document.version();
        ValidationReport nextReport = new ValidationReport();
        Optional<HandTree> parsed = HandTreeJson.parseLenient(document.files(), nextReport);
        if (parsed.isEmpty()) {
            if (!nextReport.hasErrors()) {
                nextReport.error(HandTreeJson.TREE_FILE, "", "missing " + HandTreeJson.TREE_FILE);
            }
            handTree = Optional.empty();
            report = nextReport;
            issues = LocalIssues.locate(document, nextReport);
            return;
        }
        handTree = parsed;
        Optional<SkillGraphSnapshot> assembled = HandTreeAssembler.assemble(parsed.get(), KnownIds.PERMISSIVE, nextReport);
        graph = assembled.orElseGet(() -> fallbackGraph(parsed.get()));
        report = nextReport;
        issues = LocalIssues.locate(document, nextReport);
    }

    Optional<HandTree> handTree(EditorDocument document) {
        refresh(document);
        return handTree;
    }

    SkillGraphSnapshot graph(EditorDocument document) {
        refresh(document);
        return graph;
    }

    ValidationReport report() {
        return report;
    }

    List<LocalIssues.Located> issues(EditorDocument document) {
        return issues(document, false);
    }

    List<LocalIssues.Located> issues(EditorDocument document, boolean now) {
        refresh(document);
        return issues;
    }

    boolean hasLocalErrors(EditorDocument document) {
        return hasLocalErrors(document, true);
    }

    boolean hasLocalErrors(EditorDocument document, boolean now) {
        refresh(document);
        return report.hasErrors() || issues.stream().anyMatch(LocalIssues.Located::isError);
    }

    private SkillGraphSnapshot fallbackGraph(HandTree tree) {
        Map<String, SkillNodeDefinition> nodesById = new LinkedHashMap<>();
        Map<String, String> classRoots = new HashMap<>();
        for (HandTree.HandNode node : tree.nodes()) {
            if (node.id() == null || !Ids.isValid(node.id()) || nodesById.containsKey(node.id())) {
                continue;
            }
            NodeType type = HandTreeJson.KINDS.contains(node.kind()) ? NodeType.parse(node.kind()) : NodeType.MINOR;
            if (type == NodeType.ROOT && node.classId().isPresent()) {
                classRoots.merge(node.classId().get(), node.id(), (a, b) -> a.compareTo(b) <= 0 ? a : b);
            }
            String sector = node.classId().orElse(HandTreeAssembler.NO_CLASS);
            NodeTraits traits = new NodeTraits(node.neighbourMultiplier(), node.hiddenUntil(), node.toggleable());
            nodesById.put(node.id(), new SkillNodeDefinition(
                    node.id(),
                    served.treeId(),
                    sector,
                    type,
                    node.position(),
                    node.name(),
                    node.text(),
                    node.icon(),
                    node.shape().orElse(HandTreeAssembler.defaultFrame(type)),
                    node.cost(),
                    node.maxRank(),
                    Requirements.NONE,
                    List.of(),
                    Set.of(type.serializedName()),
                    sector,
                    node.exclusiveWith(),
                    traits,
                    node.size(),
                    node.color(),
                    node.mirrorOf()
            ));
        }
        List<Sector> sectors = new ArrayList<>();
        for (HandTree.HandClass handClass : tree.classes()) {
            String root = classRoots.get(handClass.id());
            sectors.add(root != null
                    ? new Sector(handClass.id(), root, handClass.name())
                    : Sector.rootless(handClass.id(), handClass.name()));
        }
        sectors.add(Sector.rootless(HandTreeAssembler.NO_CLASS, ""));
        List<SkillConnection> connections = new ArrayList<>();
        for (HandTree.HandLink link : tree.links()) {
            if (!nodesById.containsKey(link.a()) || !nodesById.containsKey(link.b()) || link.a().equals(link.b())) {
                continue;
            }
            String style = HandTreeJson.LINK_STYLES.contains(link.style()) ? link.style() : "path";
            boolean crossSector = !nodesById.get(link.a()).sector().equals(nodesById.get(link.b()).sector());
            connections.add(new SkillConnection(
                    GraphParser.derivedId(link.a(), link.b()),
                    link.a(),
                    link.b(),
                    false,
                    style,
                    link.curve(),
                    crossSector,
                    Optional.empty(),
                    link.hidden()
            ));
        }
        List<TreeImage> images = new ArrayList<>();
        Set<String> seenImageIds = new HashSet<>();
        for (HandTree.HandImage image : tree.images()) {
            if (image.id() != null && image.position() != null && seenImageIds.add(image.id())) {
                images.add(new TreeImage(image.id(), image.texture(), image.text(), image.position(),
                        image.width(), image.height(), image.rotation(), image.align()));
            }
        }
        return new SkillGraphSnapshot(served.treeId(), nodesById.values(), connections, sectors, List.of(),
                tree.startView().filter(nodesById::containsKey), images);
    }
}
