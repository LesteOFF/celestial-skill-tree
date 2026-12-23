package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.*;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.graph.*;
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
            scenario.same("bd111394a276d547f884cc75", graph.fingerprint(), "layout 2");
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
        });
    }
}
