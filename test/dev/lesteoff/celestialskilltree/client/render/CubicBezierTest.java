package dev.lesteoff.celestialskilltree.client.render;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CubicBezierTest {
    private static final double TOLERANCE = 1e-3;

    @Test
    void matchesTheCssEaseCurve() {
        CubicBezier cssEase = new CubicBezier(0.25, 0.1, 0.25, 1);
        assertEquals(0.8024, cssEase.ease(0.5), TOLERANCE);
    }

    @Test
    void everyHouseCurveStartsAtZeroEndsAtOneAndNeverGoesBack() {
        for (CubicBezier curve : List.of(CubicBezier.PICO, CubicBezier.PICO_SUAVE, CubicBezier.FREIO_LONGO,
                CubicBezier.ARRANQUE_TARDIO, CubicBezier.GEO_ALL_DAY)) {
            assertEquals(0, curve.ease(0), TOLERANCE);
            assertEquals(1, curve.ease(1), TOLERANCE);
            double previous = 0;
            for (int step = 1; step <= 100; step++) {
                double value = curve.ease(step / 100.0);
                assertTrue(value >= previous - 1e-9, "the curve goes back at " + step + "%");
                previous = value;
            }
        }
    }

    @Test
    void clampsOutsideTheUnitRange() {
        assertEquals(0, CubicBezier.PICO.ease(-0.5), TOLERANCE);
        assertEquals(1, CubicBezier.PICO.ease(1.5), TOLERANCE);
    }

    @Test
    void easesOnlyInsideItsWindow() {
        assertEquals(0, CubicBezier.FREIO_LONGO.ease(0.65, 0.7, 1.0), TOLERANCE);
        assertEquals(1, CubicBezier.FREIO_LONGO.ease(1.0, 0.7, 1.0), TOLERANCE);
        assertEquals(CubicBezier.FREIO_LONGO.ease(0.5), CubicBezier.FREIO_LONGO.ease(0.85, 0.7, 1.0), TOLERANCE);
    }

    @Test
    void longBrakeIsFarAlongAtHalfTime() {
        assertTrue(CubicBezier.FREIO_LONGO.ease(0.5) > 0.8);
        assertTrue(CubicBezier.ARRANQUE_TARDIO.ease(0.5) < 0.2);
    }
}
