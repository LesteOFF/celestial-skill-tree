package dev.lesteoff.celestialskilltree.client.screen;

final class RowFigure {
    private static final double TALL = 1.25;
    private static final double HEAD_SHARE = 0.42;

    record Bust(double width, double height, double from, double to, double bottom) {
    }

    private RowFigure() {
    }

    static double share(double life, double height, double leastShown) {
        double lowest = Math.min(1, leastShown / height);
        return lowest + (1 - lowest) * life;
    }

    static Bust bust(double width, double height, double size, double widest) {
        if (height > width * TALL) {
            double side = Math.min(width, height * HEAD_SHARE);
            double margin = (width - side) / 2 / width;
            return new Bust(size, size, margin, 1 - margin, side / height);
        }
        double scale = Math.min(widest / width, size / height);
        return new Bust(width * scale, height * scale, 0, 1, 1);
    }
}
