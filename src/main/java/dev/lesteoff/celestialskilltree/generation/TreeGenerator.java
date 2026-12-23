package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.graph.GraphValidator;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public final class TreeGenerator {
    public static final long SHARED_SEED = 0;
    private static final long CLASS_SHUFFLE_SPREAD = 31;
    private static final long CLASS_SHUFFLE_OFFSET = 17;
    public static final String SIZE_SOURCE = "tree_size";

    public record Result(Optional<SkillGraphSnapshot> graph, TreeDraw draw, ValidationReport report) {
    }

    private TreeGenerator() {
    }

    public static Result generate(String treeId, Catalog catalog, long worldSeed, TreeDraw previous) {
        return generate(treeId, catalog, worldSeed, previous, TreeLimits.NONE);
    }

    public static Result generate(String treeId, Catalog catalog, long worldSeed, TreeDraw previous, TreeLimits limits) {
        return generate(treeId, catalog, worldSeed, previous, limits, TreeLayout.SEEDED);
    }

    public static Result generate(String treeId, Catalog catalog, long worldSeed, TreeDraw previous, TreeLimits limits, TreeLayout layout) {
        return generate(treeId, catalog, worldSeed, previous, limits, layout, TreeExtras.NONE);
    }

    public static Result generate(String treeId, Catalog catalog, long worldSeed, TreeDraw previous, TreeLimits limits, TreeLayout layout,
                                  TreeExtras extras) {
        return generate(treeId, catalog, worldSeed, previous, limits, layout, extras, UnaryOperator.identity());
    }

    private record Build(Result result, List<ClassPool> pools, TreeShape shape) {
    }

    public static Result generate(String treeId, Catalog catalog, long worldSeed, TreeDraw previous, TreeLimits limits, TreeLayout layout,
                                  TreeExtras extras, UnaryOperator<SkillGraphSnapshot> price) {
        Catalog trimmed = catalog;
        List<String> dropped = new ArrayList<>();
        Build built = build(treeId, trimmed, worldSeed, previous, limits, layout, extras);
        Result result = built.result();
        List<String> missing = limits.isNone() ? List.of() : missingNotables(result, trimmed);
        while (!missing.isEmpty()) {
            Optional<TreeTrimmer.Trim> trim = nextTrim(trimmed, missing);
            if (trim.isEmpty()) {
                break;
            }
            Build attempt = build(treeId, trim.get().catalog(), worldSeed, previous, limits, layout, extras);
            Result smaller = attempt.result();
            List<String> stillMissing = missingNotables(smaller, trim.get().catalog());
            if (stillMissing.size() >= missing.size()) {
                break;
            }
            trimmed = trim.get().catalog();
            dropped.add(trim.get().removed());
            result = smaller;
            built = attempt;
            missing = stillMissing;
        }
        if (!dropped.isEmpty()) {
            result.report().warn(SIZE_SOURCE, "", dropped.size() + " skills were left out to make the tree smaller: " + dropped);
        }
        if (!missing.isEmpty()) {
            result.report().warn(SIZE_SOURCE, "", missing.size() + " notables do not fit in the smaller tree and were left out: " + missing);
        }
        if (result.graph().isPresent() && limits.skillsPerSector().isPresent()) {
            SkillGraphSnapshot graph = result.graph().get();
            long biggest = trimmed.classes().keySet().stream().mapToLong(sector -> skillsOf(graph, sector)).max().orElse(0);
            if (biggest > limits.skillsPerSector().getAsInt()) {
                result.report().warn(SIZE_SOURCE, "", "the tree cannot get smaller than " + biggest
                        + " skills per sector: the hub, orbits, stairs and keystones alone take that many");
            }
        }
        if (extras.specializations() && TreeLayout.SEEDED.equals(layout) && previous.classes().isEmpty() && result.graph().isPresent()) {
            long seed = trimmed.rules().varyBySeed() ? worldSeed : SHARED_SEED;
            TreeDraw draw = SpecializationPass.apply(treeId, trimmed, built.pools(), built.shape(), result.draw(), seed, result.report(), price);
            if (!draw.equals(result.draw())) {
                result = assemble(treeId, trimmed, built.pools(), built.shape(), draw, previous, result.report());
            }
        }
        return withNumberedCopies(built.shape(), result);
    }

    private static Result withNumberedCopies(TreeShape shape, Result result) {
        return result.graph().isEmpty() ? result
                : new Result(result.graph(), MinorCopies.numbered(shape, result.draw()), result.report());
    }

    private static Optional<TreeTrimmer.Trim> nextTrim(Catalog catalog, List<String> missing) {
        return missing.stream().map(key -> catalog.themes().get(key.substring(0, key.lastIndexOf('/'))).classId()).distinct().sorted()
                .map(classId -> TreeTrimmer.withoutNext(catalog, classId)).flatMap(Optional::stream).findFirst();
    }

    private static List<String> missingNotables(Result result, Catalog catalog) {
        return result.graph().map(graph -> missingNotables(graph, catalog)).orElse(List.of());
    }

    private static List<String> missingNotables(SkillGraphSnapshot graph, Catalog catalog) {
        return catalog.themes().values().stream().filter(theme -> graph.sectors().stream().anyMatch(sector -> sector.id().equals(theme.classId())))
                .flatMap(theme -> theme.notables().stream().filter(notable -> !notable.traits().amplifiesNeighbours()
                        && !graph.contains(CatalogEntryParser.notableNodeId(theme.id(), notable.id())))
                        .map(notable -> theme.id() + "/" + notable.id()))
                .sorted().toList();
    }

    private static long skillsOf(SkillGraphSnapshot graph, String sector) {
        return graph.nodes().values().stream().filter(node -> node.sector().equals(sector) && node.type() != NodeType.PORTAL).count();
    }

    private static Build build(String treeId, Catalog catalog, long worldSeed, TreeDraw previous, TreeLimits limits, TreeLayout layout,
                                TreeExtras extras) {
        ValidationReport report = new ValidationReport();
        List<ClassPool> selected = ClassPool.select(catalog);
        if (selected.isEmpty()) {
            report.error("skill_classes", "", "no class has at least " + catalog.rules().minThemesForOwnClass()
                    + " themes (min_themes_for_own_class), so the tree would be empty");
            return new Build(new Result(Optional.empty(), previous, report), selected, new TreeShape(List.of(), List.of()));
        }
        long seed = catalog.rules().varyBySeed() ? worldSeed : SHARED_SEED;
        List<ClassPool> pools = knownSectorsFirst(orderPools(selected, catalog.rules(), seed, layout), previous);
        ShapeFitter.Fit fit = new ShapeFitter(pools, catalog.rules(), seed, limits, layout).fit(previous);
        TreeShape shape = fit.shape();
        List<ClassDraw> drawn = fit.drawn();
        for (int index = 0; index < pools.size(); index++) {
            ClassPool pool = pools.get(index);
            List<String> leftOut = TreeDrawer.leftOutNotables(pool, drawn.get(index));
            if (!leftOut.isEmpty()) {
                report.warn("skill_classes/" + pool.definition().id(), "", leftOut.size() + " notables do not fit in this class and were left out: " + leftOut);
            }
            int keystonesLeftOut = pool.keystones().size() - TreeShapeGenerator.MAX_KEYSTONES;
            if (keystonesLeftOut > 0) {
                report.warn("skill_classes/" + pool.definition().id(), "", keystonesLeftOut + " keystones do not fit in this class and were left out");
            }
            pool.keystonesWithoutPartner().forEach(keystone -> report.warn("skill_keystones/" + keystone.id(), "exclusive_with",
                    "'" + keystone.exclusiveWith().orElseThrow() + "' is not a visible keystone of the same sector, so players can own both"));
        }
        TreeDraw draw = withExtras(pools, drawn, seed, previous, extras);
        TreeShape finalShape = extras.proceduralBridges() && !TreeLayout.LEGACY.equals(layout)
                ? ProceduralBridges.apply(shape, seed, extras.bridges())
                : shape;
        return new Build(assemble(treeId, catalog, pools, finalShape, draw, previous, report), pools, finalShape);
    }

    private static Result assemble(String treeId, Catalog catalog, List<ClassPool> pools, TreeShape shape, TreeDraw draw, TreeDraw previous,
                                   ValidationReport report) {
        TreeAssembler.Assembled assembled = TreeAssembler.assemble(treeId, pools, shape, draw, report, catalog);
        if (report.hasErrors()) {
            return new Result(Optional.empty(), previous, report);
        }
        SkillGraphSnapshot graph = new SkillGraphSnapshot(treeId, assembled.nodes(), assembled.connections(), assembled.sectors(), assembled.groups());
        report.addAll(new GraphValidator().validate(graph));
        return report.hasErrors() ? new Result(Optional.empty(), previous, report) : new Result(Optional.of(graph), draw, report);
    }

    private static TreeDraw withExtras(List<ClassPool> pools, List<ClassDraw> drawn, long seed, TreeDraw previous,
                                       TreeExtras extras) {
        List<String> classIds = pools.stream().map(pool -> pool.definition().id()).toList();
        Optional<String> shortcut = previous.shortcutClass().filter(classIds::contains);
        if (!extras.legendaries() && !extras.star()) {
            return new TreeDraw(List.copyOf(drawn), shortcut, Optional.empty(), previous.specializations());
        }
        List<ClassDraw> classes = drawn;
        if (extras.legendaries()) {
            Map<String, List<LegendaryDefinition>> candidates = pools.stream()
                    .collect(Collectors.toMap(pool -> pool.definition().id(), ClassPool::legendaries));
            Map<String, List<String>> legendaries = LegendaryDrawer.draw(candidates::get, classIds, seed, previous);
            classes = drawn.stream()
                    .map(entry -> new ClassDraw(entry.classId(), entry.placements(), entry.keystones(),
                            legendaries.getOrDefault(entry.classId(), List.of())))
                    .toList();
            if (previous.classes().isEmpty()) {
                shortcut = LegendaryDrawer.shortcutClass(classIds, seed);
            }
        }
        Optional<StarDraw> star = extras.star() ? LegendaryDrawer.drawStar(seed, previous.star()) : Optional.empty();
        return new TreeDraw(List.copyOf(classes), shortcut, star, previous.specializations());
    }

    private static List<ClassPool> orderPools(List<ClassPool> pools, TreeRules rules, long seed, TreeLayout layout) {
        if (!layout.shuffleClasses() || !rules.varyBySeed() || seed == SHARED_SEED) {
            return pools;
        }
        List<ClassPool> shuffled = new ArrayList<>(pools);
        Collections.shuffle(shuffled, new Random(seed * CLASS_SHUFFLE_SPREAD + CLASS_SHUFFLE_OFFSET));
        return List.copyOf(shuffled);
    }

    private static List<ClassPool> knownSectorsFirst(List<ClassPool> pools, TreeDraw previous) {
        List<String> known = previous.classes().stream().map(ClassDraw::classId).toList();
        return pools.stream().sorted(Comparator.comparingInt(pool -> {
            int position = known.indexOf(pool.definition().id());
            return position < 0 ? known.size() : position;
        })).toList();
    }
}
