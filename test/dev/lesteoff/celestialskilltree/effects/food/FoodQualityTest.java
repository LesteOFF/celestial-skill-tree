package dev.lesteoff.celestialskilltree.effects.food;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FoodQualityTest {
    private static DoubleSupplier draws(Double... values) {
        Deque<Double> queue = new ArrayDeque<>(Arrays.asList(values));
        return queue::removeFirst;
    }

    @Test
    void rollStopsAtTheFirstFailedDraw() {
        assertEquals(0, FoodQuality.roll(draws(0.5), 0.4, 0.5));
        assertEquals(1, FoodQuality.roll(draws(0.3, 0.3), 0.4, 0.5));
        assertEquals(2, FoodQuality.roll(draws(0.1, 0.1, 0.2), 0.4, 0.5));
        assertEquals(3, FoodQuality.roll(draws(0.0, 0.0, 0.0), 0.4, 0.5));
    }

    @Test
    void noChanceMeansPlainFood() {
        assertEquals(0, FoodQuality.roll(draws(0.0), 0.0, 0.5));
    }
}
