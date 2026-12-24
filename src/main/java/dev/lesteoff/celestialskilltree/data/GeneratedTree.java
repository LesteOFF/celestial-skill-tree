package dev.lesteoff.celestialskilltree.data;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.server.MinecraftServer;

import java.nio.file.Files;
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
        WorldSkillData data = WorldSkillData.of(server);
        boolean hasDefault = defaultTreeExists();
        if (data.treeOrigin() == TreeOrigin.UNDECIDED) {
            data.setTreeOrigin(hasDefault ? TreeOrigin.DEFAULT : TreeOrigin.DRAWN);
        } else if (data.treeOrigin() == TreeOrigin.DEFAULT && !hasDefault) {
            data.setTreeOrigin(TreeOrigin.DRAWN);
        }
        GraphParser.Outcome outcome;
        List<String> readErrors;
        if (data.treeOrigin() == TreeOrigin.DEFAULT) {
            outcome = assembleDefaultTree();
            readErrors = migrationErrors(current);
            outcome.snapshot().filter(graph -> graph.contains(TreeAssembler.STAR_OF_WORLD_ID))
                    .ifPresent(graph -> drawOnlyTheStar(server, data, current));
        } else {
            outcome = current.catalog().catalog()
                    .map(catalog -> generateDrawn(server, data, catalog, current.catalog().report(), current.layout(),
                            current.layoutReport(), true))
                    .orElseGet(() -> new GraphParser.Outcome(Optional.empty(), current.catalog().report()));
            readErrors = current.readErrors();
        }
        SkillTreeManager.LoadResult result = SkillTreeManager.install(outcome, readErrors, current.migrations());
        outcome.report().errors().forEach(issue -> CelestialSkillTree.LOGGER.error("[skill tree] {}", issue));
        outcome.report().warnings().forEach(issue -> CelestialSkillTree.LOGGER.warn("[skill tree] {}", issue));
        SkillTreeReloadListener.logResult(result);
    }

    private static List<String> migrationErrors(Pending current) {
        return current.readErrors().stream().filter(error -> error.startsWith(SkillTreeReloadListener.MIGRATIONS + "/")).toList();
    }

    private static void drawOnlyTheStar(MinecraftServer server, WorldSkillData data, Pending current) {
        boolean sharedSeed = current.catalog().catalog().filter(catalog -> !catalog.rules().varyBySeed()).isPresent();
        TreeDraw saved = data.treeDraw().draw();
        data.setTreeDraw(new TreeDraw(saved.classes(), saved.shortcutClass(),
                LegendaryDrawer.drawStar(sharedSeed ? TreeGenerator.SHARED_SEED : worldSeed(server), saved.star()), saved.specializations()));
    }

    public static GraphParser.Outcome trial(MinecraftServer server, Catalog catalog, ValidationReport catalogReport, LayoutOverrides layout,
                                            ValidationReport layoutReport) {
        WorldSkillData data = WorldSkillData.of(server);
        boolean hasDefault = defaultTreeExists();
        boolean useDefault = hasDefault && (data.treeOrigin() == TreeOrigin.DEFAULT || data.treeOrigin() == TreeOrigin.UNDECIDED);
        if (useDefault) {
            return assembleDefaultTree();
        }
        return generateDrawn(server, data, catalog, catalogReport, layout, layoutReport, false);
    }

    public static boolean defaultTreeExists() {
        return Files.isRegularFile(TreeFolder.folder().resolve(HandTreeJson.TREE_FILE));
    }

    public static Optional<HandTree> defaultTree() {
        return HandTreeJson.read(TreeFolder.folder(), new ValidationReport());
    }

    public static boolean usesDefault(MinecraftServer server) {
        return WorldSkillData.of(server).treeOrigin() == TreeOrigin.DEFAULT;
    }

    public static ValidationReport switchToDefault(MinecraftServer server) {
        ValidationReport report = assembleDefaultTree().report();
        Optional.ofNullable(pending).ifPresent(current ->
                migrationErrors(current).forEach(error -> report.error(SkillTreeReloadListener.MIGRATIONS, "", error)));
        if (!report.hasErrors()) {
            WorldSkillData.of(server).setTreeOrigin(TreeOrigin.DEFAULT);
            generateFor(server);
            server.getPlayerList().getPlayers().forEach(SkillService::resync);
        }
        return report;
    }

    public static void regenerateFor(MinecraftServer server) {
        WorldSkillData data = WorldSkillData.of(server);
        data.setTreeLayout(WorldSkillData.SEEDED_LAYOUT);
        data.setTreeExtras(true);
        data.setTreeSpecializations(true);
        data.setTreeDraw(TreeDraw.EMPTY);
        data.setBridgeVersion(WorldSkillData.BRIDGES_PENDING);
        generateFor(server);
    }

    public static TreeExtras extrasFor(WorldSkillData data) {
        return extrasFor(data, data.bridgeVersion());
    }

    private static TreeExtras extrasFor(WorldSkillData data, int bridgeVersion) {
        boolean legendaries = data.treeExtras() && (!ServerConfig.SPEC.isLoaded() || ServerConfig.LEGENDARIES_ENABLED.get());
        boolean star = data.treeExtras() && (!ServerConfig.SPEC.isLoaded() || ServerConfig.STAR_ENABLED.get());
        TreeExtras.Bridges bridges = switch (bridgeVersion) {
            case WorldSkillData.PAIRED_BRIDGES -> TreeExtras.Bridges.PAIRED;
            case WorldSkillData.OPEN_INNER_BRIDGES -> TreeExtras.Bridges.OPEN_INNER;
            default -> TreeExtras.Bridges.FULL;
        };
        return new TreeExtras(legendaries, star, data.treeSpecializations(), bridges);
    }

    public static TreeLayout layoutFor(int worldLayout, LayoutOverrides overrides) {
        if (worldLayout <= WorldSkillData.LEGACY_LAYOUT) {
            return TreeLayout.LEGACY;
        }
        return overrides.pins().isEmpty() ? TreeLayout.SEEDED : TreeLayout.PINNED;
    }

    public static int bridgeVersionFor(WorldSkillData data, LayoutOverrides overrides) {
        if (data.bridgeVersion() != WorldSkillData.BRIDGES_PENDING) {
            return data.bridgeVersion();
        }
        return data.treeLayout() == WorldSkillData.SEEDED_LAYOUT && overrides.isEmpty()
                ? WorldSkillData.OPEN_INNER_BRIDGES
                : WorldSkillData.FULL_BRIDGES;
    }

    public static TreeLimits limits(MinecraftServer server) {
        WorldSkillData data = WorldSkillData.of(server);
        return new TreeLimits(chosen(data.treeSize(), ServerConfig.TREE_SIZE.get()), chosen(data.treeRings(), ServerConfig.TREE_RINGS.get()));
    }

    private static GraphParser.Outcome assembleDefaultTree() {
        ValidationReport report = new ValidationReport();
        Optional<HandTree> handTree = HandTreeJson.read(TreeFolder.folder(), report);
        Optional<SkillGraphSnapshot> graph = handTree.flatMap(tree -> HandTreeAssembler.assemble(tree, McKnownIds.INSTANCE, report))
                .map(assembled -> SkillTreeManager.withCostOverrides(assembled, SkillTreeReloadListener.costOverrides()));
        return new GraphParser.Outcome(report.hasErrors() ? Optional.empty() : graph, report);
    }

    private static long worldSeed(MinecraftServer server) {
        return server.getWorldData().worldGenOptions().seed();
    }

    private static OptionalInt chosen(int world, int config) {
        int value = world != WorldSkillData.NO_LIMIT ? world : config;
        return value == WorldSkillData.NO_LIMIT ? OptionalInt.empty() : OptionalInt.of(value);
    }

    private static GraphParser.Outcome generateDrawn(MinecraftServer server, WorldSkillData data, Catalog catalog,
                                                     ValidationReport catalogReport, LayoutOverrides layout,
                                                     ValidationReport layoutReport, boolean keepDraw) {
        long seed = worldSeed(server);
        TreeLimits limits = limits(server);
        DrawJson.Read saved = data.treeDraw();
        if (saved.discarded() && keepDraw) {
            CelestialSkillTree.LOGGER.info("[skill tree] saved tree draw is from an older layout, drawing again");
        }
        int bridgeVersion = bridgeVersionFor(data, layout);
        TreeGenerator.Result result = TreeGenerator.generate(SkillTreeManager.TREE_ID, catalog, seed, saved.draw(), limits,
                layoutFor(data.treeLayout(), layout), extrasFor(data, bridgeVersion),
                graph -> SkillTreeManager.withCostOverrides(graph, SkillTreeReloadListener.costOverrides()));
        ValidationReport report = new ValidationReport();
        report.addAll(catalogReport);
        report.addAll(layoutReport);
        report.addAll(result.report());
        Optional<SkillGraphSnapshot> priced = result.graph()
                .map(graph -> LayoutApplier.apply(graph, layout, report))
                .map(graph -> SkillTreeManager.withCostOverrides(graph, SkillTreeReloadListener.costOverrides()));
        if (keepDraw && priced.isPresent() && !report.hasErrors()) {
            data.setTreeDraw(result.draw());
            if (data.bridgeVersion() != bridgeVersion) {
                data.setBridgeVersion(bridgeVersion);
            }
        }
        return new GraphParser.Outcome(priced, report);
    }
}
