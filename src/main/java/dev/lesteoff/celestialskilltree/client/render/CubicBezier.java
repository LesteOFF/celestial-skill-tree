package dev.lesteoff.celestialskilltree.client.render;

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
