package dev.lesteoff.celestialskilltree.client.summon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SmokeNoiseTest {
    @Test
    void noiseHasNoJumpsBetweenNeighbours() {
        for (double x = -20; x < 20; x += 0.01) {
            assertTrue(Math.abs(SmokeNoise.cloud(x, 1.3, 2.7) - SmokeNoise.cloud(x + 0.01, 1.3, 2.7)) < 0.08);
        }
    }

    @Test
    void noiseStaysBetweenZeroAndOneAndVaries() {
        double lowest = 1;
        double highest = 0;
        for (double x = 0; x < 200; x += 0.37) {
            double value = SmokeNoise.cloud(x, x * 0.7, -x);
            lowest = Math.min(lowest, value);
            highest = Math.max(highest, value);
        }
        assertTrue(lowest >= 0 && highest <= 1);
        assertTrue(highest - lowest > 0.5);
    }
}
