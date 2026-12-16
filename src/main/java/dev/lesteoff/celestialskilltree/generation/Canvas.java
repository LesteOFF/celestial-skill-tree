package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayList;
import java.util.List;

final class Canvas {
    static final double MIN_SPACING = 60;
    static final double LINK_CLEARANCE = 20;

    record Segment(Vec2 from, Vec2 to) {
        boolean touches(Vec2 point) {
            return from.equals(point) || to.equals(point);
        }

        double distanceTo(Vec2 point) {
            double dx = to.x() - from.x();
            double dy = to.y() - from.y();
            double lengthSquared = dx * dx + dy * dy;
            double along = lengthSquared == 0 ? 0 : ((point.x() - from.x()) * dx + (point.y() - from.y()) * dy) / lengthSquared;
            double clamped = Math.max(0, Math.min(1, along));
            return point.distanceTo(new Vec2(from.x() + clamped * dx, from.y() + clamped * dy));
        }
    }

    private final List<Vec2> points = new ArrayList<>();
    private final List<Segment> segments = new ArrayList<>();

    boolean fits(List<Vec2> newPoints, List<Segment> newSegments) {
        for (Vec2 point : newPoints) {
            if (points.stream().anyMatch(other -> other.distanceTo(point) < MIN_SPACING)
                    || segments.stream().anyMatch(segment -> segment.distanceTo(point) < LINK_CLEARANCE)) {
                return false;
            }
        }
        for (Segment segment : newSegments) {
            if (points.stream().anyMatch(point -> !segment.touches(point) && segment.distanceTo(point) < LINK_CLEARANCE)) {
                return false;
            }
        }
        return true;
    }

    void add(List<Vec2> newPoints, List<Segment> newSegments) {
        points.addAll(newPoints);
        segments.addAll(newSegments);
    }
}
