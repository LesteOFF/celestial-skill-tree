package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.FastColor;

import java.util.Arrays;
import java.util.DoubleSummaryStatistics;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

final class PortraitPixels {
    private static final int SOLID_ALPHA = 96;
    private static final double DIMMEST_PEAK = 60;
    private static final double DARK_AVERAGE = 0.35;
    private static final double DARKEST_AVERAGE = 0.02;

    record Crop(int left, int top, int width, int height) {
    }

    private PortraitPixels() {
    }

    static Optional<Crop> crop(NativeImage image) {
        int left = image.getWidth();
        int top = image.getHeight();
        int right = -1;
        int bottom = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (FastColor.ABGR32.alpha(image.getPixelRGBA(x, y)) > 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        return right < 0 ? Optional.empty() : Optional.of(new Crop(left, top, right - left + 1, bottom - top + 1));
    }

    static NativeImage shrunk(NativeImage source, Crop crop, int width, int height) {
        NativeImage small = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            int top = crop.top() + y * crop.height() / height;
            int bottom = Math.max(top + 1, crop.top() + (y + 1) * crop.height() / height);
            for (int x = 0; x < width; x++) {
                int left = crop.left() + x * crop.width() / width;
                int right = Math.max(left + 1, crop.left() + (x + 1) * crop.width() / width);
                small.setPixelRGBA(x, y, average(source, left, top, right, bottom));
            }
        }
        return small;
    }

    private static int average(NativeImage source, int left, int top, int right, int bottom) {
        long alpha = 0;
        long red = 0;
        long green = 0;
        long blue = 0;
        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) {
                int pixel = source.getPixelRGBA(x, y);
                alpha += FastColor.ABGR32.alpha(pixel);
                red += FastColor.ABGR32.red(pixel);
                green += FastColor.ABGR32.green(pixel);
                blue += FastColor.ABGR32.blue(pixel);
            }
        }
        if (alpha == 0) {
            return 0;
        }
        return FastColor.ABGR32.color((int) (alpha / ((right - left) * (bottom - top))), straight(blue, alpha), straight(green, alpha), straight(red, alpha));
    }

    private static int straight(long premultiplied, long alpha) {
        return (int) Math.min(255, premultiplied * 255 / alpha);
    }

    static NativeImage flat(NativeImage source) {
        return source.mappedCopy(pixel -> pixel | 0xFFFFFF);
    }

    static NativeImage hull(NativeImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        boolean[] solid = new boolean[width * height];
        for (int i = 0; i < solid.length; i++) {
            solid[i] = FastColor.ABGR32.alpha(source.getPixelRGBA(i % width, i / width)) > SOLID_ALPHA;
        }
        boolean[] filled = SilhouetteMask.fillHoles(solid, width, height);
        NativeImage hull = new NativeImage(width, height, false);
        for (int i = 0; i < filled.length; i++) {
            hull.setPixelRGBA(i % width, i / width, filled[i] ? 0xFFFFFFFF : 0);
        }
        return hull;
    }

    static NativeImage soul(NativeImage source, int rgb) {
        DoubleSummaryStatistics lights = Arrays.stream(source.getPixelsRGBA()).filter(pixel -> FastColor.ABGR32.alpha(pixel) > 0)
                .mapToDouble(PortraitPixels::light).summaryStatistics();
        double peak = Math.max(DIMMEST_PEAK, lights.getMax());
        double lift = lift(lights.getAverage() / peak);
        IntUnaryOperator stain = pixel -> {
            double lit = Math.pow(light(pixel) / peak, lift);
            return FastColor.ABGR32.color(FastColor.ABGR32.alpha(pixel), stained(FastColor.ARGB32.blue(rgb), lit),
                    stained(FastColor.ARGB32.green(rgb), lit), stained(FastColor.ARGB32.red(rgb), lit));
        };
        return source.mappedCopy(stain);
    }

    private static double lift(double average) {
        return average >= DARK_AVERAGE ? 1 : Math.log(DARK_AVERAGE) / Math.log(Math.max(DARKEST_AVERAGE, average));
    }

    private static double light(int pixel) {
        return FastColor.ABGR32.red(pixel) * 0.3 + FastColor.ABGR32.green(pixel) * 0.55 + FastColor.ABGR32.blue(pixel) * 0.15;
    }

    private static int stained(int channel, double lit) {
        double full = channel * 0.92;
        double shade = lit < 0.5 ? 14 + (full - 14) * lit * 2 : full + (248 - full) * (lit - 0.5) * 1.1;
        return (int) Math.clamp(shade, 0, 255);
    }
}
