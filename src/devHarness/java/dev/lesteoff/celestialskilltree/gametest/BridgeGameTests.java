package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.ClassShape;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.ProceduralBridges;
import dev.lesteoff.celestialskilltree.generation.ShapeRequest;
import dev.lesteoff.celestialskilltree.generation.Slot;
import dev.lesteoff.celestialskilltree.generation.SlotKind;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.generation.TreeRules;
import dev.lesteoff.celestialskilltree.generation.TreeShape;
import dev.lesteoff.celestialskilltree.generation.TreeShape.Link;
import dev.lesteoff.celestialskilltree.generation.TreeShape.LinkKind;
import dev.lesteoff.celestialskilltree.generation.TreeShapeGenerator;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.progression.RefundService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@PrefixGameTestTemplate(false)
public final class BridgeGameTests {
    private static final String BRIDGE_WORLD_BATCH = "bridge_world";
    private static final String OLD_DRAW = "[{\"class\":\"celestialskilltree:colonist\",\"trunk\":[\"trunk\"],\"ribs\":{},\"keystones\":[]}]";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int SKILLS = 120;
    private static final int KEYSTONES = 5;
    private static final int[] MOONS_BY_TIER = {2, 4, 2};
    private static final int ARC_NOTABLES = 10;
    private static final int CROWDED_ARC_NOTABLES = 30;
    private static final long SAMPLE_SEED = 8_472_931L;

    private BridgeGameTests() {
    }

