package dev.lesteoff.celestialskilltree.client.summon;

import java.util.Random;
import java.util.stream.IntStream;

final class ShadowSkin {
    private static final int CORE_FLOOR = 120;
    private static final int CORE_RANGE = 110;
    private static final int HOT = 255;
    private static final int MIN_DROP = 50;
    private static final float DARK_RATIO = 0.4f;
    private static final float MAX_FEATURE_SHARE = 0.06f;
    private static final int CELLS_PER_CRACK = 60;
    private static final int MIN_CRACK = 5;
    private static final int MAX_CRACK = 11;
    private static final float TURN = 0.35f;
    private static final float BRANCH = 0.12f;
    private static final int[] SMOKE_DARK = {11, 10, 18};
    private static final int[] SMOKE_LIGHT = {42, 38, 64};
    private static final int[][] STEPS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private ShadowSkin() {
    }

    static int[] build(int[] source, int width, int height) {
        long seed = 31L * width + height;
        int[] luma = IntStream.of(source).map(abgr -> (abgr >>> 24) == 0 ? -1 : luma(abgr)).toArray();
        boolean[] features = features(luma, width, height);
        Canvas canvas = new Canvas(features, features.clone(), luma, width, height);
        canvas.crack(seed);
        int low = IntStream.of(luma).filter(value -> value >= 0).min().orElse(0);
        int span = Math.max(1, IntStream.of(luma).max().orElse(0) - low);
        int[] skin = new int[width * 2 * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = y * width + x;
                if (luma[pixel] < 0) {
                    continue;
                }
                int core = canvas.open()[pixel] ? HOT : CORE_FLOOR + CORE_RANGE * (luma[pixel] - low) / span;
                skin[y * width * 2 + x] = abgr(core, core, core);
                if (!canvas.open()[pixel]) {
                    skin[y * width * 2 + width + x] = smoke(x, y, seed);
                }
            }
        }
        return skin;
    }

    static int[] eyeMask(int[] source, int width, int height) {
        int[] luma = IntStream.of(source).map(abgr -> (abgr >>> 24) == 0 ? -1 : luma(abgr)).toArray();
        boolean[] features = features(luma, width, height);
        int[] mask = new int[width * height];
        for (int pixel = 0; pixel < mask.length; pixel++) {
            mask[pixel] = features[pixel] ? 0xFFFFFFFF : 0xFF000000;
        }
        return mask;
    }

    static int luma(int abgr) {
        return ((abgr & 0xFF) * 77 + ((abgr >> 8) & 0xFF) * 150 + ((abgr >> 16) & 0xFF) * 29) >> 8;
    }

    private static boolean[] features(int[] luma, int width, int height) {
        int[] contrast = new int[luma.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                contrast[y * width + x] = contrast(luma, width, height, x, y);
            }
        }
        return strongest(contrast, (int) Math.max(1, IntStream.of(luma).filter(value -> value >= 0).count() * MAX_FEATURE_SHARE));
    }

    private static int contrast(int[] luma, int width, int height, int x, int y) {
        int own = luma[y * width + x];
        int[] around = IntStream.of(neighbor(luma, width, height, x - 1, y), neighbor(luma, width, height, x + 1, y),
                neighbor(luma, width, height, x, y - 1), neighbor(luma, width, height, x, y + 1)).filter(value -> value >= 0).toArray();
        if (own < 0 || around.length == 0) {
            return 0;
        }
        int brightest = IntStream.of(around).max().getAsInt();
        if (brightest - own >= MIN_DROP && own <= brightest * DARK_RATIO) {
            return brightest - own;
        }
        int[] dark = IntStream.of(around).filter(value -> value <= own * DARK_RATIO).toArray();
        int surroundings = dark.length == 0 ? own : (int) IntStream.of(dark).average().getAsDouble();
        return dark.length * 2 > around.length && own - surroundings >= MIN_DROP ? own - surroundings : 0;
    }

    private static boolean[] strongest(int[] contrast, int limit) {
        boolean[] open = new boolean[contrast.length];
        IntStream.range(0, contrast.length).filter(pixel -> contrast[pixel] > 0).boxed()
                .sorted((a, b) -> Integer.compare(contrast[b], contrast[a])).limit(limit).forEach(pixel -> open[pixel] = true);
        return open;
    }

    private static int neighbor(int[] luma, int width, int height, int x, int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? -1 : luma[y * width + x];
    }

    private static int smoke(int x, int y, long seed) {
        float shade = 0.6f * noise(x / 2, y / 2, seed) + 0.4f * noise(x, y, seed + 1);
        return abgr(mix(0, shade), mix(1, shade), mix(2, shade));
    }

    private static int mix(int channel, float shade) {
        return Math.round(SMOKE_DARK[channel] + (SMOKE_LIGHT[channel] - SMOKE_DARK[channel]) * shade);
    }

    private static float noise(int x, int y, long seed) {
        long hash = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL;
        hash = (hash ^ hash >>> 31) * 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 29;
        return (hash & 0xFFFF) / 65535f;
    }

    private static int abgr(int red, int green, int blue) {
        return 0xFF000000 | blue << 16 | green << 8 | red;
    }

    private record Canvas(boolean[] features, boolean[] open, int[] luma, int width, int height) {
        void crack(long seed) {
            int[] opaque = IntStream.range(0, luma.length).filter(pixel -> luma[pixel] >= 0).toArray();
            for (int crack = 0; crack < opaque.length / CELLS_PER_CRACK; crack++) {
                Random random = new Random(seed * 31 + crack);
                int start = opaque[random.nextInt(opaque.length)];
                walk(start % width, start / width, random.nextInt(STEPS.length), MIN_CRACK + random.nextInt(MAX_CRACK - MIN_CRACK + 1), random);
            }
        }

        private void walk(int x, int y, int heading, int length, Random random) {
            for (int step = 0; step < length && solid(x, y); step++) {
                open[y * width + x] = true;
                if (random.nextFloat() < BRANCH) {
                    walk(x, y, turn(heading, random), length / 2, random);
                }
                int[] move = STEPS[random.nextFloat() < TURN ? turn(heading, random) : heading];
                x += move[0];
                y += move[1];
            }
        }

        private static int turn(int heading, Random random) {
            return (heading + (random.nextBoolean() ? 1 : 3)) % STEPS.length;
        }

        private boolean solid(int x, int y) {
            return x >= 0 && y >= 0 && x < width && y < height && luma[y * width + x] >= 0 && !nearFeature(x, y);
        }

        private boolean nearFeature(int x, int y) {
            for (int py = Math.max(0, y - 1); py <= Math.min(height - 1, y + 1); py++) {
                for (int px = Math.max(0, x - 1); px <= Math.min(width - 1, x + 1); px++) {
                    if (features[py * width + px]) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
