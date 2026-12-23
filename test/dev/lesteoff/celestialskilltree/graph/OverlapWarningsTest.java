package dev.lesteoff.celestialskilltree.graph;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class OverlapWarningsTest {
    private static final List<String> TYPES = List.of("minor", "major", "notable", "keystone");
    private static final int SKILLS = 300;
    private static final double MAP_SIDE = 400;
    private static final double MARGIN = 2;

    private static SkillGraphSnapshot crowdedTree(long seed) {
        Random random = new Random(seed);
        TestGraphs tree = new TestGraphs().sector("a");
        for (int i = 0; i < SKILLS; i++) {
            JsonObject position = tree.node("a/n" + i, "a", TYPES.get(random.nextInt(TYPES.size())), 1).getAsJsonObject("position");
            position.addProperty("x", random.nextDouble() * MAP_SIDE);
            position.addProperty("y", random.nextDouble() * MAP_SIDE);
            tree.edge("a/hub", "a/n" + i);
        }
        return tree.build();
    }

    private static List<String> comparingEveryPair(SkillGraphSnapshot graph) {
        List<SkillNodeDefinition> nodes = List.copyOf(graph.nodes().values());
        List<String> found = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            for (int j = i + 1; j < nodes.size(); j++) {
                double clearance = GraphValidator.radius(nodes.get(i)) + GraphValidator.radius(nodes.get(j)) + MARGIN;
                if (nodes.get(i).position().distanceTo(nodes.get(j).position()) < clearance) {
                    found.add("skill_nodes/" + nodes.get(i).id() + " visually overlaps '" + nodes.get(j).id() + "'");
                }
            }
        }
        return found;
    }

    @Test
    void findsTheSameOverlapsInTheSameOrderAsComparingEveryPair() {
        for (long seed = 0; seed < 5; seed++) {
            SkillGraphSnapshot graph = crowdedTree(seed);
            List<String> warned = new GraphValidator().validate(graph).issues().stream()
                    .filter(issue -> issue.message().startsWith("visually overlaps"))
                    .map(issue -> issue.source() + " " + issue.message()).toList();
            assertFalse(warned.isEmpty());
            assertEquals(comparingEveryPair(graph), warned);
        }
    }
}
