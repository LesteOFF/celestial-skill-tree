package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.TestGraphs;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.lesteoff.celestialskilltree.graph.TestGraphs.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparkRoutesTest {
    private static SkillGraphSnapshot line() {
        TestGraphs layout = new TestGraphs().sector("a");
        layout.minor("a/m1", "a");
        layout.minor("a/m2", "a");
        layout.edge("a/hub", "a/m1");
        layout.edge("a/m2", "a/m1");
        return layout.build();
    }

    @Test
    void eachConfirmedNodeGetsARouteFromAnAlreadyLitNeighbour() {
        List<SparkRoutes.Spark> sparks = SparkRoutes.of(line(), Set.of(id("a/hub")), List.of(id("a/m1"), id("a/m2")));

        assertEquals(2, sparks.size());
        assertEquals(List.of(new Vec2(0, 0), new Vec2(40, 0)), sparks.get(0).path());
        assertEquals(List.of(new Vec2(40, 0), new Vec2(80, 0)), sparks.get(1).path(), "a reversed edge still runs toward the new node");
        assertEquals(id("a/m2"), sparks.get(1).target().id(), "the spark ends on the node just learned");
    }

    @Test
    void theSparkFollowsTheDrawnCurveInsteadOfItsControlPoints() {
        SkillGraphSnapshot straight = line();
        SkillConnection curve = new SkillConnection("curve", id("a/hub"), id("a/m1"), false, "path",
                List.of(new Vec2(0, 40), new Vec2(40, 40)), false, Optional.empty());
        SkillGraphSnapshot curved = new SkillGraphSnapshot(straight.treeId(), straight.nodes().values(), List.of(curve),
                straight.sectors(), List.copyOf(straight.exclusiveGroups().values()));

        List<Vec2> path = SparkRoutes.of(curved, Set.of(id("a/hub")), List.of(id("a/m1"))).getFirst().path();

        assertEquals(new Vec2(0, 0), path.getFirst());
        assertEquals(new Vec2(40, 0), path.getLast());
        assertEquals(30, path.stream().mapToDouble(Vec2::y).max().orElseThrow(), 0.5, "the top of the drawn curve");
    }

    @Test
    void aStartingHubHasNoRoute() {
        assertTrue(SparkRoutes.of(line(), Set.of(), List.of(id("a/hub"))).isEmpty());
    }

    @Test
    void pointsAlongARouteFollowItsLength() {
        List<Vec2> route = List.of(new Vec2(0, 0), new Vec2(20, 0), new Vec2(20, 20));

        assertEquals(new Vec2(10, 0), SparkRoutes.along(route, 0.25));
        assertEquals(new Vec2(20, 10), SparkRoutes.along(route, 0.75));
        assertEquals(new Vec2(20, 20), SparkRoutes.along(route, 1));
        assertEquals(new Vec2(0, 0), SparkRoutes.along(route, -1));
    }

    @Test
    void aTabSwitchDarkensTheSkyThenBrightensItAgain() {
        assertEquals(0f, SkyTransition.darknessAt(0));
        assertEquals(0.5f, SkyTransition.darknessAt(SkyTransition.FADE_OUT_MILLIS / 2), 1e-6);
        assertEquals(1f, SkyTransition.darknessAt(SkyTransition.FADE_OUT_MILLIS));
        assertEquals(0.5f, SkyTransition.darknessAt(SkyTransition.FADE_OUT_MILLIS + SkyTransition.FADE_IN_MILLIS / 2), 1e-6);
        assertEquals(0f, SkyTransition.darknessAt(SkyTransition.FADE_OUT_MILLIS + SkyTransition.FADE_IN_MILLIS));
    }

    @Test
    void theOpeningWaveGrowsEachNodeOnlyOnceItArrives() {
        assertEquals(0f, OpeningReveal.grown(-0.2));
        assertEquals(1f, OpeningReveal.grown(5));
        assertTrue(OpeningReveal.grown(0.1) > 0 && OpeningReveal.grown(0.1) < 1);
    }
}
