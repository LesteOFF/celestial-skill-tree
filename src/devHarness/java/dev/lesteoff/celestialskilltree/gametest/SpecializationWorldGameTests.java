package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.*;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.*;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.progression.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.*;

@PrefixGameTestTemplate(false)
public final class SpecializationWorldGameTests {
    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void existingDrawNeverOptsIn(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var original = RealTree.generate(catalog, 8472931, TreeDraw.EMPTY);
            var graph = original.graph().orElseThrow();
            String root = graph.roots().getFirst();
            scenario.same("90e84ab9621faf765bd1548c", graph.fingerprint(), "layout 2");
            var savedBeforeCopyNumbers = withoutCopyNumbers(original.draw());
            scenario.same(-1680377606, DrawJson.write(savedBeforeCopyNumbers).hashCode(), "original placements");
            scenario.same("celestialskilltree:arcanist/hub", root, "root");
            scenario.same("Vec2[x=-414.0, y=-330.2]", graph.node(root).orElseThrow().position().toString(), "position");
            var state = new PlayerSkillState();
            state.grantForEditor(root, true);
            state.grantForEditor("celestialskilltree:arcanist/warding_salts_5", false);
            var tag = new CompoundTag();
            tag.putString("tree_draw", DrawJson.write(savedBeforeCopyNumbers));
            for (int layout : List.of(1, 2)) {
                tag.putInt("tree_layout", layout);
                var data = WorldSkillData.loadFromTag(tag, scenario.server().registryAccess());
                scenario.check(!data.treeSpecializations(), "old layout opted in");
                scenario.same(savedBeforeCopyNumbers, data.treeDraw().draw(), "saved draw");
                if (layout == 2) {
                    var reopened = RealTree.generate(catalog, 8472931, data.treeDraw().draw()).graph().orElseThrow();
                    scenario.same(graph.fingerprint(), reopened.fingerprint(), "unchanged tree");
                    scenario.check(reopened.ids().containsAll(state.allocations().keySet()), "lost purchase");
                    scenario.same(List.of("celestialskilltree:arcanist/warding_salts_5"), reopened.neighbours(root), "edge");
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void newDrawOptsInOnce(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var tag = new CompoundTag();
            var registries = scenario.server().registryAccess();
            var fresh = WorldSkillData.loadFromTag(tag, registries);
            scenario.check(GeneratedTree.extrasFor(fresh).specializations(), "new world without extras");
            fresh.setTreeSpecializations(false);
            scenario.check(!WorldSkillData.loadFromTag(fresh.save(tag, registries), registries).treeSpecializations(), "explicit false");
            for (String origin : List.of("drawn", "default")) {
                var old = new CompoundTag();
                old.putString("tree_origin", origin);
                scenario.check(!WorldSkillData.loadFromTag(old, registries).treeSpecializations(), "old " + origin);
            }
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            for (var layout : List.of(TreeLayout.PINNED, TreeLayout.LEGACY)) {
                var result = TreeGenerator.generate(RealTree.TREE, catalog, 8472931, TreeDraw.EMPTY, TreeLimits.NONE,
                        layout, new TreeExtras(false, false, true));
                scenario.check(result.draw().specializations().isEmpty(), "protected layout");
                scenario.same(RealTree.generate(catalog, 8472931, TreeDraw.EMPTY, layout).graph().orElseThrow().fingerprint(),
                        result.graph().orElseThrow().fingerprint(), "base layout");
            }
        });
    }

    private static TreeGenerator.Result generate(Catalog catalog, TreeDraw previous, boolean extras) {
        var limits = new TreeLimits(OptionalInt.of(115), OptionalInt.empty());
        return TreeGenerator.generate(RealTree.TREE, catalog, 8472931, previous, limits,
                TreeLayout.SEEDED, new TreeExtras(extras, extras, true));
    }

    private static TreeDraw withoutCopyNumbers(TreeDraw draw) {
        return new TreeDraw(draw.classes().stream().map(sector -> {
            var placements = new HashMap<>(sector.placements());
            placements.replaceAll((key, placement) -> placement.role() == TreeDraw.Role.MINOR
                    ? TreeDraw.Placement.minor(placement.theme().orElseThrow()) : placement);
            return new TreeDraw.ClassDraw(sector.classId(), Map.copyOf(placements), sector.keystones(), sector.legendaries());
        }).toList(), draw.shortcutClass(), draw.star(), draw.specializations());
    }

    private static Catalog neutral(Catalog catalog) {
        return new Catalog(catalog.classes(), catalog.themes(), catalog.keystones(), catalog.legendaries(), catalog.rules());
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void specializedDrawRoundTrips(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var draw = generate(catalog, TreeDraw.EMPTY, true).draw();
            scenario.check(!draw.specializations().isEmpty(), "accepted profile");
            scenario.check(withoutCopyNumbers(draw).classes().stream().anyMatch(sector -> sector.placements().values().stream()
                    .anyMatch(p -> p.role() == TreeDraw.Role.MINOR && Collections.frequency(sector.placements().values(), p) == 7)),
                    "seven copies persisted");
            var saved = DrawJson.write(draw);
            scenario.same(draw, DrawJson.read(saved).draw(), "draw round trip");
            var json = com.google.gson.JsonParser.parseString(saved).getAsJsonObject();
            json.getAsJsonObject("specializations").addProperty("bad:sector", false);
            scenario.same(draw, DrawJson.read(json.toString()).draw(), "invalid optional entry");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void reloadDoesNotReroll(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            for (boolean extras : List.of(true, false)) {
                var first = generate(catalog, TreeDraw.EMPTY, extras);
                var registries = scenario.server().registryAccess();
                var world = WorldSkillData.loadFromTag(new CompoundTag(), registries);
                world.setTreeDraw(first.draw());
                var loaded = WorldSkillData.loadFromTag(world.save(new CompoundTag(), registries), registries);
                var second = generate(catalog, loaded.treeDraw().draw(), extras);
                scenario.check(first.draw().equals(second.draw()), "saved positions changed");
                scenario.same(first.graph().orElseThrow().fingerprint(), second.graph().orElseThrow().fingerprint(), "reloaded graph");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void removedProfileKeepsPurchasedNodes(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var first = generate(catalog, TreeDraw.EMPTY, true);
            var graph = first.graph().orElseThrow();
            var state = new PlayerSkillState();
            var sector = first.draw().specializations().keySet().iterator().next();
            String root = sector + "/hub";
            String next = graph.neighbours(root).getFirst();
            LedgerService.grant(state, 100, 200, false);
            AllocationService.confirm(graph, state, List.of(root, next));
            scenario.check(state.isAllocated(next), "purchase");
            var allocations = Map.copyOf(state.allocations());
            var reloaded = generate(neutral(catalog), first.draw(), true);
            var after = reloaded.graph().orElseThrow();
            scenario.same(graph.nodes(), after.nodes(), "unchanged nodes");
            scenario.same(graph.connections(), after.connections(), "unchanged links");
            scenario.check(!graph.fingerprint().equals(after.fingerprint()), "invalidate cached highlights");
            scenario.same(allocations, state.allocations(), "purchases");
            scenario.check(RefundService.apply(after, state, next, true).ok() && !state.isAllocated(next), "refund");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void neutralSectorStaysNeutral(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var first = generate(neutral(catalog), TreeDraw.EMPTY, false);
            var second = generate(catalog, first.draw(), false);
            scenario.check(second.draw().specializations().isEmpty(), "rerolled neutral draw");
            scenario.same(first.graph().orElseThrow().fingerprint(), second.graph().orElseThrow().fingerprint(), "neutral graph");
        });
    }

    private static SkillGraphSnapshot decode(byte[] payload) {
        try {
            return GraphCodec.decode(payload);
        } catch (java.io.IOException invalid) {
            throw new IllegalStateException(invalid);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void graphRoundTripPreservesHighlights(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var first = generate(catalog, TreeDraw.EMPTY, true);
            var graph = generate(catalog, first.draw(), true).graph().orElseThrow();
            var payload = GraphCodec.encode(graph);
            var client = decode(payload);
            scenario.same(graph.sectors(), client.sectors(), "first client");
            scenario.same(client.sectors(), decode(payload).sectors(), "second client");
            scenario.same(first.draw().specializations().size(), client.sectors().stream().filter(s -> s.specialization().isPresent()).count(), "profiles");
            for (var sector : client.sectors()) {
                sector.specialization().ifPresent(profile -> {
                    scenario.check(!profile.nodeIds().isEmpty(), "highlights");
                    for (String id : profile.nodeIds()) {
                        scenario.same(sector.id(), client.nodes().get(id).sector(), "own node");
                    }
                });
            }
            var removed = generate(neutral(catalog), first.draw(), true).graph().orElseThrow();
            scenario.check(removed.sectors().stream().noneMatch(s -> s.specialization().isPresent()), "missing profile hidden");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void handTreeHasNoProceduralProfile(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var graph = generate(RealTree.catalog(scenario.server(), RealTree.NO_MODS), TreeDraw.EMPTY, false).graph().orElseThrow();
            var converted = HandTreeConversion.fromGraph(graph, TreeFolder.catalogFiles(scenario.server().getResourceManager()));
            var report = new ValidationReport();
            var hand = HandTreeAssembler.assemble(converted, McKnownIds.INSTANCE, report).orElseThrow();
            scenario.same(graph.ids(), hand.ids(), "converted IDs");
            scenario.check(hand.sectors().stream().noneMatch(s -> s.specialization().isPresent()), "manual tree");
        });
    }
}
