package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.ShapeRequest.ClassBudget;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntBiFunction;
import java.util.stream.IntStream;

final class ShapeFitter {
    private static final int FIT_ATTEMPTS = 6;

    record Fit(TreeShape shape, List<ClassDraw> drawn) {
    }

    private record Sized(TreeShape shape, int[] room) {
    }

    private final List<ClassPool> pools;
    private final TreeRules rules;
    private final long seed;
    private final TreeLimits limits;
    private final TreeLayout layout;

    ShapeFitter(List<ClassPool> pools, TreeRules rules, long seed, TreeLimits limits, TreeLayout layout) {
        this.pools = pools;
        this.rules = rules;
        this.seed = seed;
        this.limits = limits;
        this.layout = layout;
    }

    Fit fit(TreeDraw previous) {
        if (!limits.isNone()) {
            return fitWithinLimits(previous);
        }
        Sized fresh = freshSize(TreeDrawer::notablesWithoutRoom);
        if (previous.classes().isEmpty()) {
            return new Fit(fresh.shape(), drawAll(fresh.shape(), TreeDraw.EMPTY));
        }
        Sized start = sizeClosestToSaved(fresh, previous);
        return grownForNewNotables(start, drawAll(start.shape(), TreeDraw.EMPTY), previous);
    }

    private Fit fitWithinLimits(TreeDraw previous) {
        TreeShape shape = freshSize(ShapeFitter::everyLeftOut).shape();
        return new Fit(shape, keptWhereTheyFit(drawAll(shape, TreeDraw.EMPTY), drawAll(shape, previous)));
    }

    private static int everyLeftOut(ClassPool pool, ClassDraw drawn) {
        return TreeDrawer.leftOutNotables(pool, drawn).size();
    }

    private Sized freshSize(ToIntBiFunction<ClassPool, ClassDraw> counted) {
        Sized size = sized(new int[pools.size()]);
        for (int attempt = 1; attempt < FIT_ATTEMPTS; attempt++) {
            int[] missing = leftOut(drawAll(size.shape(), TreeDraw.EMPTY), counted);
            if (isZero(missing)) {
                break;
            }
            size = sized(sum(size.room(), missing));
        }
        return size;
    }

    private Fit grownForNewNotables(Sized start, List<ClassDraw> unsaved, TreeDraw previous) {
        int[] neverFit = leftOut(unsaved, TreeDrawer::notablesWithoutRoom);
        Sized size = start;
        List<ClassDraw> drawn = drawAll(size.shape(), previous);
        for (int attempt = 1; attempt < FIT_ATTEMPTS; attempt++) {
            int[] missing = leftOut(drawn, TreeDrawer::notablesWithoutRoom);
            int[] shortage = IntStream.range(0, missing.length).map(index -> Math.max(0, missing[index] - neverFit[index])).toArray();
            if (isZero(shortage)) {
                break;
            }
            size = sized(sum(size.room(), shortage));
            drawn = drawAll(size.shape(), previous);
        }
        return new Fit(size.shape(), drawn);
    }

    private Sized sizeClosestToSaved(Sized fresh, TreeDraw previous) {
        Sized closest = fresh;
        long fewestLost = lostSlots(fresh.shape(), previous);
        Sized size = sized(new int[pools.size()]);
        for (TreeDraw source : List.of(TreeDraw.EMPTY, previous)) {
            for (int attempt = 1; attempt <= FIT_ATTEMPTS && fewestLost > 0; attempt++) {
                long lost = lostSlots(size.shape(), previous);
                if (lost < fewestLost) {
                    closest = size;
                    fewestLost = lost;
                }
                int[] missing = leftOut(drawAll(size.shape(), source), ShapeFitter::everyLeftOut);
                if (attempt == FIT_ATTEMPTS || isZero(missing)) {
                    break;
                }
                size = sized(sum(size.room(), missing));
            }
        }
        return closest;
    }

    private long lostSlots(TreeShape shape, TreeDraw previous) {
        return shape.classes().stream().mapToLong(classShape -> previous.of(pools.get(classShape.index()).definition().id())
                .map(saved -> TreeDrawer.lostSlots(classShape, saved)).orElse(0L)).sum();
    }

    private int[] leftOut(List<ClassDraw> drawn, ToIntBiFunction<ClassPool, ClassDraw> count) {
        return IntStream.range(0, pools.size()).map(index -> count.applyAsInt(pools.get(index), drawn.get(index))).toArray();
    }

    private static int[] sum(int[] room, int[] more) {
        return IntStream.range(0, room.length).map(index -> room[index] + more[index]).toArray();
    }

    private static boolean isZero(int[] amounts) {
        return IntStream.of(amounts).allMatch(amount -> amount == 0);
    }

    private List<ClassDraw> drawAll(TreeShape shape, TreeDraw previous) {
        return shape.classes().stream().map(classShape -> {
            ClassPool pool = pools.get(classShape.index());
            return TreeDrawer.draw(pool, classShape, rules.maxCopiesPerSkill(), seed, previous.of(pool.definition().id()));
        }).toList();
    }

    private List<ClassDraw> keptWhereTheyFit(List<ClassDraw> fresh, List<ClassDraw> kept) {
        return IntStream.range(0, pools.size()).mapToObj(index -> TreeDrawer.leftOutNotables(pools.get(index), kept.get(index)).size()
                > TreeDrawer.leftOutNotables(pools.get(index), fresh.get(index)).size() ? fresh.get(index) : kept.get(index)).toList();
    }

    private Sized sized(int[] room) {
        int[] skills = pools.stream().mapToInt(pool -> pool.definition().skills().orElse(rules.nodesPerClass()) + pool.pairedKeystones()).toArray();
        int cap = limits.skillsPerSector().orElse(ShapeRequest.NO_CAP);
        int previousSkills = Integer.MAX_VALUE;
        while (true) {
            TreeShape shape = TreeShapeGenerator.generate(new ShapeRequest(budgets(skills, room), rules.portals(), limits.arcLevels(), cap, layout,
                    rules.wheelSlices()), seed);
            int totalSkills = shape.classes().stream().mapToInt(ClassShape::skillCount).sum();
            if (totalSkills >= previousSkills) {
                return new Sized(shape, room);
            }
            previousSkills = totalSkills;
            boolean fits = true;
            for (ClassShape classShape : shape.classes()) {
                ClassPool pool = pools.get(classShape.index());
                int excess = TreeDrawer.minorSlots(classShape) - MinorDeck.capacity(pool, rules.maxCopiesPerSkill());
                if (excess > 0) {
                    skills[classShape.index()] -= excess;
                    fits = false;
                }
            }
            if (fits) {
                return new Sized(shape, room);
            }
        }
    }

    private List<ClassBudget> budgets(int[] skills, int[] room) {
        List<ClassBudget> budgets = new ArrayList<>();
        for (int index = 0; index < pools.size(); index++) {
            ClassPool pool = pools.get(index);
            budgets.add(new ClassBudget(skills[index], Math.min(TreeShapeGenerator.MAX_KEYSTONES, pool.keystones().size()),
                    TreeDrawer.moonsByTier(pool), TreeDrawer.arcNotables(pool), room[index]));
        }
        return budgets;
    }
}
