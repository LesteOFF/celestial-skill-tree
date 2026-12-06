package dev.lesteoff.celestialskilltree.client.summon;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShadowSkinTest {
    private static final int SIZE = 64;
    private static final int GRAY = 0xFF808080;
    private static final int BLACK = 0xFF000000;
    private static final int EYE = 20 * SIZE + 20;

    private static int[] faceTexture() {
        int[] pixels = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE / 2; y++) {
            for (int x = 0; x < SIZE; x++) {
                pixels[y * SIZE + x] = GRAY;
            }
        }
        pixels[EYE] = BLACK;
        return pixels;
    }

    private static int core(int[] skin, int pixel) {
        return skin[pixel / SIZE * SIZE * 2 + pixel % SIZE];
    }

    private static int shell(int[] skin, int pixel) {
        return skin[pixel / SIZE * SIZE * 2 + SIZE + pixel % SIZE];
    }

    @Test
    void darkFeaturesGlowThroughAHoleInTheShell() {
        int[] skin = ShadowSkin.build(faceTexture(), SIZE, SIZE);
        assertEquals(0xFFFFFFFF, core(skin, EYE));
        assertEquals(0, shell(skin, EYE));
    }

    @Test
    void transparentPixelsStayTransparentInBothLayers() {
        int[] skin = ShadowSkin.build(faceTexture(), SIZE, SIZE);
        int hidden = 50 * SIZE + 10;
        assertEquals(0, core(skin, hidden));
        assertEquals(0, shell(skin, hidden));
    }

    @Test
    void theShellIsMostlySolidSmokeWithSomeCracks() {
        int[] skin = ShadowSkin.build(faceTexture(), SIZE, SIZE);
        long holes = IntStream.range(0, SIZE * SIZE / 2).filter(pixel -> shell(skin, pixel) == 0).count();
        assertTrue(holes > 0 && holes < SIZE * SIZE / 2 / 4, "holes: " + holes);
        assertTrue(IntStream.range(0, SIZE * SIZE / 2).allMatch(pixel -> (core(skin, pixel) >>> 24) == 0xFF));
    }

    @Test
    void anAnimationFrameWithOtherColorsKeepsTheSameCracks() {
        int[] frame = faceTexture();
        frame[5 * SIZE + 5] = 0xFF707070;
        assertArrayEquals(holes(ShadowSkin.build(faceTexture(), SIZE, SIZE)), holes(ShadowSkin.build(frame, SIZE, SIZE)));
    }

    @Test
    void brightFeaturesOnADarkBodyGlowToo() {
        int[] pixels = new int[SIZE * SIZE];
        java.util.Arrays.fill(pixels, 0xFF101010);
        pixels[EYE] = 0xFF0000FF;
        pixels[EYE + 1] = 0xFF0000FF;
        int[] skin = ShadowSkin.build(pixels, SIZE, SIZE);
        assertEquals(0, shell(skin, EYE));
        assertEquals(0, shell(skin, EYE + 1));
    }

    @Test
    void aBusyTextureOnlyOpensItsStrongestFeatures() {
        int[] pixels = new int[SIZE * SIZE];
        for (int pixel = 0; pixel < pixels.length; pixel++) {
            pixels[pixel] = (pixel / SIZE + pixel % SIZE) % 2 == 0 ? 0xFFF0F0F0 : 0xFF000000;
        }
        int[] skin = ShadowSkin.build(pixels, SIZE, SIZE);
        long holes = IntStream.range(0, SIZE * SIZE).filter(pixel -> shell(skin, pixel) == 0).count();
        assertTrue(holes < SIZE * SIZE / 5, "holes: " + holes);
    }

    @Test
    void eyeMaskHighlightsDarkFeaturesOverOpaqueBlack() {
        int[] mask = ShadowSkin.eyeMask(faceTexture(), SIZE, SIZE);
        assertEquals(0xFFFFFFFF, mask[EYE]);
        assertEquals(0xFF000000, mask[0]);
    }

    private static boolean[] holes(int[] skin) {
        boolean[] holes = new boolean[SIZE * SIZE];
        for (int pixel = 0; pixel < holes.length; pixel++) {
            holes[pixel] = shell(skin, pixel) == 0;
        }
        return holes;
    }
}
