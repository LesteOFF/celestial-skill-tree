package dev.lesteoff.celestialskilltree.client.screen;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

final class SilhouetteMask {
    private SilhouetteMask() {
    }

    static boolean[] fillHoles(boolean[] solid, int width, int height) {
        boolean[] filled = new boolean[solid.length];
        Arrays.fill(filled, true);
        Deque<Integer> outside = new ArrayDeque<>();
        for (int i = 0; i < solid.length; i++) {
            int x = i % width;
            int y = i / width;
            if (x == 0 || y == 0 || x == width - 1 || y == height - 1) {
                leak(solid, filled, outside, i);
            }
        }
        while (!outside.isEmpty()) {
            int i = outside.pop();
            int x = i % width;
            if (x > 0) {
                leak(solid, filled, outside, i - 1);
            }
            if (x < width - 1) {
                leak(solid, filled, outside, i + 1);
            }
            if (i >= width) {
                leak(solid, filled, outside, i - width);
            }
            if (i < solid.length - width) {
                leak(solid, filled, outside, i + width);
            }
        }
        return filled;
    }

    private static void leak(boolean[] solid, boolean[] filled, Deque<Integer> outside, int i) {
        if (!solid[i] && filled[i]) {
            filled[i] = false;
            outside.push(i);
        }
    }
}
