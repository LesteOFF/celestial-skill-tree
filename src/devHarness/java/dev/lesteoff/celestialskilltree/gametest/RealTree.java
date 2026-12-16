package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class RealTree {
    static final String TREE = "celestialskilltree:layout_test";
    static final Predicate<String> NO_MODS = mod -> false;
    static final Predicate<String> EVERY_MOD = mod -> true;
    static final Predicate<String> COLONIST_MODS = Set.of("aquaculture", "farmersdelight", "mysticalagriculture", "quality_food",
            "solcarrot", "starcatcher", "stardew_fishing")::contains;

    private RealTree() {
    }

    static Catalog catalog(MinecraftServer server, Predicate<String> isModLoaded) {
        CatalogSources sources = SkillTreeReloadListener.readCatalog(server.getResourceManager(), new ArrayList<>());
        KnownIds known = isModLoaded == NO_MODS ? McKnownIds.INSTANCE : KnownIds.PERMISSIVE;
        CatalogParser.Outcome outcome = new CatalogParser(known).parse(sources.availableWith(isModLoaded));
        return outcome.catalog().orElseThrow(() -> new IllegalStateException("catalog: " + outcome.report().errors()));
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

    static SkillGraphSnapshot graph(Catalog catalog, long seed) {
        TreeGenerator.Result result = generate(catalog, seed, TreeDraw.EMPTY);
        return result.graph().orElseThrow(() -> new IllegalStateException("generation failed: " + result.report().errors()));
    }

    static List<String> ringNeighbours(SkillGraphSnapshot graph, String id) {
        return graph.connections().stream().filter(connection -> connection.isRing()).flatMap(connection -> connection.otherEnd(id).stream())
                .toList();
    }
}
