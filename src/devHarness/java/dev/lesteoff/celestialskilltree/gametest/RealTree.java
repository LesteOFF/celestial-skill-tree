package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.client.SeedTrees;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.ModList;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class RealTree {
    static final String TREE = "celestialskilltree:layout_test";
    static final Predicate<String> NO_MODS = SeedTrees.NO_MODS;
    static final Predicate<String> EVERY_MOD = mod -> true;
    static final Predicate<String> COLONIST_MODS = Set.of("aquaculture", "farmersdelight", "mysticalagriculture", "quality_food",
            "solcarrot", "starcatcher", "stardew_fishing")::contains;

    private RealTree() {
    }

    static Catalog catalog(MinecraftServer server, Predicate<String> isModLoaded) {
        return SeedTrees.catalog(server, isModLoaded);
    }

    static Catalog loaded(MinecraftServer server) {
        return catalog(server, ModList.get()::isLoaded);
    }

    static TreeGenerator.Result generate(Catalog catalog, long seed, TreeDraw previous) {
        return TreeGenerator.generate(TREE, catalog, seed, previous);
    }

    static TreeGenerator.Result generate(Catalog catalog, long seed, TreeDraw previous, TreeLimits limits) {
        return TreeGenerator.generate(TREE, catalog, seed, previous, limits);
    }

    static TreeGenerator.Result generate(Catalog catalog, long seed, TreeDraw previous, TreeLayout layout) {
        return TreeGenerator.generate(TREE, catalog, seed, previous, TreeLimits.NONE, layout);
    }

    static TreeGenerator.Result reference(Catalog catalog, long seed, boolean specialized,
                                          java.util.function.UnaryOperator<SkillGraphSnapshot> price) {
        return TreeGenerator.generate(TREE, catalog, seed, TreeDraw.EMPTY, TreeLimits.NONE, TreeLayout.SEEDED,
                new dev.lesteoff.celestialskilltree.generation.TreeExtras(true, true, specialized), price);
    }

    static SkillGraphSnapshot graph(Catalog catalog, long seed) {
        TreeGenerator.Result result = generate(catalog, seed, TreeDraw.EMPTY);
        return result.graph().orElseThrow(() -> new IllegalStateException("generation failed: " + result.report().errors()));
    }

    static List<String> ringNeighbours(SkillGraphSnapshot graph, String id) {
        return graph.connections().stream().filter(connection -> connection.isRing()).flatMap(connection -> connection.otherEnd(id).stream())
                .toList();
    }
}
