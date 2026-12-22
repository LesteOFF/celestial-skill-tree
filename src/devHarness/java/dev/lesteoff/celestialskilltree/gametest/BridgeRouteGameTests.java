package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.ClassPool;
import dev.lesteoff.celestialskilltree.generation.ClassShape;
import dev.lesteoff.celestialskilltree.generation.ProceduralBridges;
import dev.lesteoff.celestialskilltree.generation.ShapeRequest;
import dev.lesteoff.celestialskilltree.generation.Slot;
import dev.lesteoff.celestialskilltree.generation.SpecializationDraw;
import dev.lesteoff.celestialskilltree.generation.SpecializationMetrics;
import dev.lesteoff.celestialskilltree.generation.SpecializationPass;
import dev.lesteoff.celestialskilltree.generation.SpecializationPicker;
import dev.lesteoff.celestialskilltree.generation.SpecializationProfile;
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
import dev.lesteoff.celestialskilltree.graph.GraphValidator;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
public final class BridgeRouteGameTests {
    private static final long SAMPLE_SEED = 8_472_931L;
    private static final int SKILLS = 120;
    private static final int KEYSTONES = 5;
    private static final int[] MOONS_BY_TIER = {2, 4, 2};
    private static final int ARC_NOTABLES = 10;
    private static final int CROWDED_ARC_NOTABLES = 30;
    private static final List<String> REFERENCE_SEEDS = List.of("Velthorn", "Frostspire", "8472931", "Emberveil", "630184");

    private BridgeRouteGameTests() {
    }

    static Map<String, Integer> costs(SkillGraphSnapshot graph, String rootId, Collection<String> targets) {
        PlayerSkillState state = new PlayerSkillState();
        state.grantForEditor(rootId, true);
        return PathFinder.validCosts(graph, state, targets);
    }

    private static Catalog withoutPortals(Catalog base) {
        TreeRules r = base.rules();
        TreeRules noPortals = new TreeRules(r.nodesPerClass(), r.maxClasses(), r.minThemesForOwnClass(),
                r.maxCopiesPerSkill(), r.varyBySeed(), false, r.maxSpecializedCopies());
        return new Catalog(base.classes(), base.themes(), base.keystones(), base.legendaries(), noPortals, base.specializations());
    }

    private static UnaryOperator<SkillGraphSnapshot> effectivePricer() {
        Map<NodeType, Integer> overrides = SkillTreeReloadListener.costOverrides();
        return graph -> SkillTreeManager.withCostOverrides(graph, overrides);
    }

    private static List<SkillConnection> nonPortalBridges(SkillGraphSnapshot graph) {
        return graph.connections().stream()
                .filter(connection -> connection.bridge() && !connection.isPortal())
                .toList();
    }

    private static String endpointKey(SkillConnection connection) {
        return connection.a().compareTo(connection.b()) < 0
                ? connection.a() + "|" + connection.b()
                : connection.b() + "|" + connection.a();
    }

    private static List<Sector> classSectors(SkillGraphSnapshot graph) {
        return graph.sectors().stream().filter(sector -> !sector.isRootless()).toList();
    }

    private static List<String> minorNodesIn(SkillGraphSnapshot graph, String sectorId) {
        return graph.nodes().values().stream()
                .filter(node -> node.sector().equals(sectorId) && node.type() == NodeType.MINOR)
                .map(SkillNodeDefinition::id)
                .sorted()
                .toList();
    }

    private static List<String> slotHubConnectivityErrors(TreeShape shape) {
        if (shape.classes().isEmpty()) {
            return List.of();
        }
        List<LayoutRules.Edge> edges = shape.links().stream()
                .filter(link -> link.kind() == LinkKind.PATH || link.kind() == LinkKind.RING || link.kind() == LinkKind.BRIDGE)
                .map(link -> new LayoutRules.Edge(link.a(), link.b()))
                .toList();
        String startHub = shape.classes().getFirst().hub().key();
        Set<String> reached = LayoutRules.reachable(startHub, edges);
        List<String> errors = new ArrayList<>();
        for (ClassShape sector : shape.classes()) {
            if (!reached.contains(sector.hub().key())) {
                errors.add("hub " + sector.hub().key() + " unreachable from " + startHub);
            }
        }
        return errors;
    }

