package dev.lesteoff.celestialskilltree.data;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

public final class GeneratedTree {
    private record Pending(CatalogParser.Outcome catalog, LayoutOverrides layout, ValidationReport layoutReport, List<String> readErrors,
                           Map<String, String> migrations) {
    }

    private static volatile Pending pending;

    private GeneratedTree() {
    }

    static void accept(CatalogParser.Outcome catalog, LayoutOverrides layout, ValidationReport layoutReport, List<String> readErrors,
                       Map<String, String> migrations) {
        pending = new Pending(catalog, layout, layoutReport, List.copyOf(readErrors), Map.copyOf(migrations));
    }

    public static void generateFor(MinecraftServer server) {
        Pending current = pending;
        if (current == null || server.overworld() == null) {
            return;
        }
        GraphParser.Outcome outcome = current.catalog().catalog()
                .map(catalog -> generate(server, catalog, current.catalog().report(), current.layout(), current.layoutReport(), true))
                .orElseGet(() -> new GraphParser.Outcome(Optional.empty(), current.catalog().report()));
        SkillTreeManager.LoadResult result = SkillTreeManager.install(outcome, current.readErrors(), current.migrations());
        outcome.report().errors().forEach(issue -> CelestialSkillTree.LOGGER.error("[skill tree] {}", issue));
        outcome.report().warnings().forEach(issue -> CelestialSkillTree.LOGGER.warn("[skill tree] {}", issue));
        SkillTreeReloadListener.logResult(result);
    }

    public static GraphParser.Outcome trial(MinecraftServer server, Catalog catalog, ValidationReport catalogReport, LayoutOverrides layout,
                                            ValidationReport layoutReport) {
        return generate(server, catalog, catalogReport, layout, layoutReport, false);
    }

    public static void regenerateFor(MinecraftServer server) {
        WorldSkillData.of(server).setTreeDraw(TreeDraw.EMPTY);
        generateFor(server);
    }

    public static TreeLimits limits(MinecraftServer server) {
        WorldSkillData data = WorldSkillData.of(server);
        return new TreeLimits(chosen(data.treeSize(), ServerConfig.TREE_SIZE.get()), chosen(data.treeRings(), ServerConfig.TREE_RINGS.get()));
    }

    public static void freeze(MinecraftServer server) throws IOException {
        TreeFile.write(worldSeed(server), limits(server), WorldSkillData.of(server).treeDraw().draw());
    }

    private static long worldSeed(MinecraftServer server) {
        return server.getWorldData().worldGenOptions().seed();
    }

    private static OptionalInt chosen(int world, int config) {
        int value = world != WorldSkillData.NO_LIMIT ? world : config;
        return value == WorldSkillData.NO_LIMIT ? OptionalInt.empty() : OptionalInt.of(value);
    }

    private static GraphParser.Outcome generate(MinecraftServer server, Catalog catalog, ValidationReport catalogReport, LayoutOverrides layout,
                                                ValidationReport layoutReport, boolean keepDraw) {
        WorldSkillData data = WorldSkillData.of(server);
        Optional<TreeFile.Saved> fixed = TreeFile.read();
        long seed = fixed.map(TreeFile.Saved::seed).orElseGet(() -> worldSeed(server));
        TreeLimits limits = fixed.map(TreeFile.Saved::limits).orElseGet(() -> limits(server));
        DrawJson.Read saved = fixed.map(TreeFile.Saved::draw).orElseGet(data::treeDraw);
        if (saved.discarded() && keepDraw) {
            CelestialSkillTree.LOGGER.info("[skill tree] saved tree draw is from an older layout, drawing again");
        }
        TreeGenerator.Result result = TreeGenerator.generate(SkillTreeManager.TREE_ID, catalog, seed, saved.draw(), limits);
        ValidationReport report = new ValidationReport();
        report.addAll(catalogReport);
        report.addAll(layoutReport);
        report.addAll(result.report());
        if (keepDraw && result.graph().isPresent()) {
            fixed.ifPresentOrElse(file -> TreeFile.keep(file, result.draw()), () -> data.setTreeDraw(result.draw()));
        }
        Optional<SkillGraphSnapshot> priced = result.graph()
                .map(graph -> LayoutApplier.apply(graph, layout, report))
                .map(graph -> SkillTreeManager.withCostOverrides(graph, SkillTreeReloadListener.costOverrides()));
        return new GraphParser.Outcome(priced, report);
    }
}
