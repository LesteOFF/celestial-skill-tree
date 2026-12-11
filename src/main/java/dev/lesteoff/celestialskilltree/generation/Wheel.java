package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.Vec2;

record Wheel(int classCount) {
    static final double STAIR_STEP = 90;
    static final double ARC_STEP = 80;
    static final double LEVEL_DEPTH = 3 * STAIR_STEP;
    private static final double MIN_HUB_RADIUS = 450;
    private static final double MIN_HUB_SPACING = 300;
    private static final int MIN_FIRST_ARC_SLOTS = TreeShapeGenerator.MIN_ARC_SLOTS;
    private static final int RINGS_BELOW_FIRST_ARC = 2;
    private static final double TOP = -Math.PI / 2;
    private static final double COORDINATE_PRECISION = 10;
    private static final double ROUNDING_SLACK = 1e-6;

    double halfAngle() {
        return Math.PI / classCount;
    }

    double hubRadius() {
        if (classCount < 2) {
            return MIN_HUB_RADIUS;
        }
        double keepsHubsApart = MIN_HUB_SPACING / 2 / Math.sin(halfAngle());
        double fitsTheFirstArc = MIN_FIRST_ARC_SLOTS * ARC_STEP / (2 * halfAngle()) - RINGS_BELOW_FIRST_ARC * LEVEL_DEPTH;
        return Math.max(MIN_HUB_RADIUS, Math.max(keepsHubsApart, fitsTheFirstArc));
    }

    double innerRadius() {
        return hubRadius() + LEVEL_DEPTH;
    }

    double arcRadius(int level) {
        return innerRadius() + (level + 1) * LEVEL_DEPTH;
    }

    int capacityAt(double radius) {
        double usable = 2 * halfAngle() * radius - ARC_STEP;
        return (int) Math.floor(usable / ARC_STEP + ROUNDING_SLACK) + 1;
    }

    int arcCapacity(int level) {
        return capacityAt(arcRadius(level));
    }

    double angleAt(double radius, int position, int length) {
        return (position - (length - 1) / 2.0) * ARC_STEP / radius;
    }

    double arcAngle(int level, int position, int length) {
        boolean bridged = classCount > 1 && length > 1;
        double spread = bridged ? (double) (Math.max(length, arcCapacity(level)) - 1) / (length - 1) : 1;
        return angleAt(arcRadius(level), position, length) * spread;
    }

    Vec2 at(int classIndex, double radius, double angleFromAxis) {
        double angle = axis(classIndex) + angleFromAxis;
        return rounded(radius * Math.cos(angle), radius * Math.sin(angle));
    }

    Vec2 fanned(Vec2 origin, int classIndex, double distance, double degreesFromAxis) {
        double angle = axis(classIndex) + Math.toRadians(degreesFromAxis);
        return rounded(origin.x() + distance * Math.cos(angle), origin.y() + distance * Math.sin(angle));
    }

    private double axis(int classIndex) {
        return TOP + classIndex * 2 * halfAngle();
    }

    private static Vec2 rounded(double x, double y) {
        return new Vec2(Math.round(x * COORDINATE_PRECISION) / COORDINATE_PRECISION,
                Math.round(y * COORDINATE_PRECISION) / COORDINATE_PRECISION);
    }
}