    private static List<String> neighborIsolationErrors(SkillGraphSnapshot baseGraph, SkillGraphSnapshot candidateGraph) {
        List<Sector> sectors = classSectors(baseGraph);
        int count = sectors.size();
        List<String> errors = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            Sector origin = sectors.get(index);
            for (int delta : new int[]{1, count - 1}) {
                Sector neighbour = sectors.get((index + delta) % count);
                List<String> targets = minorNodesIn(baseGraph, neighbour.id());
                Map<String, Integer> baseCosts = costs(baseGraph, origin.root(), targets);
                if (baseCosts.isEmpty()) {
                    continue;
                }
                Map<String, Integer> candidateCosts = costs(candidateGraph, origin.root(), targets);
                if (candidateCosts.isEmpty()) {
                    errors.add(origin.id() + " -> " + neighbour.id() + ": no purchasable minor entry (base had " + baseCosts.size() + ")");
                    continue;
                }
                PlayerSkillState state = new PlayerSkillState();
                state.grantForEditor(origin.root(), true);
                for (String target : baseCosts.keySet()) {
                    if (!candidateCosts.containsKey(target)) {
                        String detail = PathFinder.route(candidateGraph, state, List.of(), target)
                                .map(route -> route.valid() ? "valid" : "invalid:" + route.unresolved())
                                .orElse("no_path");
                        errors.add(origin.id() + " -> " + target + ": lost reachability (" + detail + ")");
                    }
                }
            }
        }
        return errors;
    }

    private static TreeShape isolatedControlShape(long seed) {
        List<ShapeRequest.ClassBudget> budgets = new ArrayList<>(Collections.nCopies(7,
                new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, ARC_NOTABLES, 0)));
        budgets.set(0, new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, CROWDED_ARC_NOTABLES, 0));
        TreeShape full = TreeShapeGenerator.generate(
                new ShapeRequest(budgets, false, ShapeRequest.AUTOMATIC_LEVELS, ShapeRequest.NO_CAP, TreeLayout.SEEDED), seed);
        Set<String> sectorZeroSlots = full.classes().getFirst().slots().stream().map(Slot::key).collect(Collectors.toSet());
        List<Link> withoutZeroBridges = full.links().stream()
                .filter(link -> link.kind() != LinkKind.BRIDGE
                        || (!sectorZeroSlots.contains(link.a()) && !sectorZeroSlots.contains(link.b())))
                .toList();
        return new TreeShape(full.classes(), withoutZeroBridges);
    }

    private static SkillGraphSnapshot isolateFirstSector(SkillGraphSnapshot graph) {
        String isolatedSector = classSectors(graph).getFirst().id();
        List<SkillConnection> kept = graph.connections().stream()
                .filter(conn -> !conn.bridge()
                        || (!graph.nodes().get(conn.a()).sector().equals(isolatedSector)
                                && !graph.nodes().get(conn.b()).sector().equals(isolatedSector)))
                .toList();
        return new SkillGraphSnapshot(graph.treeId(), graph.nodes().values(), kept, graph.sectors(),
                List.copyOf(graph.exclusiveGroups().values()), graph.startView(), graph.images());
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void neighboursAreReachableWithoutPortals(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog noPortals = withoutPortals(RealTree.catalog(scenario.server(), RealTree.NO_MODS));
            UnaryOperator<SkillGraphSnapshot> price = effectivePricer();
            for (long seed : List.of(0L, SAMPLE_SEED, 630_184L)) {
                TreeGenerator.Result full = TreeGenerator.generate(RealTree.TREE, noPortals, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false), price);
                TreeGenerator.Result bridged = TreeGenerator.generate(RealTree.TREE, noPortals, seed, full.draw(),
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, true), price);
                SkillGraphSnapshot fullGraph = full.graph().orElseThrow();
                SkillGraphSnapshot bridgedGraph = bridged.graph().orElseThrow();

                scenario.check(!new GraphValidator().validate(bridgedGraph).hasErrors(), "GraphValidator clean for seed " + seed);
                scenario.check(bridgedGraph.connections().stream().noneMatch(SkillConnection::isPortal), "portals disabled");
                List<String> isolation = neighborIsolationErrors(fullGraph, bridgedGraph);
                scenario.check(isolation.isEmpty(), "seed " + seed + " neighbor reachability: " + isolation);

                List<ShapeRequest.ClassBudget> budgets = new ArrayList<>(Collections.nCopies(7,
                        new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, ARC_NOTABLES, 0)));
                budgets.set(0, new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, CROWDED_ARC_NOTABLES, 0));
                TreeShape shape = ProceduralBridges.apply(TreeShapeGenerator.generate(
                        new ShapeRequest(budgets, false, ShapeRequest.AUTOMATIC_LEVELS, ShapeRequest.NO_CAP, TreeLayout.SEEDED), seed), seed, TreeExtras.Bridges.OPEN_INNER);
                List<String> hubErrors = slotHubConnectivityErrors(shape);
                scenario.check(hubErrors.isEmpty(), "seed " + seed + " slot hubs connected: " + hubErrors);
            }

            TreeShape isolatedShape = isolatedControlShape(SAMPLE_SEED);
            List<String> expectedSlotFailure = slotHubConnectivityErrors(isolatedShape);
            scenario.check(!expectedSlotFailure.isEmpty(), "negative control detects isolated sector in slot graph");

            SkillGraphSnapshot sampleFull = TreeGenerator.generate(RealTree.TREE, noPortals, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false), price).graph().orElseThrow();
            SkillGraphSnapshot isolatedGraph = isolateFirstSector(sampleFull);
            List<String> expectedPurchaseFailure = neighborIsolationErrors(sampleFull, isolatedGraph);
            scenario.check(!expectedPurchaseFailure.isEmpty(), "negative control detects isolated sector in purchase graph");
        });
    }

    private static boolean routeUsesEdge(List<String> newNodes, String rootId, String u, String v) {
        String previous = rootId;
        for (String node : newNodes) {
            if ((previous.equals(u) && node.equals(v)) || (previous.equals(v) && node.equals(u))) {
                return true;
            }
            previous = node;
        }
        return false;
    }

    private static boolean canConfirmRoute(SkillGraphSnapshot graph, String rootId, PathFinder.Route route) {
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, Math.max(500, route.cost() + 100), Math.max(1000, route.cost() + 200), false);
        if (!AllocationService.confirm(graph, state, List.of(rootId)).ok()) {
            return false;
        }
        return AllocationService.confirm(graph, state, route.newNodes()).ok();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void removedCrossingChangesARealRoute(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            UnaryOperator<SkillGraphSnapshot> price = effectivePricer();
            TreeGenerator.Result full = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false), price);
            TreeGenerator.Result bridged = TreeGenerator.generate(RealTree.TREE, catalog, SAMPLE_SEED, full.draw(),
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, true), price);
            SkillGraphSnapshot fullGraph = price.apply(full.graph().orElseThrow());
            SkillGraphSnapshot bridgedGraph = price.apply(bridged.graph().orElseThrow());

            Set<String> keptKeys = bridgedGraph.connections().stream()
                    .map(BridgeRouteGameTests::endpointKey)
                    .collect(Collectors.toSet());
            List<SkillConnection> removedBridges = nonPortalBridges(fullGraph).stream()
                    .filter(conn -> !keptKeys.contains(endpointKey(conn)))
                    .toList();
            scenario.check(!removedBridges.isEmpty(), "bridges removed");

            boolean verifiedBothDirections = false;
            for (SkillConnection removed : removedBridges) {
                String a = removed.a();
                String b = removed.b();
                String rootA = fullGraph.nodes().get(a).sector() + "/hub";
                String rootB = fullGraph.nodes().get(b).sector() + "/hub";

                PlayerSkillState stateA = new PlayerSkillState();
                stateA.grantForEditor(rootA, true);
                Optional<PathFinder.Route> oldAtoB = PathFinder.route(fullGraph, stateA, List.of(), b);

                PlayerSkillState stateB = new PlayerSkillState();
                stateB.grantForEditor(rootB, true);
                Optional<PathFinder.Route> oldBtoA = PathFinder.route(fullGraph, stateB, List.of(), a);

                if (oldAtoB.isPresent() && oldAtoB.get().valid() && routeUsesEdge(oldAtoB.get().newNodes(), rootA, a, b)
                        && oldBtoA.isPresent() && oldBtoA.get().valid() && routeUsesEdge(oldBtoA.get().newNodes(), rootB, a, b)) {
                    PathFinder.Route newAtoB = PathFinder.route(bridgedGraph, stateA, List.of(), b).orElseThrow();
                    PathFinder.Route newBtoA = PathFinder.route(bridgedGraph, stateB, List.of(), a).orElseThrow();

                    scenario.check(newAtoB.valid() && newBtoA.valid(), "detour routes valid in both directions");
                    scenario.check(!routeUsesEdge(newAtoB.newNodes(), rootA, a, b), "A->B avoids removed bridge");
                    scenario.check(!routeUsesEdge(newBtoA.newNodes(), rootB, a, b), "B->A avoids removed bridge");
                    scenario.check(!newAtoB.newNodes().equals(oldAtoB.get().newNodes()), "A->B path changed");
                    scenario.check(!newBtoA.newNodes().equals(oldBtoA.get().newNodes()), "B->A path changed");
                    scenario.check(newAtoB.cost() >= oldAtoB.get().cost(), "A->B cost did not drop when edge removed");
                    scenario.check(newBtoA.cost() >= oldBtoA.get().cost(), "B->A cost did not drop when edge removed");
                    scenario.check(canConfirmRoute(bridgedGraph, rootA, newAtoB), "A->B purchasable");
                    scenario.check(canConfirmRoute(bridgedGraph, rootB, newBtoA), "B->A purchasable");

                    CelestialSkillTree.LOGGER.info("[bridge route] {} -> {} cost {}->{} steps {}->{} | {} -> {} cost {}->{} steps {}->{}",
                            rootA, b, oldAtoB.get().cost(), newAtoB.cost(), oldAtoB.get().newNodes().size(), newAtoB.newNodes().size(),
                            rootB, a, oldBtoA.get().cost(), newBtoA.cost(), oldBtoA.get().newNodes().size(), newBtoA.newNodes().size());
                    verifiedBothDirections = true;
                    break;
                }
            }
            scenario.check(verifiedBothDirections, "found removed bridge with real two-way detour");
        });
    }

    private static List<String> bridgePositions(SkillGraphSnapshot graph) {
        return nonPortalBridges(graph).stream()
                .map(edge -> graph.nodes().get(edge.a()).position() + "/" + graph.nodes().get(edge.b()).position())
                .sorted()
                .toList();
    }

    private static Map<String, Integer> notableCostsIn(SkillGraphSnapshot graph, String sectorId) {
        String root = sectorId + "/hub";
        List<String> notables = graph.nodes().values().stream()
                .filter(node -> node.sector().equals(sectorId) && node.type() == NodeType.NOTABLE)
                .map(SkillNodeDefinition::id)
                .toList();
        return costs(graph, root, notables);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void specializationsUsePlayableShape(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            UnaryOperator<SkillGraphSnapshot> basePrice = effectivePricer();
            boolean sawAccepted = false;
            boolean sawColonist = false;
            for (String seedName : REFERENCE_SEEDS) {
                long seed = WorldOptions.parseSeed(seedName).orElseThrow();
                List<SkillGraphSnapshot> evaluated = new ArrayList<>();
                UnaryOperator<SkillGraphSnapshot> capture = graph -> {
                    SkillGraphSnapshot priced = basePrice.apply(graph);
                    evaluated.add(priced);
                    return priced;
                };
                TreeExtras allFour = new TreeExtras(true, true, true, true);
                TreeGenerator.Result generated = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, allFour, capture);
                SkillGraphSnapshot finalGraph = basePrice.apply(generated.graph().orElseThrow());
                scenario.check(!new GraphValidator().validate(finalGraph).hasErrors(), "valid specialized v2 graph " + seedName);
                scenario.check(!evaluated.isEmpty(), "SpecializationPass evaluated playable shape");
                SkillGraphSnapshot covered = evaluated.getFirst();
                scenario.same(bridgePositions(covered), bridgePositions(finalGraph), "covered baseline shares v2 bridge mask");

                Map<String, ClassPool> poolById = new HashMap<>();
                ClassPool.select(catalog).forEach(pool -> poolById.put(pool.definition().id(), pool));

                for (Map.Entry<String, SpecializationDraw> entry : generated.draw().specializations().entrySet()) {
                    sawAccepted = true;
                    String sectorId = entry.getKey();
                    boolean isFarmer = sectorId.endsWith(":colonist");
                    if (isFarmer) {
                        sawColonist = true;
                    }
                    ClassPool pool = poolById.get(sectorId);
                    SpecializationProfile picked = SpecializationPicker.pick(pool, catalog, seed).orElseThrow();
                    scenario.same(picked.id(), entry.getValue().profileId(), "profile matches picker");

                    String root = sectorId + "/hub";
                    Set<String> minorsBefore = SpecializationMetrics.minorIds(covered, sectorId, picked.themes());
                    Set<String> minorsAfter = SpecializationMetrics.minorIds(finalGraph, sectorId, picked.themes());
                    Set<String> notables = SpecializationMetrics.notableIds(picked.notables().orElseThrow());
                    SpecializationMetrics beforeMetrics = SpecializationMetrics.measure(covered, root, minorsBefore, notables);
                    SpecializationMetrics afterMetrics = SpecializationMetrics.measure(finalGraph, root, minorsAfter, notables);
                    scenario.check(afterMetrics.improves(beforeMetrics, isFarmer),
                            seedName + " " + sectorId + " improves under playable v2 mask: " + beforeMetrics + " -> " + afterMetrics);

                    List<Set<String>> alternatives = SpecializationPicker.eligible(pool, catalog).stream()
                            .filter(other -> !other.id().equals(picked.id()))
                            .map(other -> SpecializationMetrics.notableIds(other.notables().orElseThrow()))
                            .toList();
                    Map<String, Integer> notableBefore = notableCostsIn(covered, sectorId);
                    Map<String, Integer> notableAfter = notableCostsIn(finalGraph, sectorId);
                    scenario.check(SpecializationPass.preserves(notableBefore, notableAfter, alternatives),
                            seedName + " " + sectorId + " preserves 15-point alternative window");
                }

                SkillGraphSnapshot reopened = basePrice.apply(TreeGenerator.generate(RealTree.TREE, catalog, seed, generated.draw(),
                        TreeLimits.NONE, TreeLayout.SEEDED, allFour, basePrice).graph().orElseThrow());
                scenario.same(finalGraph.sectors(), reopened.sectors(), seedName + " reopened highlights");
                scenario.same(finalGraph.connections(), reopened.connections(), seedName + " reopened connections");
                scenario.same(finalGraph.fingerprint(), reopened.fingerprint(), seedName + " reopened fingerprint");
            }
            scenario.check(sawAccepted, "at least one specialization accepted across reference seeds");
            CelestialSkillTree.LOGGER.info("[bridge spec] verified playable shape specializations (colonistAccepted={})", sawColonist);
        });
    }

    private record DetourRecord(String origin, String dest, String borderRings, String targetId, NodeType nodeType,
                                int costBefore, int costAfter, int stepsBefore, int stepsAfter, boolean validPurchase) {
        int delta() {
            return costAfter - costBefore;
        }
    }

    private static String shortSector(String sectorId) {
        int sep = sectorId.indexOf(':');
        return sep >= 0 ? sectorId.substring(sep + 1) : sectorId;
    }

    static double bridgeRadius(SkillGraphSnapshot graph, SkillConnection conn) {
        var a = graph.nodes().get(conn.a()).position();
        var b = graph.nodes().get(conn.b()).position();
        return (Math.hypot(a.x(), a.y()) + Math.hypot(b.x(), b.y())) / 2.0;
    }

    private static Map<String, List<Integer>> openRingsByBorder(SkillGraphSnapshot baseGraph, SkillGraphSnapshot bridgedGraph) {
        List<Sector> sectors = classSectors(baseGraph);
        int count = sectors.size();
        Set<String> keptKeys = bridgedGraph.connections().stream()
                .map(BridgeRouteGameTests::endpointKey)
                .collect(Collectors.toSet());
        Map<String, List<Integer>> result = new LinkedHashMap<>();
        for (int index = 0; index < count; index++) {
            String from = sectors.get(index).id();
            String to = sectors.get((index + 1) % count).id();
            List<SkillConnection> borderBridges = nonPortalBridges(baseGraph).stream()
                    .filter(conn -> joinsSectors(baseGraph, conn, from, to))
                    .sorted(Comparator.comparingDouble(conn -> bridgeRadius(baseGraph, conn)))
                    .toList();
            List<Integer> open = new ArrayList<>();
            for (int ring = 0; ring < borderBridges.size(); ring++) {
                if (keptKeys.contains(endpointKey(borderBridges.get(ring)))) {
                    open.add(ring + 1);
                }
            }
            result.put(shortSector(from) + "->" + shortSector(to), List.copyOf(open));
        }
        return result;
    }

    private static boolean joinsSectors(SkillGraphSnapshot graph, SkillConnection conn, String first, String second) {
        String a = graph.nodes().get(conn.a()).sector();
        String b = graph.nodes().get(conn.b()).sector();
        return (a.equals(first) && b.equals(second)) || (a.equals(second) && b.equals(first));
    }

    private static List<String> adjacentTargetsIn(SkillGraphSnapshot graph, String sectorId) {
        return graph.nodes().values().stream()
                .filter(node -> node.sector().equals(sectorId)
                        && (node.type() == NodeType.MINOR
                                || (node.type() == NodeType.NOTABLE && !node.traits().amplifiesNeighbours())))
                .map(SkillNodeDefinition::id)
                .sorted()
                .toList();
    }

    private static String ringsLabelForPair(Map<String, List<Integer>> openByBorder, String fromId, String toId) {
        String forward = shortSector(fromId) + "->" + shortSector(toId);
        if (openByBorder.containsKey(forward)) {
            return openByBorder.get(forward).toString();
        }
        String reverse = shortSector(toId) + "->" + shortSector(fromId);
        return openByBorder.getOrDefault(reverse, List.of()).toString();
    }

    private static DetourRecord measureDetour(SkillGraphSnapshot baseGraph, SkillGraphSnapshot bridgedGraph,
                                              Sector origin, Sector dest, String borderRings, String targetId) {
        PlayerSkillState state = new PlayerSkillState();
        state.grantForEditor(origin.root(), true);
        Optional<PathFinder.Route> beforeOpt = PathFinder.route(baseGraph, state, List.of(), targetId);
        Optional<PathFinder.Route> afterOpt = PathFinder.route(bridgedGraph, state, List.of(), targetId);
        if (beforeOpt.isEmpty() || !beforeOpt.get().valid() || afterOpt.isEmpty() || !afterOpt.get().valid()) {
            return null;
        }
        PathFinder.Route before = beforeOpt.get();
        PathFinder.Route after = afterOpt.get();
        if (before.newNodes().equals(after.newNodes())) {
            return null;
        }
        boolean validBuy = canConfirmRoute(bridgedGraph, origin.root(), after);
        NodeType type = baseGraph.nodes().get(targetId).type();
        return new DetourRecord(shortSector(origin.id()), shortSector(dest.id()), borderRings, targetId, type,
                before.cost(), after.cost(), before.newNodes().size(), after.newNodes().size(), validBuy);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 2400)
    public static void referenceSeedsShowBridgeDetours(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            Catalog noPortals = withoutPortals(catalog);
            UnaryOperator<SkillGraphSnapshot> price = effectivePricer();

            Set<String> distinctMasks = new HashSet<>();
            int totalChangedRoutes = 0;

            for (String seedName : REFERENCE_SEEDS) {
                long seed = WorldOptions.parseSeed(seedName).orElseThrow();
                TreeGenerator.Result base = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false), price);
                TreeGenerator.Result frozen = TreeGenerator.generate(RealTree.TREE, catalog, seed, base.draw(),
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, true), price);
                TreeGenerator.Result v0Spec = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, true, false), price);
                TreeGenerator.Result integrated = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, true, true), price);
                TreeGenerator.Result repeatFresh = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, true, true), price);
                TreeGenerator.Result repeatSaved = TreeGenerator.generate(RealTree.TREE, catalog, seed, integrated.draw(),
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, true, true), price);

                SkillGraphSnapshot baseGraph = price.apply(base.graph().orElseThrow());
                SkillGraphSnapshot frozenGraph = price.apply(frozen.graph().orElseThrow());
                SkillGraphSnapshot integratedGraph = price.apply(integrated.graph().orElseThrow());

                scenario.same(base.draw(), frozen.draw(), seedName + " frozen draw identical");
                scenario.same(integrated.draw(), repeatFresh.draw(), seedName + " deterministic integrated draw");
                scenario.same(integratedGraph.fingerprint(), price.apply(repeatFresh.graph().orElseThrow()).fingerprint(),
                        seedName + " deterministic integrated graph");
                scenario.same(integrated.draw(), repeatSaved.draw(), seedName + " reopened integrated draw");
                scenario.same(integratedGraph.fingerprint(), price.apply(repeatSaved.graph().orElseThrow()).fingerprint(),
                        seedName + " reopened integrated graph");

                TreeGenerator.Result noPortalFull = TreeGenerator.generate(RealTree.TREE, noPortals, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, false), price);
                TreeGenerator.Result noPortalV2 = TreeGenerator.generate(RealTree.TREE, noPortals, seed, noPortalFull.draw(),
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true, false, true), price);
                SkillGraphSnapshot noPortalV2Graph = price.apply(noPortalV2.graph().orElseThrow());
                scenario.check(!new GraphValidator().validate(noPortalV2Graph).hasErrors(), seedName + " valid without portals");
                List<String> noPortalErrors = neighborIsolationErrors(price.apply(noPortalFull.graph().orElseThrow()), noPortalV2Graph);
                scenario.check(noPortalErrors.isEmpty(), seedName + " connected without portals: " + noPortalErrors);

                int bridgesBefore = nonPortalBridges(baseGraph).size();
                int bridgesAfter = nonPortalBridges(frozenGraph).size();
                long portalsBefore = baseGraph.connections().stream().filter(SkillConnection::isPortal).count();
                long portalsAfter = frozenGraph.connections().stream().filter(SkillConnection::isPortal).count();
                scenario.same(portalsBefore, portalsAfter, seedName + " portals preserved");

                Map<String, List<Integer>> openByBorder = openRingsByBorder(baseGraph, frozenGraph);
                scenario.check(openByBorder.values().stream().allMatch(rings -> rings.contains(1)), "inner bridges open");
                distinctMasks.add(openByBorder.values().toString());

                List<Sector> sectors = classSectors(baseGraph);
                int sectorCount = sectors.size();
                Set<String> keptKeys = frozenGraph.connections().stream()
                        .map(BridgeRouteGameTests::endpointKey)
                        .collect(Collectors.toSet());

                int targetsMeasured = 0;
                int higherCostCount = 0;
                int lostCount = 0;
                DetourRecord worst = null;
                List<DetourRecord> examples = new ArrayList<>();

                for (int index = 0; index < sectorCount; index++) {
                    Sector origin = sectors.get(index);
                    for (int delta : new int[]{1, sectorCount - 1}) {
                        Sector dest = sectors.get((index + delta) % sectorCount);
                        String borderRings = ringsLabelForPair(openByBorder, origin.id(), dest.id());
                        List<String> targets = adjacentTargetsIn(baseGraph, dest.id());
                        Map<String, Integer> beforeCosts = costs(baseGraph, origin.root(), targets);
                        Map<String, Integer> afterCosts = costs(frozenGraph, origin.root(), targets);
                        targetsMeasured += beforeCosts.size();

                        for (Map.Entry<String, Integer> entry : beforeCosts.entrySet()) {
                            String targetId = entry.getKey();
                            int costBefore = entry.getValue();
                            Integer costAfter = afterCosts.get(targetId);
                            if (costAfter == null) {
                                lostCount++;
                                PlayerSkillState state = new PlayerSkillState();
                                state.grantForEditor(origin.root(), true);
                                String reason = PathFinder.route(frozenGraph, state, List.of(), targetId)
                                        .map(route -> route.valid() ? "valid" : route.unresolved().toString())
                                        .orElse("no_path");
                                CelestialSkillTree.LOGGER.warn("BRIDGE_LOST_TARGET seed={} {}->{} target={} before={} reason={}",
                                        seedName, shortSector(origin.id()), shortSector(dest.id()), targetId, costBefore, reason);
                                continue;
                            }
                            if (costAfter > costBefore) {
                                higherCostCount++;
                                int diff = costAfter - costBefore;
                                if (worst == null || diff > worst.delta()) {
                                    DetourRecord measured = measureDetour(baseGraph, frozenGraph, origin, dest, borderRings, targetId);
                                    if (measured != null) {
                                        worst = measured;
                                    }
                                }
                            }
                        }

                        List<SkillConnection> removedOnBorder = nonPortalBridges(baseGraph).stream()
                                .filter(conn -> joinsSectors(baseGraph, conn, origin.id(), dest.id())
                                        && !keptKeys.contains(endpointKey(conn)))
                                .toList();
                        for (SkillConnection removed : removedOnBorder) {
                            String targetEnd = baseGraph.nodes().get(removed.a()).sector().equals(dest.id())
                                    ? removed.a() : removed.b();
                            DetourRecord detour = measureDetour(baseGraph, frozenGraph, origin, dest, borderRings, targetEnd);
                            if (detour != null) {
                                totalChangedRoutes++;
                                scenario.check(detour.validPurchase(), seedName + " detour purchasable for " + targetEnd);
                                if (examples.size() < 3) {
                                    examples.add(detour);
                                }
                                if (worst == null || detour.delta() > worst.delta()) {
                                    worst = detour;
                                }
                            }
                        }
                    }
                }

                scenario.same(0, lostCount, seedName + " no adjacent target lost");
                CelestialSkillTree.LOGGER.info(
                        "BRIDGE_SEED_SUMMARY seed={} numeric={} bridges={}->{} portals={}->{} measured={} higherCost={} lost={} noPortalOk=true deterministic=true borders={}",
                        seedName, seed, bridgesBefore, bridgesAfter, portalsBefore, portalsAfter,
                        targetsMeasured, higherCostCount, lostCount, openByBorder);
                for (DetourRecord ex : examples) {
                    CelestialSkillTree.LOGGER.info(
                            "BRIDGE_ROUTE_EXAMPLE seed={} origin={} dest={} openRings={} bridges={}->{} target={} type={} cost={}->{} delta={} steps={}->{} validPurchase={}",
                            seedName, ex.origin(), ex.dest(), ex.borderRings(), bridgesBefore, bridgesAfter,
                            ex.targetId(), ex.nodeType(), ex.costBefore(), ex.costAfter(), ex.delta(),
                            ex.stepsBefore(), ex.stepsAfter(), ex.validPurchase());
                }
                if (worst != null) {
                    scenario.check(worst.validPurchase(), seedName + " worst detour purchasable");
                    CelestialSkillTree.LOGGER.info(
                            "BRIDGE_WORST_DETOUR seed={} origin={} dest={} openRings={} bridges={}->{} target={} type={} cost={}->{} delta={} steps={}->{} validPurchase={}",
                            seedName, worst.origin(), worst.dest(), worst.borderRings(), bridgesBefore, bridgesAfter,
                            worst.targetId(), worst.nodeType(), worst.costBefore(), worst.costAfter(), worst.delta(),
                            worst.stepsBefore(), worst.stepsAfter(), worst.validPurchase());
                }

                Map<String, String> specReport = new TreeMap<>();
                for (ClassPool pool : ClassPool.select(catalog)) {
                    String sectorId = pool.definition().id();
                    String picked = SpecializationPicker.pick(pool, catalog, seed).map(SpecializationProfile::id).orElse("none");
                    boolean accV0 = v0Spec.draw().specializations().containsKey(sectorId);
                    boolean accV2 = integrated.draw().specializations().containsKey(sectorId);
                    specReport.put(shortSector(sectorId),
                            shortSector(picked) + "(v0=" + (accV0 ? "accepted" : "rejected")
                                    + ",v2=" + (accV2 ? "accepted" : "rejected")
                                    + (accV0 != accV2 ? ",CHANGED" : "") + ")");
                }
                CelestialSkillTree.LOGGER.info("BRIDGE_SPEC_IMPACT seed={} v0Count={} v2Count={} details={}",
                        seedName, v0Spec.draw().specializations().size(), integrated.draw().specializations().size(), specReport);
            }

            scenario.check(distinctMasks.size() > 1, "more than one bridge mask across 5 reference seeds: " + distinctMasks);
            scenario.check(totalChangedRoutes > 0, "at least one valid route changed across 5 reference seeds");
        });
    }
}
