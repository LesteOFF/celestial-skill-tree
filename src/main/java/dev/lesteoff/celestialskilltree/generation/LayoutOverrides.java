package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.List;
import java.util.Map;

public record LayoutOverrides(Map<String, Vec2> pins, List<Link> added, List<Pair> removed, List<SkillNodeDefinition> loose) {
    public static final LayoutOverrides EMPTY = new LayoutOverrides(Map.of(), List.of(), List.of(), List.of());

    public record Link(String a, String b, String style) {
    }

    public record Pair(String a, String b) {
        public boolean joins(String first, String second) {
            return (a.equals(first) && b.equals(second)) || (a.equals(second) && b.equals(first));
        }

        @Override
        public String toString() {
            return a + " - " + b;
        }
    }

    public boolean isEmpty() {
        return pins.isEmpty() && added.isEmpty() && removed.isEmpty() && loose.isEmpty();
    }
}
