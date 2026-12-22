package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;
import dev.lesteoff.celestialskilltree.generation.TreeShape.Link;
import dev.lesteoff.celestialskilltree.generation.TreeShape.LinkKind;
import dev.lesteoff.celestialskilltree.graph.ExclusiveGroup;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SectorSpecialization;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public final class TreeAssembler {
    public static final String STAR_OF_WORLD_ID = "celestialskilltree:star_of_world";
    private static final String STAR_NAME = "skill.celestialskilltree.star_of_world.name";
    private static final String STAR_TEXT = "skill.celestialskilltree.star_of_world.description";
    private static final String STAR_ICON = "celestialskilltree:textures/skill_icons/star_of_world.png";
    private static final double LEGENDARY_OUTER_OFFSET = 140.0;
    private static final double LEGENDARY_SPACING = 110.0;
    private static final double COORDINATE_PRECISION = 10.0;
    private static final String PORTAL_NAME = "skill.celestialskilltree.portal.name";
    private static final String PORTAL_TEXT = "skill.celestialskilltree.portal.description";
    private static final List<String> PORTAL_ICONS = List.of("celestialskilltree:textures/skill_icons/portal_sun.png",
            "celestialskilltree:textures/skill_icons/portal_moon.png");
    static final Map<NodeType, String> FRAMES = Map.of(NodeType.ROOT, "class", NodeType.MINOR, "lesser",
            NodeType.NOTABLE, "notable", NodeType.KEYSTONE, "keystone", NodeType.LEGENDARY, "keystone",
            NodeType.STAR, "star", NodeType.PORTAL, "gateway", NodeType.MAJOR, "major");
    private static final String GATE_NAME = "skill.celestialskilltree.gate.name";
    private static final String GATE_TEXT = "skill.celestialskilltree.gate.description";
    private static final String GATE_ICON = "celestialskilltree:textures/skill_icons/black_hole.png";
    private static final String GATE_INFIX = "/gate_";
    private static final double DEFAULT_GATE_MULTIPLIER = 1.5;
    private static final String EXCLUSIVE_PAIR_NAME = "gui.celestialskilltree.exclusive_pair";
    private static final int ONE_ACTIVE = 1;
    private static final Sector HIDDEN_SECTOR = Sector.rootless("celestialskilltree:hidden", "gui.celestialskilltree.hidden");
    private static final Sector STAR_SECTOR = Sector.rootless(HandTreeAssembler.NO_CLASS, "gui.celestialskilltree.star_of_world");

    record Assembled(List<SkillNodeDefinition> nodes, List<SkillConnection> connections, List<Sector> sectors,
                     List<ExclusiveGroup> groups) {
    }

    private final String treeId;
    private final ValidationReport report;
    private final List<SkillNodeDefinition> nodes = new ArrayList<>();
    private final List<SkillConnection> extraConnections = new ArrayList<>();
    private final Map<String, String> nodeIdBySlot = new HashMap<>();
    private final Map<String, String> classBySlot = new HashMap<>();
    private final Set<String> usedIds = new HashSet<>();
    private final Map<String, List<String>> groupMembers = new LinkedHashMap<>();

    private TreeAssembler(String treeId, ValidationReport report) {
        this.treeId = treeId;
        this.report = report;
    }

    static Assembled assemble(String treeId, List<ClassPool> pools, TreeShape shape, TreeDraw draw, ValidationReport report) {
        return assemble(treeId, pools, shape, draw, report, null);
    }

    static Assembled assemble(String treeId, List<ClassPool> pools, TreeShape shape, TreeDraw draw, ValidationReport report, Catalog catalog) {
        TreeAssembler assembler = new TreeAssembler(treeId, report);
        List<Sector> sectors = new ArrayList<>();
        for (ClassShape classShape : shape.classes()) {
            ClassPool pool = pools.get(classShape.index());
            String classId = pool.definition().id();
            boolean shortcut = draw.shortcutClass().filter(classId::equals).isPresent();
            assembler.addClass(pool, classShape, draw.of(classId).orElseThrow(), shortcut);
            sectors.add(new Sector(classId, classId + CatalogEntryParser.HUB_SUFFIX, pool.definition().name(),
                    assembler.specialization(pool, draw.specializations().get(classId), catalog)));
        }
        List<HiddenSection.Placement> hidden = HiddenSection.place(pools, shape);
        hidden.forEach(placement -> assembler.addHidden(pools.get(placement.owner().index()).definition().id(), placement));
        if (!hidden.isEmpty()) {
            sectors.add(HIDDEN_SECTOR);
        }
        if (draw.star().isPresent()) {
            assembler.addStar();
            sectors.add(STAR_SECTOR);
        }
        List<SkillConnection> connections = new ArrayList<>(shape.links().stream().map(assembler::connection).toList());
        connections.addAll(assembler.extraConnections);
        return new Assembled(List.copyOf(assembler.nodes), List.copyOf(connections), List.copyOf(sectors), assembler.groups());
    }

    private Optional<SectorSpecialization> specialization(ClassPool pool, SpecializationDraw saved, Catalog catalog) {
        if (saved == null || catalog == null) return Optional.empty();
        return SpecializationPicker.eligible(pool, catalog).stream()
                .filter(profile -> profile.id().equals(saved.profileId()) && profile.themes().containsAll(saved.themes())
                        && profile.notables().orElseThrow().containsAll(saved.notables())
                        && (!profile.requiresNotable() || !saved.notables().isEmpty()))
                .findFirst().flatMap(profile -> {
                    var notables = SpecializationMetrics.notableIds(saved.notables());
                    var selected = nodes.stream().filter(node -> node.sector().equals(profile.classId()))
                            .filter(node -> node.type() == NodeType.MINOR && saved.themes().contains(node.cluster())
                                    || node.type() == NodeType.NOTABLE && notables.contains(node.id())).toList();
                    if (selected.stream().filter(node -> node.type() == NodeType.MINOR).map(SkillNodeDefinition::cluster)
                            .distinct().count() != saved.themes().size()) return Optional.empty();
                    var ids = selected.stream().map(SkillNodeDefinition::id).sorted().toList();
                    return ids.containsAll(notables)
                            ? Optional.of(new SectorSpecialization(profile.nameKey(), profile.descriptionKey(), ids)) : Optional.empty();
                });
    }

    private void addClass(ClassPool pool, ClassShape shape, ClassDraw draw, boolean shortcut) {
        ClassDefinition definition = pool.definition();
        String classId = definition.id();
        add(shape.hub(), classId, classId + CatalogEntryParser.HUB_SUFFIX, NodeType.ROOT, definition.hub(), NodeTraits.NONE, classId);
        Map<String, String> groupOf = exclusivePairs(pool, draw.keystones());
        int shortcutKeystone = shortcut ? shortcutKeystoneIndex(shape, draw, groupOf) : -1;
        Slot shortcutInner = shortcutKeystone >= 0 ? shortcutInnerSlot(shape, draw) : null;
        Slot shortcutCrown = shortcutInner != null ? shape.keystones().get(shortcutKeystone) : null;
        Map<String, Integer> copies = new HashMap<>();
        for (Slot slot : shape.slots()) {
            Placement placement = draw.placements().get(slot.key());
            if (placement == null) {
                continue;
            }
            Slot targetSlot = shortcutInner != null && slot.key().equals(shortcutInner.key()) ? shortcutCrown : slot;
            switch (placement.role()) {
                case MINOR -> addMinor(pool, targetSlot, placement.theme().orElseThrow(), copies);
                case NOTABLE -> addNotable(pool, targetSlot, placement);
                case GATE -> {
                    if (placement.isGenerated()) {
                        addGeneratedGate(pool, targetSlot, shape.gates().indexOf(slot) + 1);
                    } else {
                        addNotable(pool, targetSlot, placement);
                    }
                }
            }
        }
        for (int position = 0; position < shape.keystones().size(); position++) {
            KeystoneDefinition keystone = pool.keystone(draw.keystones().get(position)).orElseThrow();
            Optional<String> group = Optional.ofNullable(groupOf.get(keystone.id()));
            group.ifPresent(id -> groupMembers.computeIfAbsent(id, unused -> new ArrayList<>()).add(keystone.id()));
            Slot targetSlot = shortcutInner != null && position == shortcutKeystone ? shortcutInner : shape.keystones().get(position);
            add(targetSlot, classId, keystone.id(), NodeType.KEYSTONE, keystone.skill(), keystone.traits(), classId,
                    SkillNodeDefinition.SINGLE_RANK, group);
        }
        for (int number = 0; number < shape.portals().size(); number++) {
            String id = classId + CatalogEntryParser.PORTAL_SUFFIX + (number == 0 ? "" : "_" + (number + 1));
            add(shape.portals().get(number), classId, id, NodeType.PORTAL, portalTemplate(shape.index() + number), NodeTraits.NONE,
                    classId);
        }
        addLegendaries(pool, shape, draw, groupOf);
    }

    private static int shortcutKeystoneIndex(ClassShape shape, ClassDraw draw, Map<String, String> groupOf) {
        if (shape.inner().isEmpty()) {
            return -1;
        }
        int best = -1;
        double bestDistance = -1;
        Vec2 hub = shape.hub().position();
        for (int index = 0; index < shape.keystones().size(); index++) {
            String id = draw.keystones().get(index);
            if (groupOf.containsKey(id)) {
                continue;
            }
            double distance = shape.keystones().get(index).position().distanceTo(hub);
            if (distance > bestDistance) {
                bestDistance = distance;
                best = index;
            }
        }
        return best;
    }

    static Slot shortcutInnerSlot(ClassShape shape, ClassDraw draw) {
        List<Slot> inner = shape.inner();
        if (inner.isEmpty()) {
            return null;
        }
        Slot middle = inner.get(inner.size() / 2);
        if (draw.placements().containsKey(middle.key())) {
            return middle;
        }
        return inner.stream().filter(slot -> draw.placements().containsKey(slot.key())).findFirst().orElse(null);
    }

    private void addLegendaries(ClassPool pool, ClassShape shape, ClassDraw draw, Map<String, String> groupOf) {
        List<LegendaryDefinition> legendaries = draw.legendaries().stream()
                .flatMap(id -> pool.legendary(id).stream())
                .toList();
        if (legendaries.isEmpty()) {
            return;
        }
        String classId = pool.definition().id();
        Vec2 hub = shape.hub().position();
        double hubLength = Math.hypot(hub.x(), hub.y());
        double ux = hubLength > 0 ? hub.x() / hubLength : 0;
        double uy = hubLength > 0 ? hub.y() / hubLength : -1;
        double tx = -uy;
        double ty = ux;
        double maxRadius = shape.slots().stream()
                .mapToDouble(slot -> Math.hypot(slot.position().x(), slot.position().y()))
                .max().orElse(0);
        double legendaryRadius = maxRadius + LEGENDARY_OUTER_OFFSET;
        Vec2 apex = new Vec2(ux * legendaryRadius, uy * legendaryRadius);
        List<String> keystoneIds = List.copyOf(draw.keystones().subList(0, shape.keystones().size()));
        Requirements everyKeystone = new Requirements(
                keystoneIds.stream().filter(id -> !groupOf.containsKey(id)).toList(),
                keystoneIds.stream().filter(groupOf::containsKey).toList(), 0);
        List<String> anchors = keystoneIds.isEmpty() ? List.of(nodeIdBySlot.get(outermostSlot(shape, apex).key())) : keystoneIds;
        for (int index = 0; index < legendaries.size(); index++) {
            LegendaryDefinition legendary = legendaries.get(index);
            String nodeId = legendaryNodeId(legendary.id());
            double shift = (index - (legendaries.size() - 1) / 2.0) * LEGENDARY_SPACING;
            Vec2 position = rounded(apex.x() + shift * tx, apex.y() + shift * ty);
            Slot slot = new Slot(shape.index() + "/legendary_" + index, SlotKind.KEYSTONE, position);
            add(slot, classId, nodeId, NodeType.LEGENDARY, legendary.skill(), legendary.traits(), classId,
                    SkillNodeDefinition.SINGLE_RANK, Optional.empty(), legendary.cost(), everyKeystone, legendary.frame());
            anchors.forEach(anchorNodeId -> extraConnections.add(new SkillConnection(GraphParser.derivedId(anchorNodeId, nodeId),
                    anchorNodeId, nodeId, false, "path", List.of(), false, Optional.empty())));
        }
    }

    public static String legendaryNodeId(String legendaryId) {
        return Ids.namespace(legendaryId) + ":" + CatalogEntryParser.LEGENDARY_PREFIX + Ids.path(legendaryId);
    }

    private static Slot outermostSlot(ClassShape shape, Vec2 apex) {
        return shape.arcs().get(shape.arcs().size() - 1).stream()
                .min(Comparator.comparingDouble(slot -> slot.position().distanceTo(apex)))
                .orElseThrow();
    }

    private void addStar() {
        Slot slot = new Slot("star_of_world", SlotKind.KEYSTONE, new Vec2(0, 0));
        SkillTemplate template = new SkillTemplate(STAR_NAME, STAR_ICON, List.of(), Optional.of(STAR_TEXT));
        add(slot, HandTreeAssembler.NO_CLASS, STAR_OF_WORLD_ID, NodeType.STAR, template, NodeTraits.NONE,
                HandTreeAssembler.NO_CLASS, SkillNodeDefinition.SINGLE_RANK, Optional.empty(), NodeType.STAR.defaultCost(), Requirements.NONE,
                FRAMES.get(NodeType.STAR));
    }

    private static Vec2 rounded(double x, double y) {
        return new Vec2(Math.round(x * COORDINATE_PRECISION) / COORDINATE_PRECISION,
                Math.round(y * COORDINATE_PRECISION) / COORDINATE_PRECISION);
    }

    private static Map<String, String> exclusivePairs(ClassPool pool, List<String> drawn) {
        Map<String, String> groupOf = new HashMap<>();
        for (String id : drawn) {
            pool.keystone(id).flatMap(KeystoneDefinition::exclusiveWith).filter(drawn::contains).ifPresent(partner -> {
                String group = id.compareTo(partner) < 0 ? id + "|" + partner : partner + "|" + id;
                groupOf.put(id, group);
                groupOf.put(partner, group);
            });
        }
        return groupOf;
    }

    private List<ExclusiveGroup> groups() {
        return groupMembers.entrySet().stream()
                .map(group -> new ExclusiveGroup(group.getKey(), EXCLUSIVE_PAIR_NAME, ONE_ACTIVE, List.copyOf(group.getValue()))).toList();
    }

    private void addHidden(String classId, HiddenSection.Placement placement) {
        KeystoneDefinition keystone = placement.keystone();
        add(placement.slot(), HIDDEN_SECTOR.id(), keystone.id(), NodeType.KEYSTONE, keystone.skill(), keystone.traits(), classId);
    }

    private void addNotable(ClassPool pool, Slot slot, Placement placement) {
        ThemeDefinition theme = pool.theme(placement.theme().orElseThrow()).orElseThrow();
        NotableDefinition notable = theme.notables().stream().filter(candidate -> candidate.id().equals(placement.notable().orElseThrow()))
                .findFirst().orElseThrow();
        NodeType type = notable.traits().amplifiesNeighbours() ? NodeType.NOTABLE : notable.kind();
        add(slot, pool.definition().id(), CatalogEntryParser.notableNodeId(theme.id(), notable.id()), type,
                notable.skill(), notable.traits(), theme.id(), notable.maxRank(), Optional.empty());
    }

    private void addGeneratedGate(ClassPool pool, Slot slot, int number) {
        String classId = pool.definition().id();
        SkillTemplate skill = pool.definition().gate()
                .orElse(new SkillTemplate(GATE_NAME, GATE_ICON, List.of(), Optional.of(GATE_TEXT)));
        NodeTraits traits = new NodeTraits(gateMultiplier(pool), Optional.empty(), false);
        add(slot, classId, classId + GATE_INFIX + number, NodeType.NOTABLE, skill, traits, classId);
    }

    private static double gateMultiplier(ClassPool pool) {
        return pool.themes().stream().flatMap(theme -> theme.notables().stream()
                        .map(notable -> Map.entry(CatalogEntryParser.notableNodeId(theme.id(), notable.id()), notable.traits())))
                .filter(entry -> entry.getValue().amplifiesNeighbours()).min(Map.Entry.comparingByKey())
                .map(entry -> entry.getValue().neighbourMultiplier()).orElse(DEFAULT_GATE_MULTIPLIER);
    }

    private void addMinor(ClassPool pool, Slot slot, String skill, Map<String, Integer> copies) {
        String classId = pool.definition().id();
        int rank = copies.merge(skill, 1, Integer::sum);
        if (skill.equals(TreeDraw.TRUNK_SKILL)) {
            add(slot, classId, classId + CatalogEntryParser.TRUNK_INFIX + rank, NodeType.MINOR, pool.definition().trunk(),
                    NodeTraits.NONE, classId);
            return;
        }
        ThemeDefinition theme = pool.theme(skill).orElseThrow();
        add(slot, classId, theme.id() + CatalogEntryParser.MINOR_INFIX + rank, NodeType.MINOR, theme.minor(), NodeTraits.NONE,
                theme.id());
    }

    private static SkillTemplate portalTemplate(int classIndex) {
        return new SkillTemplate(PORTAL_NAME, PORTAL_ICONS.get(classIndex % PORTAL_ICONS.size()), List.of(), Optional.of(PORTAL_TEXT));
    }

    private void add(Slot slot, String classId, String id, NodeType type, SkillTemplate skill, NodeTraits traits, String cluster) {
        add(slot, classId, id, type, skill, traits, cluster, SkillNodeDefinition.SINGLE_RANK, Optional.empty());
    }

    private void add(Slot slot, String classId, String id, NodeType type, SkillTemplate skill, NodeTraits traits, String cluster,
                     int maxRank, Optional<String> exclusiveGroup) {
        add(slot, classId, id, type, skill, traits, cluster, maxRank, exclusiveGroup, type.defaultCost(), Requirements.NONE,
                FRAMES.get(type));
    }

    private void add(Slot slot, String classId, String id, NodeType type, SkillTemplate skill, NodeTraits traits, String cluster,
                     int maxRank, Optional<String> exclusiveGroup, int cost, Requirements requirements, String frame) {
        if (!usedIds.add(id)) {
            report.error("skill_nodes/" + id, "id", "two catalog entries produce this skill id");
        }
        if (id.length() > GraphParser.MAX_NODE_ID) {
            report.error("skill_nodes/" + id, "id", "skill id longer than " + GraphParser.MAX_NODE_ID + " characters");
        }
        nodeIdBySlot.put(slot.key(), id);
        classBySlot.put(slot.key(), classId);
        Set<String> tags = new TreeSet<>(List.of(type.serializedName(), Ids.path(classId), Ids.path(cluster)));
        nodes.add(new SkillNodeDefinition(id, treeId, classId, type, slot.position(), skill.name(), skill.text().orElse(""),
                skill.icon(), frame, cost, maxRank, requirements, skill.effects(), tags, cluster,
                exclusiveGroup, traits));
    }

    private SkillConnection connection(Link link) {
        String a = nodeIdBySlot.get(link.a());
        String b = nodeIdBySlot.get(link.b());
        boolean crossesClasses = !classBySlot.get(link.a()).equals(classBySlot.get(link.b()));
        String style = switch (link.kind()) {
            case PORTAL -> SkillConnection.PORTAL_STYLE;
            case RING -> SkillConnection.RING_STYLE;
            case PATH, BRIDGE -> "path";
        };
        return new SkillConnection(GraphParser.derivedId(a, b), a, b, false, style, List.of(), crossesClasses, Optional.empty());
    }
}
