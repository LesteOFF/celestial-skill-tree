package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class LayoutRules {
    static final double MIN_SPACING = 60;
    static final double LINK_CLEARANCE = 20;

    record Edge(String a, String b) {
    }

    private LayoutRules() {
    }

    static List<String> tooClose(Map<String, Vec2> positions) {
        List<String> found = new ArrayList<>();
        List<Map.Entry<String, Vec2>> all = new ArrayList<>(positions.entrySet());
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                if (all.get(i).getValue().distanceTo(all.get(j).getValue()) < MIN_SPACING) {
                    found.add(all.get(i).getKey() + " ~ " + all.get(j).getKey());
                }
            }
        }
        return found;
    }

    static List<String> linksOverNodes(Map<String, Vec2> positions, List<Edge> edges) {
        List<String> found = new ArrayList<>();
        for (Edge edge : edges) {
            Vec2 from = positions.get(edge.a());
            Vec2 to = positions.get(edge.b());
            positions.forEach((id, point) -> {
                if (!id.equals(edge.a()) && !id.equals(edge.b()) && distanceToSegment(point, from, to) < LINK_CLEARANCE) {
                    found.add(edge.a() + "-" + edge.b() + " over " + id);
                }
            });
        }
        return found;
    }

    static Set<String> reachable(String start, List<Edge> edges) {
        Map<String, List<String>> adjacent = new HashMap<>();
        for (Edge edge : edges) {
            adjacent.computeIfAbsent(edge.a(), id -> new ArrayList<>()).add(edge.b());
            adjacent.computeIfAbsent(edge.b(), id -> new ArrayList<>()).add(edge.a());
        }
        Set<String> seen = new HashSet<>(Set.of(start));
        Deque<String> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            for (String next : adjacent.getOrDefault(queue.poll(), List.of())) {
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    private static double distanceToSegment(Vec2 point, Vec2 from, Vec2 to) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double lengthSquared = dx * dx + dy * dy;
        double along = lengthSquared == 0 ? 0 : ((point.x() - from.x()) * dx + (point.y() - from.y()) * dy) / lengthSquared;
        double clamped = Math.max(0, Math.min(1, along));
        return point.distanceTo(new Vec2(from.x() + clamped * dx, from.y() + clamped * dy));
    }
}