    private static List<ShapeRequest.ClassBudget> budgets(int classes) {
        List<ShapeRequest.ClassBudget> list = new ArrayList<>(Collections.nCopies(classes,
                new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, ARC_NOTABLES, 0)));
        if (!list.isEmpty()) {
            list.set(0, new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, CROWDED_ARC_NOTABLES, 0));
        }
        return list;
    }

    private static TreeShape generatedShape(int classes, int totalRings, long seed) {
        int arcLevels = totalRings - 1;
        return TreeShapeGenerator.generate(
                new ShapeRequest(budgets(classes), true, arcLevels, ShapeRequest.NO_CAP, TreeLayout.SEEDED), seed);
    }

    private static List<List<Slot>> ringsOf(ClassShape sector) {
        List<List<Slot>> rings = new ArrayList<>();
        if (!sector.inner().isEmpty()) {
            rings.add(sector.inner());
        }
        rings.addAll(sector.arcs());
        return rings;
    }

    private static List<Link> expectedBorderBridges(ClassShape from, ClassShape to) {
        List<Link> bridges = new ArrayList<>();
        if (!from.inner().isEmpty() && !to.inner().isEmpty()) {
            bridges.add(bridgeLink(from.inner(), to.inner()));
        }
        int shared = Math.min(from.arcs().size(), to.arcs().size());
        for (int level = 0; level < shared; level++) {
            List<Slot> fromArc = from.arcs().get(level);
            List<Slot> toArc = to.arcs().get(level);
            if (!fromArc.isEmpty() && !toArc.isEmpty()) {
                bridges.add(bridgeLink(fromArc, toArc));
            }
        }
        return bridges;
    }

    private static Link bridgeLink(List<Slot> fromRing, List<Slot> toRing) {
        return new Link(fromRing.get(fromRing.size() - 1).key(), toRing.get(0).key(), LinkKind.BRIDGE);
    }

    private static List<Integer> openRings(TreeShape shape, int borderIndex) {
        int count = shape.classes().size();
        ClassShape from = shape.classes().get(borderIndex);
        ClassShape to = shape.classes().get((borderIndex + 1) % count);
        Set<Link> present = new HashSet<>(shape.links());
        List<Link> fullBorder = expectedBorderBridges(from, to);
        List<Integer> open = new ArrayList<>();
        for (int ring = 0; ring < fullBorder.size(); ring++) {
            if (present.contains(fullBorder.get(ring))) {
                open.add(ring);
            }
        }
        return open;
    }

    private static void verifyPairRule(Scenario scenario, TreeShape full, TreeShape filtered, String label) {
        Set<Link> fullLinks = new HashSet<>(full.links());
        Set<Link> keptLinks = new HashSet<>(filtered.links());
        for (Link link : filtered.links()) {
            scenario.check(fullLinks.contains(link), label + ": invented link " + link);
        }
        int count = full.classes().size();
        if (count < 2) {
            scenario.same(full.links(), filtered.links(), label + ": single sector unchanged");
            return;
        }
        int expectedTotal = 0;
        for (int border = 0; border < count; border++) {
            ClassShape from = full.classes().get(border);
            ClassShape to = full.classes().get((border + 1) % count);
            List<Link> borderBridges = expectedBorderBridges(from, to);
            int pairs = borderBridges.size() / 2;
            for (int pair = 0; pair < pairs; pair++) {
                boolean first = keptLinks.contains(borderBridges.get(pair * 2));
                boolean second = keptLinks.contains(borderBridges.get(pair * 2 + 1));
                scenario.check(first != second,
                        label + " border " + border + " pair " + pair + ": expected 1 crossing, got " + first + "/" + second);
            }
            if (borderBridges.size() % 2 == 1) {
                Link leftover = borderBridges.get(borderBridges.size() - 1);
                scenario.check(keptLinks.contains(leftover),
                        label + " border " + border + ": odd outer ring bridge preserved");
            }
            expectedTotal += pairs + (borderBridges.size() % 2);
        }
        long actualBridges = filtered.links().stream().filter(link -> link.kind() == LinkKind.BRIDGE).count();
        scenario.same(expectedTotal, actualBridges, label + ": total bridge count");
    }

    private static TreeShape syntheticShape(List<int[]> ringLengthsPerSector) {
        List<ClassShape> classes = new ArrayList<>();
        List<Link> links = new ArrayList<>();
        for (int sector = 0; sector < ringLengthsPerSector.size(); sector++) {
            int[] lengths = ringLengthsPerSector.get(sector);
            Slot hub = new Slot(sector + "/hub", SlotKind.HUB, new Vec2(sector * 100.0, 0));
            List<Slot> inner = lengths.length > 0 ? syntheticRing(sector, "inner", lengths[0], 1) : List.of();
            List<List<Slot>> arcs = new ArrayList<>();
            for (int level = 1; level < lengths.length; level++) {
                arcs.add(syntheticRing(sector, "arc_" + (level - 1), lengths[level], level + 1));
            }
            if (!inner.isEmpty()) {
                links.add(new Link(hub.key(), inner.get(0).key(), LinkKind.PATH));
                connectRing(inner, links);
            }
            Slot previous = inner.isEmpty() ? hub : inner.get(0);
            for (List<Slot> arc : arcs) {
                connectRing(arc, links);
                links.add(new Link(previous.key(), arc.get(0).key(), LinkKind.PATH));
                previous = arc.get(0);
            }
            classes.add(new ClassShape(sector, hub, inner, arcs, List.of(), List.of(), List.of(),
                    List.of(), List.of(), List.of(), List.of()));
        }
        if (classes.size() >= 2) {
            for (int border = 0; border < classes.size(); border++) {
                ClassShape from = classes.get(border);
                ClassShape to = classes.get((border + 1) % classes.size());
                links.addAll(expectedBorderBridges(from, to));
            }
        }
        return new TreeShape(List.copyOf(classes), List.copyOf(links));
    }

    private static List<Slot> syntheticRing(int sector, String prefix, int length, int radiusIndex) {
        return IntStream.range(0, length)
                .mapToObj(pos -> new Slot(sector + "/" + prefix + "_" + pos, SlotKind.ARC,
                        new Vec2(sector * 100.0 + pos * 10.0, radiusIndex * 50.0)))
                .toList();
    }

    private static void connectRing(List<Slot> ring, List<Link> links) {
        for (int pos = 1; pos < ring.size(); pos++) {
            links.add(new Link(ring.get(pos - 1).key(), ring.get(pos).key(), LinkKind.RING));
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void oneCrossingPerRingPair(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            for (int totalRings : List.of(4, 5, 6)) {
                TreeShape full = generatedShape(7, totalRings, SAMPLE_SEED);
                for (ClassShape sector : full.classes()) {
                    scenario.same(totalRings, ringsOf(sector).size(), "generated rings for " + totalRings);
                }
                for (long seed : List.of(0L, SAMPLE_SEED, 630_184L)) {
                    TreeShape filtered = ProceduralBridges.apply(full, seed);
                    verifyPairRule(scenario, full, filtered, totalRings + " rings seed " + seed);
                }
            }
            TreeShape singleRing = syntheticShape(List.of(new int[]{3}, new int[]{3}, new int[]{3}));
            TreeShape filteredSingle = ProceduralBridges.apply(singleRing, SAMPLE_SEED);
            verifyPairRule(scenario, singleRing, filteredSingle, "1 ring synthetic");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void wrapAroundAndTwoSides(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeShape oneSector = generatedShape(1, 6, SAMPLE_SEED);
            scenario.same(0L, oneSector.links().stream().filter(link -> link.kind() == LinkKind.BRIDGE).count(),
                    "1 sector has no bridges");
            TreeShape filteredOne = ProceduralBridges.apply(oneSector, SAMPLE_SEED);
            scenario.same(oneSector.links(), filteredOne.links(), "1 sector unchanged");

            TreeShape twoSectors = generatedShape(2, 6, SAMPLE_SEED);
            List<Link> sideZeroToOne = expectedBorderBridges(twoSectors.classes().get(0), twoSectors.classes().get(1));
            List<Link> sideOneToZero = expectedBorderBridges(twoSectors.classes().get(1), twoSectors.classes().get(0));
            Set<Link> distinctSides = new HashSet<>(sideZeroToOne);
            distinctSides.addAll(sideOneToZero);
            scenario.same(12, distinctSides.size(), "2 sectors have 12 distinct physical border links");
            boolean sidesDiffered = false;
            for (long seed : ShapeGameTests.SEEDS) {
                TreeShape filteredTwo = ProceduralBridges.apply(twoSectors, seed);
                verifyPairRule(scenario, twoSectors, filteredTwo, "2 sectors seed " + seed);
                List<Integer> openFirst = openRings(filteredTwo, 0);
                List<Integer> openSecond = openRings(filteredTwo, 1);
                if (!openFirst.equals(openSecond)) {
                    sidesDiffered = true;
                }
            }
            scenario.check(sidesDiffered, "2 sectors sides draw independently");

            for (int sectorCount : List.of(7, 8)) {
                TreeShape full = generatedShape(sectorCount, 6, SAMPLE_SEED);
                TreeShape filtered = ProceduralBridges.apply(full, SAMPLE_SEED);
                verifyPairRule(scenario, full, filtered, sectorCount + " sectors");
                int wrapBorder = sectorCount - 1;
                List<Integer> wrapOpen = openRings(filtered, wrapBorder);
                scenario.same(3, wrapOpen.size(), sectorCount + " sectors wrap border has 3 open rings");
            }

            TreeShape singleRing = syntheticShape(List.of(new int[]{2}, new int[]{4}));
            TreeShape filteredSingle = ProceduralBridges.apply(singleRing, SAMPLE_SEED);
            scenario.same(singleRing.links(), filteredSingle.links(), "single ring keeps all bridges");
            scenario.same(2L, filteredSingle.links().stream().filter(link -> link.kind() == LinkKind.BRIDGE).count(),
                    "2-sector single ring keeps both sides");

            TreeShape uneven = syntheticShape(List.of(
                    new int[]{3, 4, 5, 6, 7},
                    new int[]{2, 3, 2},
                    new int[]{4, 2, 4, 3, 5, 6}));
            TreeShape filteredUneven = ProceduralBridges.apply(uneven, SAMPLE_SEED);
            verifyPairRule(scenario, uneven, filteredUneven, "uneven arcs");
            scenario.same(2, openRings(filteredUneven, 0).size(), "border 0->1 has 3 shared rings -> 2 bridges");
            scenario.same(2, openRings(filteredUneven, 1).size(), "border 1->2 has 3 shared rings -> 2 bridges");
            scenario.same(3, openRings(filteredUneven, 2).size(), "border 2->0 has 5 shared rings -> 3 bridges");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void onlyBridgesChange(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            checkOnlyBridgesChange(scenario, 8, 6, 48, 24);
            checkOnlyBridgesChange(scenario, 7, 6, 42, 21);
        });
    }

    private static void checkOnlyBridgesChange(Scenario scenario, int sectors, int totalRings, int expectedBefore, int expectedAfter) {
        TreeShape full = generatedShape(sectors, totalRings, SAMPLE_SEED);
        List<ClassShape> classesBefore = List.copyOf(full.classes());
        List<Link> linksBefore = List.copyOf(full.links());
        long bridgesBefore = linksBefore.stream().filter(link -> link.kind() == LinkKind.BRIDGE).count();
        scenario.same(expectedBefore, bridgesBefore, sectors + "x" + totalRings + " bridges before");

        TreeShape filtered = ProceduralBridges.apply(full, SAMPLE_SEED);
        scenario.check(filtered.classes() == full.classes(), "classes list reused");
        scenario.same(classesBefore, full.classes(), "input classes untouched");
        scenario.same(linksBefore, full.links(), "input links untouched");

        long bridgesAfter = filtered.links().stream().filter(link -> link.kind() == LinkKind.BRIDGE).count();
        scenario.same(expectedAfter, bridgesAfter, sectors + "x" + totalRings + " bridges after");

        for (LinkKind kind : List.of(LinkKind.PATH, LinkKind.RING, LinkKind.PORTAL)) {
            List<Link> beforeKind = linksBefore.stream().filter(link -> link.kind() == kind).toList();
            List<Link> afterKind = filtered.links().stream().filter(link -> link.kind() == kind).toList();
            scenario.same(beforeKind, afterKind, sectors + "x" + totalRings + " preserved " + kind);
        }
        scenario.check(isSubsequence(filtered.links(), linksBefore), sectors + "x" + totalRings + " preserves relative order");
    }

    private static boolean isSubsequence(List<Link> candidate, List<Link> full) {
        int pos = 0;
        for (Link link : full) {
            if (pos < candidate.size() && candidate.get(pos).equals(link)) {
                pos++;
            }
        }
        return pos == candidate.size();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sameSeedSameMask(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeShape fixed = generatedShape(8, 6, SAMPLE_SEED);
            TreeShape first = ProceduralBridges.apply(fixed, SAMPLE_SEED);
            TreeShape second = ProceduralBridges.apply(fixed, SAMPLE_SEED);
            scenario.same(first.links(), second.links(), "same seed produces identical links");

            List<List<Integer>> expectedLiteralMask = List.of(
                    List.of(0, 3, 5),
                    List.of(0, 2, 4),
                    List.of(1, 3, 5),
                    List.of(0, 2, 4),
                    List.of(0, 3, 5),
                    List.of(0, 3, 4),
                    List.of(0, 2, 4),
                    List.of(0, 2, 5));
            List<List<Integer>> actualMask = IntStream.range(0, 8)
                    .mapToObj(border -> openRings(first, border))
                    .toList();
            scenario.same(expectedLiteralMask, actualMask, "v1 golden mask for seed " + SAMPLE_SEED);

            Set<List<List<Integer>>> masks = new HashSet<>();
            for (long seed : ShapeGameTests.SEEDS) {
                TreeShape filtered = ProceduralBridges.apply(fixed, seed);
                masks.add(IntStream.range(0, 8).mapToObj(border -> openRings(filtered, border)).toList());
            }
            scenario.check(masks.size() > 1, "masks vary across ShapeGameTests.SEEDS");
        });
    }

    private static List<SkillConnection> nonPortalBridges(SkillGraphSnapshot graph) {
        return graph.connections().stream()
                .filter(connection -> connection.bridge() && !connection.isPortal())
                .toList();
    }

    private static List<SkillConnection> portalConnections(SkillGraphSnapshot graph) {
        return graph.connections().stream()
                .filter(SkillConnection::isPortal)
                .toList();
    }

    private static String endpointKey(SkillConnection connection) {
        return connection.a().compareTo(connection.b()) < 0
                ? connection.a() + "|" + connection.b()
                : connection.b() + "|" + connection.a();
    }

    private static boolean isConnectionSubsequence(List<SkillConnection> candidate, List<SkillConnection> full) {
        int pos = 0;
        for (SkillConnection connection : full) {
            if (pos < candidate.size() && candidate.get(pos).equals(connection)) {
                pos++;
            }
        }
        return pos == candidate.size();
    }

    private static void checkOpenInner(Scenario scenario, SkillGraphSnapshot graph) {
        var bridges = nonPortalBridges(graph);
        double inner = bridges.stream().mapToDouble(edge -> BridgeRouteGameTests.bridgeRadius(graph, edge)).min().orElseThrow();
        long innerCount = bridges.stream().filter(edge -> BridgeRouteGameTests.bridgeRadius(graph, edge) < inner + 1).count();
        scenario.same((long) graph.roots().size(), innerCount, "all inner crossings open");
        scenario.check(nonPortalBridges(graph).size() >= expectedBridgeCount(graph), "v2 retains at least paired crossings");
    }

    private static long expectedBridgeCount(SkillGraphSnapshot graph) {
        var ringsBySector = RealLayoutGameTests.ringsBySector(graph);
        long sectors = ringsBySector.size();
        long rings = ringsBySector.values().iterator().next();
        return sectors * (rings / 2 + rings % 2);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void innerRingRestoresOnlyMissingFirstBridges(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            for (int rings : List.of(4, 5, 6)) {
                TreeShape full = generatedShape(8, rings, SAMPLE_SEED);
                for (long seed : ShapeGameTests.SEEDS) {
                    TreeShape paired = ProceduralBridges.apply(full, seed, TreeExtras.Bridges.PAIRED);
                    TreeShape current = ProceduralBridges.apply(full, seed, TreeExtras.Bridges.OPEN_INNER);
                    for (int border = 0; border < full.classes().size(); border++) {
                        List<Integer> expected = openRings(paired, border);
                        if (!expected.contains(0)) {
                            expected.addFirst(0);
                        }
                        scenario.same(expected, openRings(current, border), "only first ring restored");
                    }
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sameDrawDifferentCrossings(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.check(!TreeExtras.NONE.proceduralBridges(), "NONE disables procedural bridges");
            scenario.check(!new TreeExtras(true, true).proceduralBridges(), "2-arg disables procedural bridges");
            scenario.check(!new TreeExtras(true, true, true).proceduralBridges(), "3-arg disables procedural bridges");

            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            TreeGenerator.Result full = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false));
            TreeGenerator.Result bridged = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, TreeExtras.Bridges.PAIRED));

            SkillGraphSnapshot fullGraph = full.graph().orElseThrow();
            SkillGraphSnapshot bridgedGraph = bridged.graph().orElseThrow();

            scenario.same(full.draw(), bridged.draw(), "identical TreeDraw");
            scenario.same(fullGraph.nodes(), bridgedGraph.nodes(), "identical nodes and coordinates");
            scenario.same(portalConnections(fullGraph), portalConnections(bridgedGraph), "identical portals");

            List<SkillConnection> fullBridges = nonPortalBridges(fullGraph);
            List<SkillConnection> keptBridges = nonPortalBridges(bridgedGraph);
            long expectedKept = expectedBridgeCount(fullGraph);
            scenario.same(expectedKept, keptBridges.size(), "procedural non-portal bridge count");
            scenario.check(keptBridges.size() < fullBridges.size(), "some bridges were removed");
            scenario.check(isConnectionSubsequence(bridgedGraph.connections(), fullGraph.connections()),
                    "connections keep original order without additions");

            Set<String> keptEndpoints = bridgedGraph.connections().stream()
                    .map(BridgeGameTests::endpointKey)
                    .collect(Collectors.toSet());
            List<SkillConnection> removed = fullGraph.connections().stream()
                    .filter(connection -> !keptEndpoints.contains(endpointKey(connection)))
                    .toList();
            scenario.same(fullBridges.size() - keptBridges.size(), removed.size(), "removed count equals bridge delta");
            for (SkillConnection connection : removed) {
                scenario.check(connection.bridge() && !connection.isPortal(), "only non-portal bridges removed: " + connection);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sharedSeedAlsoSharesBridges(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog base = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            TreeRules r = base.rules();
            TreeRules shared = new TreeRules(r.nodesPerClass(), r.maxClasses(), r.minThemesForOwnClass(),
                    r.maxCopiesPerSkill(), false, r.portals(), r.maxSpecializedCopies());
            Catalog catalog = new Catalog(base.classes(), base.themes(), base.keystones(), base.legendaries(), shared, base.specializations());

            SkillGraphSnapshot full = TreeGenerator.generate(RealTree.TREE, catalog, 111L, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false)).graph().orElseThrow();
            SkillGraphSnapshot first = TreeGenerator.generate(RealTree.TREE, catalog, 111L, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, TreeExtras.Bridges.PAIRED)).graph().orElseThrow();
            SkillGraphSnapshot second = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, TreeExtras.Bridges.PAIRED)).graph().orElseThrow();

            scenario.same(first.fingerprint(), second.fingerprint(), "varyBySeed=false shares bridge mask");
            scenario.same(first.connections(), second.connections(), "varyBySeed=false identical connections");
            scenario.same(expectedBridgeCount(full), nonPortalBridges(first).size(), "shared seed still filters bridges");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void reloadKeepsMask(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);

            TreeExtras standard = new TreeExtras(true, true, false, TreeExtras.Bridges.PAIRED);
            TreeGenerator.Result first = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, standard);
            TreeGenerator.Result reloaded = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, first.draw(),
                    TreeLimits.NONE, TreeLayout.SEEDED, standard);
            scenario.same(first.graph().orElseThrow().fingerprint(), reloaded.graph().orElseThrow().fingerprint(), "standard reload");

            TreeLimits reduced = new TreeLimits(OptionalInt.of(115), OptionalInt.empty());
            SkillGraphSnapshot reducedFull = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    reduced, TreeLayout.SEEDED, new TreeExtras(true, true, false, false)).graph().orElseThrow();
            TreeGenerator.Result reducedFirst = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    reduced, TreeLayout.SEEDED, standard);
            TreeGenerator.Result reducedReload = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, reducedFirst.draw(),
                    reduced, TreeLayout.SEEDED, standard);
            scenario.same(expectedBridgeCount(reducedFull), nonPortalBridges(reducedFirst.graph().orElseThrow()).size(), "reduced bridge count");
            scenario.same(reducedFirst.graph().orElseThrow().fingerprint(), reducedReload.graph().orElseThrow().fingerprint(), "reduced reload");

            TreeExtras bridgesOnly = new TreeExtras(false, false, false, TreeExtras.Bridges.PAIRED);
            TreeGenerator.Result onlyFirst = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, bridgesOnly);
            TreeGenerator.Result onlyReload = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, onlyFirst.draw(),
                    TreeLimits.NONE, TreeLayout.SEEDED, bridgesOnly);
            scenario.same(expectedBridgeCount(onlyFirst.graph().orElseThrow()), nonPortalBridges(onlyFirst.graph().orElseThrow()).size(), "bridges only");
            scenario.same(onlyFirst.graph().orElseThrow().fingerprint(), onlyReload.graph().orElseThrow().fingerprint(), "bridges only reload");

            SkillGraphSnapshot legacyFull = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.LEGACY, new TreeExtras(true, true, true, false)).graph().orElseThrow();
            SkillGraphSnapshot legacyFlag = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.LEGACY, new TreeExtras(true, true, true, TreeExtras.Bridges.PAIRED)).graph().orElseThrow();
            scenario.same(legacyFull.fingerprint(), legacyFlag.fingerprint(), "LEGACY keeps full bridges");

            SkillGraphSnapshot pinnedFull = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.PINNED, new TreeExtras(true, true, false, false)).graph().orElseThrow();
            SkillGraphSnapshot pinnedBridged = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.PINNED, standard).graph().orElseThrow();
            scenario.same(expectedBridgeCount(pinnedFull), nonPortalBridges(pinnedBridged).size(), "PINNED with flag filters bridges");

            TreeExtras allFour = new TreeExtras(true, true, true, TreeExtras.Bridges.PAIRED);
            TreeGenerator.Result specFirst = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    reduced, TreeLayout.SEEDED, allFour);
            TreeGenerator.Result specReload = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, specFirst.draw(),
                    reduced, TreeLayout.SEEDED, allFour);
            scenario.check(!specFirst.draw().specializations().isEmpty(), "all four accepts specializations");
            scenario.same(expectedBridgeCount(reducedFull), nonPortalBridges(specFirst.graph().orElseThrow()).size(),
                    "specialization reassembly does not restore removed bridges");
            scenario.same(specFirst.graph().orElseThrow().fingerprint(), specReload.graph().orElseThrow().fingerprint(), "all four reload");
        });
    }

    private record SavedWorld(TreeOrigin origin, int layout, boolean extras, boolean specializations, int bridgeVersion, TreeDraw draw) {
        static SavedWorld capture(WorldSkillData data) {
            return new SavedWorld(data.treeOrigin(), data.treeLayout(), data.treeExtras(),
                    data.treeSpecializations(), data.bridgeVersion(), data.treeDraw().draw());
        }

        void restore(WorldSkillData data, MinecraftServer server) {
            data.setTreeOrigin(origin);
            data.setTreeLayout(layout);
            data.setTreeExtras(extras);
            data.setTreeSpecializations(specializations);
            data.setBridgeVersion(bridgeVersion);
            data.setTreeDraw(draw);
            GeneratedTree.generateFor(server);
        }
    }

    private record PurchasedCrossing(SkillConnection bridge, String acrossNode, PlayerSkillState state) {
    }

    private static PurchasedCrossing buyAcrossCrossing(Scenario scenario, SkillGraphSnapshot graph, List<SkillConnection> candidates) {
        for (SkillConnection bridge : candidates) {
            PurchasedCrossing found = tryBuyDirection(graph, bridge, bridge.a(), bridge.b())
                    .or(() -> tryBuyDirection(graph, bridge, bridge.b(), bridge.a()))
                    .orElse(null);
            if (found != null) {
                return found;
            }
        }
        scenario.check(false, "no purchasable route found across candidate bridges");
        throw new IllegalStateException();
    }

    private static Optional<PurchasedCrossing> tryBuyDirection(SkillGraphSnapshot graph, SkillConnection bridge, String fromNode, String toNode) {
        String fromSector = graph.nodes().get(fromNode).sector();
        String toSector = graph.nodes().get(toNode).sector();
        String root = fromSector + "/hub";
        if (!graph.contains(root)) {
            return Optional.empty();
        }
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, 500, 1000, false);
        if (!AllocationService.confirm(graph, state, List.of(root)).ok()) {
            return Optional.empty();
        }
        if (!fromNode.equals(root)) {
            Optional<PathFinder.Route> toStart = PathFinder.route(graph, state, List.of(), fromNode);
            if (toStart.isEmpty() || !toStart.get().valid()) {
                return Optional.empty();
            }
            boolean enteredTargetSector = toStart.get().newNodes().stream()
                    .anyMatch(id -> graph.nodes().get(id).sector().equals(toSector));
            if (enteredTargetSector) {
                return Optional.empty();
            }
            if (!AllocationService.confirm(graph, state, toStart.get().newNodes()).ok()) {
                return Optional.empty();
            }
        }
        if (!AllocationService.confirm(graph, state, List.of(toNode)).ok()) {
            return Optional.empty();
        }
        return Optional.of(new PurchasedCrossing(bridge, toNode, state));
    }

    private static SkillGraphSnapshot decodeGraph(byte[] encoded) {
        try {
            return GraphCodec.decode(encoded);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void verifyOldWorldPurchase(Scenario scenario, Catalog catalog, int worldLayout, boolean specializations) {
        TreeLayout treeLayout = worldLayout <= WorldSkillData.LEGACY_LAYOUT ? TreeLayout.LEGACY : TreeLayout.SEEDED;
        TreeLimits limits = specializations ? new TreeLimits(OptionalInt.of(115), OptionalInt.empty()) : TreeLimits.NONE;
        TreeGenerator.Result oldResult = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                limits, treeLayout, new TreeExtras(true, true, specializations, false));
        SkillGraphSnapshot oldGraph = oldResult.graph().orElseThrow();

        List<SkillConnection> candidates;
        SkillGraphSnapshot v1Comparison = null;
        if (worldLayout == WorldSkillData.SEEDED_LAYOUT) {
            v1Comparison = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, oldResult.draw(),
                    limits, treeLayout, new TreeExtras(true, true, specializations, TreeExtras.Bridges.PAIRED)).graph().orElseThrow();
            Set<String> v1Keys = v1Comparison.connections().stream().map(BridgeGameTests::endpointKey).collect(Collectors.toSet());
            candidates = nonPortalBridges(oldGraph).stream()
                    .filter(conn -> !v1Keys.contains(endpointKey(conn)))
                    .toList();
            scenario.check(!candidates.isEmpty(), "found old bridges absent in v1 for spec=" + specializations);
        } else {
            candidates = nonPortalBridges(oldGraph);
        }

        PurchasedCrossing purchased = buyAcrossCrossing(scenario, oldGraph, candidates);
        PlayerSkillState state = purchased.state();
        if (v1Comparison != null) {
            scenario.check(!Reconciler.survivors(state, v1Comparison, Set.of()).contains(purchased.acrossNode()),
                    "purchase genuinely depends on removed v1 bridge");
        }
        var allocationsBefore = Map.copyOf(state.allocations());
        int pointsBefore = state.availablePoints();

        CompoundTag oldTag = new CompoundTag();
        oldTag.putString("tree_draw", DrawJson.write(oldResult.draw()));
        oldTag.putInt("tree_layout", worldLayout);
        oldTag.putBoolean("tree_extras", true);
        oldTag.putBoolean("tree_specializations", specializations);

        WorldSkillData loaded = WorldSkillData.loadFromTag(oldTag, scenario.server().registryAccess());
        scenario.same(WorldSkillData.FULL_BRIDGES, loaded.bridgeVersion(), "old world layout " + worldLayout + " defaults to v0");
        scenario.same(WorldSkillData.FULL_BRIDGES, GeneratedTree.bridgeVersionFor(loaded, LayoutOverrides.EMPTY), "v0 decision");
        scenario.check(!GeneratedTree.extrasFor(loaded).proceduralBridges(), "extrasFor keeps full bridges on v0");

        SkillGraphSnapshot reopened = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, loaded.treeDraw().draw(),
                limits, GeneratedTree.layoutFor(loaded.treeLayout(), LayoutOverrides.EMPTY), GeneratedTree.extrasFor(loaded))
                .graph().orElseThrow();
        scenario.same(oldGraph.fingerprint(), reopened.fingerprint(), "reopened old graph unchanged");
        String crossingKey = endpointKey(purchased.bridge());
        scenario.check(reopened.connections().stream().anyMatch(conn -> endpointKey(conn).equals(crossingKey)),
                "purchased crossing preserved");

        Reconciler.Report recon = Reconciler.reconcile(state, reopened, Map.of());
        scenario.check(!recon.changed() && recon.removed().isEmpty(), "reconcile keeps old allocations");
        scenario.same(allocationsBefore, state.allocations(), "allocations preserved");
        scenario.same(pointsBefore, state.availablePoints(), "points preserved");
        scenario.check(state.ledgerHolds(), "ledger holds after reopen");

        int paidAcross = state.allocations().get(purchased.acrossNode()).paidCost();
        RefundService.Plan refund = RefundService.apply(reopened, state, purchased.acrossNode(), true);
        scenario.check(refund.ok(), "refund across preserved crossing works");
        scenario.same(paidAcross, refund.refund(), "refunded exact cost");
        scenario.check(!state.isAllocated(purchased.acrossNode()) && state.ledgerHolds(), "node refunded cleanly");

        byte[] payload = GraphCodec.encode(reopened);
        scenario.same(reopened.connections(), decodeGraph(payload).connections(), "first client agrees on connections");
        scenario.same(reopened.connections(), decodeGraph(payload).connections(), "second client agrees on connections");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void oldWorldKeepsPurchasedCrossing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            verifyOldWorldPurchase(scenario, catalog, WorldSkillData.SEEDED_LAYOUT, false);
            verifyOldWorldPurchase(scenario, catalog, WorldSkillData.SEEDED_LAYOUT, true);
            verifyOldWorldPurchase(scenario, catalog, WorldSkillData.LEGACY_LAYOUT, false);
        });
    }

    private static void writeHandTree(Path folder, HandTree tree) {
        try {
            for (Map.Entry<String, JsonObject> entry : HandTreeJson.files(tree).entrySet()) {
                Path target = folder.resolve(entry.getKey());
                Files.createDirectories(target.getParent());
                Files.writeString(target, PRETTY.toJson(entry.getValue()), StandardCharsets.UTF_8);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BRIDGE_WORLD_BATCH, timeoutTicks = 2400)
    public static void bridgeVersionSurvivesRestart(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            var registries = server.registryAccess();

            WorldSkillData brandNew = new WorldSkillData();
            scenario.same(WorldSkillData.BRIDGES_PENDING, brandNew.bridgeVersion(), "new WorldSkillData starts pending");
            scenario.same(WorldSkillData.OPEN_INNER_BRIDGES, GeneratedTree.bridgeVersionFor(brandNew, LayoutOverrides.EMPTY), "pending resolves v2");

            WorldSkillData emptyTag = WorldSkillData.loadFromTag(new CompoundTag(), registries);
            scenario.same(WorldSkillData.BRIDGES_PENDING, emptyTag.bridgeVersion(), "empty tag starts pending");
            emptyTag.setTreeExtras(false);
            emptyTag.setTreeSpecializations(false);
            scenario.same(WorldSkillData.OPEN_INNER_BRIDGES, GeneratedTree.bridgeVersionFor(emptyTag, LayoutOverrides.EMPTY),
                    "pending v2 independent of legendaries/specializations");

            CompoundTag legacyLayoutTag = new CompoundTag();
            legacyLayoutTag.putInt("tree_layout", WorldSkillData.LEGACY_LAYOUT);
            WorldSkillData legacyData = WorldSkillData.loadFromTag(legacyLayoutTag, registries);
            scenario.same(WorldSkillData.FULL_BRIDGES, legacyData.bridgeVersion(), "legacy tag without key loads v0");

            CompoundTag discardedDrawTag = new CompoundTag();
            discardedDrawTag.putString("tree_draw", OLD_DRAW);
            discardedDrawTag.putInt("tree_layout", WorldSkillData.SEEDED_LAYOUT);
            WorldSkillData discardedData = WorldSkillData.loadFromTag(discardedDrawTag, registries);
            scenario.same(WorldSkillData.FULL_BRIDGES, discardedData.bridgeVersion(), "discarded old draw loads v0");

            for (String origin : List.of("drawn", "default")) {
                CompoundTag originTag = new CompoundTag();
                originTag.putString("tree_origin", origin);
                WorldSkillData originData = WorldSkillData.loadFromTag(originTag, registries);
                scenario.same(WorldSkillData.FULL_BRIDGES, originData.bridgeVersion(), "old origin " + origin + " loads v0");
            }

            WorldSkillData explicitZero = new WorldSkillData();
            explicitZero.setBridgeVersion(WorldSkillData.FULL_BRIDGES);
            WorldSkillData reloadedZero = WorldSkillData.loadFromTag(explicitZero.save(new CompoundTag(), registries), registries);
            scenario.same(WorldSkillData.FULL_BRIDGES, reloadedZero.bridgeVersion(), "explicit v0 round trips");
            scenario.same(WorldSkillData.FULL_BRIDGES, GeneratedTree.bridgeVersionFor(reloadedZero, LayoutOverrides.EMPTY), "explicit v0 stays v0");

            WorldSkillData explicitOne = new WorldSkillData();
            explicitOne.setBridgeVersion(WorldSkillData.PAIRED_BRIDGES);
            WorldSkillData reloadedOne = WorldSkillData.loadFromTag(explicitOne.save(new CompoundTag(), registries), registries);
            scenario.same(WorldSkillData.PAIRED_BRIDGES, reloadedOne.bridgeVersion(), "explicit v1 round trips");

            LayoutOverrides pinsOnly = new LayoutOverrides(Map.of("celestialskilltree:arcanist/hub", new Vec2(10, 20)),
                    List.of(), List.of(), List.of());
            LayoutOverrides addedOnly = new LayoutOverrides(Map.of(),
                    List.of(new LayoutOverrides.Link("a:one", "a:two", "path")), List.of(), List.of());
            LayoutOverrides removedOnly = new LayoutOverrides(Map.of(), List.of(),
                    List.of(new LayoutOverrides.Pair("a:one", "a:two")), List.of());
            SkillNodeDefinition looseNode = new SkillNodeDefinition("celestialskilltree:loose_test", RealTree.TREE,
                    "celestialskilltree:arcanist", NodeType.MINOR, new Vec2(50, 50), "k", "d", "celestialskilltree:i",
                    "lesser", 1, 1, Requirements.NONE, List.of(), Set.of("minor"), "celestialskilltree:arcanist",
                    Optional.empty(), NodeTraits.NONE);
            LayoutOverrides looseOnly = new LayoutOverrides(Map.of(), List.of(), List.of(), List.of(looseNode));

            for (LayoutOverrides override : List.of(pinsOnly, addedOnly, removedOnly, looseOnly)) {
                scenario.same(WorldSkillData.FULL_BRIDGES, GeneratedTree.bridgeVersionFor(brandNew, override),
                        "pending world with override chooses v0");
                scenario.same(WorldSkillData.PAIRED_BRIDGES, GeneratedTree.bridgeVersionFor(reloadedOne, override),
                        "existing v1 world keeps v1 even with override");
            }

            Catalog catalog = RealTree.catalog(server, RealTree.NO_MODS);
            SkillGraphSnapshot v1Graph = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, TreeExtras.Bridges.PAIRED)).graph().orElseThrow();
            SkillConnection keptBridge = nonPortalBridges(v1Graph).getFirst();
            LayoutOverrides removeKept = new LayoutOverrides(Map.of(), List.of(),
                    List.of(new LayoutOverrides.Pair(keptBridge.a(), keptBridge.b())), List.of());
            ValidationReport overrideReport = new ValidationReport();
            SkillGraphSnapshot overridden = LayoutApplier.apply(v1Graph, removeKept, overrideReport);
            scenario.check(!overrideReport.hasErrors(), "removing one kept bridge is valid");
            scenario.check(overridden.connections().stream().noneMatch(c -> endpointKey(c).equals(endpointKey(keptBridge))),
                    "author removal prevails on v1 graph");
            scenario.same(nonPortalBridges(v1Graph).size() - 1, nonPortalBridges(overridden).size(),
                    "v1 removals preserved alongside author removal");

            HandTree hand = HandTreeConversion.fromGraph(v1Graph, TreeFolder.catalogFiles(server.getResourceManager()));
            SkillGraphSnapshot manual = HandTreeAssembler.assemble(hand, McKnownIds.INSTANCE, new ValidationReport()).orElseThrow();
            scenario.same(v1Graph.connections().size(), manual.connections().size(), "hand tree copies only existing connections");
            scenario.same(nonPortalBridges(v1Graph).size(), nonPortalBridges(manual).size(), "hand tree restores no removed bridges");

            WorldSkillData data = WorldSkillData.of(server);
            SavedWorld saved = SavedWorld.capture(data);
            try {
                data.setTreeOrigin(TreeOrigin.DRAWN);
                data.setTreeLayout(WorldSkillData.SEEDED_LAYOUT);
                data.setTreeExtras(false);
                data.setTreeSpecializations(false);
                data.setBridgeVersion(WorldSkillData.FULL_BRIDGES);
                data.setTreeDraw(TreeDraw.EMPTY);
                GeneratedTree.generateFor(server);
                SkillGraphSnapshot v0Before = SkillTreeManager.graph().orElseThrow();
                int fullBridgesCount = nonPortalBridges(v0Before).size();
                scenario.same(WorldSkillData.FULL_BRIDGES, data.bridgeVersion(), "v0 stays v0 after generateFor");

                GeneratedTree.generateFor(server);
                scenario.same(v0Before.fingerprint(), SkillTreeManager.graph().orElseThrow().fingerprint(), "v0 reload stable");

                CommandSourceStack owner = server.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                server.getCommands().performPrefixedCommand(owner, "celestialskilltree legendaries confirm");
                scenario.check(data.treeExtras(), "legendaries enabled");
                scenario.same(WorldSkillData.FULL_BRIDGES, data.bridgeVersion(), "legendaries command does not change bridge version");
                scenario.same(fullBridgesCount, nonPortalBridges(SkillTreeManager.graph().orElseThrow()).size(),
                        "legendaries command keeps full bridges on v0 world");

                GeneratedTree.regenerateFor(server);
                scenario.same(WorldSkillData.OPEN_INNER_BRIDGES, data.bridgeVersion(), "regenerateFor re-evaluates to v2");
                SkillGraphSnapshot regenerated = SkillTreeManager.graph().orElseThrow();
                checkOpenInner(scenario, regenerated);

                GeneratedTree.generateFor(server);
                scenario.same(WorldSkillData.OPEN_INNER_BRIDGES, data.bridgeVersion(), "v2 stays v2 after reload");
                scenario.same(regenerated.fingerprint(), SkillTreeManager.graph().orElseThrow().fingerprint(), "v2 reload identical");

                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());
                data.setTreeOrigin(TreeOrigin.UNDECIDED);
                data.setBridgeVersion(WorldSkillData.BRIDGES_PENDING);
                GeneratedTree.generateFor(server);
                scenario.same(TreeOrigin.DEFAULT, data.treeOrigin(), "manual default tree adopted");
                scenario.same(WorldSkillData.BRIDGES_PENDING, data.bridgeVersion(), "manual default tree does not pin procedural bridge version");
                scenario.same(1, SkillTreeManager.graph().orElseThrow().nodes().size(), "manual default tree untouched");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                saved.restore(data, server);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BRIDGE_WORLD_BATCH, timeoutTicks = 2400)
    public static void previewDoesNotPinVersion(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            SavedWorld saved = SavedWorld.capture(data);
            Catalog catalog = RealTree.loaded(server);
            boolean restored = false;
            try {
                data.setTreeOrigin(TreeOrigin.UNDECIDED);
                data.setTreeLayout(WorldSkillData.SEEDED_LAYOUT);
                data.setTreeExtras(true);
                data.setTreeSpecializations(false);
                data.setTreeDraw(TreeDraw.EMPTY);
                data.setBridgeVersion(WorldSkillData.BRIDGES_PENDING);

                GraphParser.Outcome previewOne = GeneratedTree.trial(server, catalog, new ValidationReport(),
                        LayoutOverrides.EMPTY, new ValidationReport());
                GraphParser.Outcome previewTwo = GeneratedTree.trial(server, catalog, new ValidationReport(),
                        LayoutOverrides.EMPTY, new ValidationReport());
                SkillGraphSnapshot p1 = previewOne.snapshot().orElseThrow();
                SkillGraphSnapshot p2 = previewTwo.snapshot().orElseThrow();
                scenario.same(p1.fingerprint(), p2.fingerprint(), "two previews produce identical v2 graph");
                checkOpenInner(scenario, p1);
                scenario.same(WorldSkillData.BRIDGES_PENDING, data.bridgeVersion(), "two previews keep bridge version pending");
                scenario.same(TreeOrigin.UNDECIDED, data.treeOrigin(), "preview keeps origin undecided");
                scenario.same(TreeDraw.EMPTY, data.treeDraw().draw(), "preview does not save draw");

                LayoutOverrides pinOverride = new LayoutOverrides(Map.of(p1.roots().getFirst(), new Vec2(10, 10)),
                        List.of(), List.of(), List.of());
                GraphParser.Outcome pinnedPreview = GeneratedTree.trial(server, catalog, new ValidationReport(),
                        pinOverride, new ValidationReport());
                SkillGraphSnapshot pinnedGraph = pinnedPreview.snapshot().orElseThrow();
                scenario.check(nonPortalBridges(pinnedGraph).size() > nonPortalBridges(p1).size(),
                        "preview with pin override chooses v0 full bridges");
                scenario.same(WorldSkillData.BRIDGES_PENDING, data.bridgeVersion(), "pinned preview keeps version pending");

                Catalog emptyCatalog = new Catalog(Map.of(), Map.of(), Map.of(), Map.of(), TreeRules.DEFAULT);
                GraphParser.Outcome invalidPreview = GeneratedTree.trial(server, emptyCatalog, new ValidationReport(),
                        LayoutOverrides.EMPTY, new ValidationReport());
                scenario.check(invalidPreview.snapshot().isEmpty() && invalidPreview.report().hasErrors(), "empty catalog fails");
                scenario.same(WorldSkillData.BRIDGES_PENDING, data.bridgeVersion(), "invalid preview keeps version pending");

                Consumer<SkillEvents.CatalogLoading> breakCatalog = event ->
                        event.getCatalog().rules(JsonParser.parseString("{\"min_themes_for_own_class\":32}"));
                NeoForge.EVENT_BUS.addListener(SkillEvents.CatalogLoading.class, breakCatalog);
                restored = true;
                TreeFolderGameTests.whenDone(scenario, TreeFolder.reload(server), () -> {
                    NeoForge.EVENT_BUS.unregister(breakCatalog);
                    try {
                        scenario.same(WorldSkillData.BRIDGES_PENDING, data.bridgeVersion(),
                                "invalid real generation does not pin bridge version");
                        scenario.same(TreeDraw.EMPTY, data.treeDraw().draw(), "invalid generation does not persist draw");
                    } catch (RuntimeException failure) {
                        saved.restore(data, server);
                        throw failure;
                    }
                    TreeFolderGameTests.whenDone(scenario, TreeFolder.reload(server), () -> {
                        try {
                            scenario.same(WorldSkillData.OPEN_INNER_BRIDGES, data.bridgeVersion(),
                                    "subsequent valid generation pins bridge version to v2");
                        } finally {
                            saved.restore(data, server);
                        }
                    });
                });
            } finally {
                if (!restored) {
                    saved.restore(data, server);
                }
            }
        });
    }
}
