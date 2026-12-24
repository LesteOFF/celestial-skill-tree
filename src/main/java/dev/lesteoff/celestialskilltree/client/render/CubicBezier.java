package dev.lesteoff.celestialskilltree.client.render;

import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayList;
import java.util.List;

public final class CubicBezier {
    public static final CubicBezier PICO = new CubicBezier(0.825, 0, 0.15, 1);
    public static final CubicBezier PICO_SUAVE = new CubicBezier(0.695, 0, 0.29, 1);
    public static final CubicBezier ARRANQUE_TARDIO = new CubicBezier(1, 0, 0.75, 1);
    public static final CubicBezier FREIO_LONGO = new CubicBezier(0.35, 0, 0, 1);
    public static final CubicBezier GEO_ALL_DAY = new CubicBezier(0.37, 0, 0.33, 0.98);
    public static final CubicBezier PASSA_E_VOLTA = new CubicBezier(0.34, 1.56, 0.64, 1);

    private static final int NEWTON_STEPS = 8;
    private static final int BISECTION_STEPS = 30;
    private static final double EPSILON = 1e-7;

    private final double ax;
    private final double bx;
    private final double cx;
    private final double ay;
    private final double by;
    private final double cy;

    public CubicBezier(double x1, double y1, double x2, double y2) {
        cx = 3 * x1;
        bx = 3 * (x2 - x1) - cx;
        ax = 1 - cx - bx;
        cy = 3 * y1;
        by = 3 * (y2 - y1) - cy;
        ay = 1 - cy - by;
    }

    public double ease(double progress) {
        if (progress <= 0) {
            return 0;
        }
        if (progress >= 1) {
            return 1;
        }
        double s = parameterAt(progress);
        return ((ay * s + by) * s + cy) * s;
    }

    public double ease(double progress, double from, double to) {
        return ease((progress - from) / (to - from));
    }

    public static Vec2 point(Vec2 p0, Vec2 p1, Vec2 p2, Vec2 p3, double t) {
        double u = 1.0 - t;
        double u2 = u * u;
        double t2 = t * t;
        double w0 = u2 * u;
        double w1 = 3.0 * u2 * t;
        double w2 = 3.0 * u * t2;
        double w3 = t2 * t;
        return new Vec2(
                w0 * p0.x() + w1 * p1.x() + w2 * p2.x() + w3 * p3.x(),
                w0 * p0.y() + w1 * p1.y() + w2 * p2.y() + w3 * p3.y()
        );
    }

    public static List<Vec2> sample(Vec2 p0, Vec2 p1, Vec2 p2, Vec2 p3, int steps) {
        int count = Math.max(1, steps);
        List<Vec2> points = new ArrayList<>(count + 1);
        for (int i = 0; i <= count; i++) {
            points.add(point(p0, p1, p2, p3, (double) i / count));
        }
        return List.copyOf(points);
    }

    private double parameterAt(double x) {
        double s = x;
        for (int step = 0; step < NEWTON_STEPS; step++) {
            double error = ((ax * s + bx) * s + cx) * s - x;
            if (Math.abs(error) < EPSILON) {
                return s;
            }
            double slope = (3 * ax * s + 2 * bx) * s + cx;
            if (Math.abs(slope) < EPSILON) {
                break;
            }
            s -= error / slope;
        }
        double low = 0;
        double high = 1;
        s = x;
        for (int step = 0; step < BISECTION_STEPS; step++) {
            double value = ((ax * s + bx) * s + cx) * s;
            if (Math.abs(value - x) < EPSILON) {
                return s;
            }
            if (value < x) {
                low = s;
            } else {
                high = s;
            }
            s = (low + high) / 2;
        }
        return s;
    }
}
