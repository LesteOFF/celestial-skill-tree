package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import net.minecraft.Util;

import java.util.function.DoubleSupplier;

final class OpeningReveal {
    static final double GROW_SECONDS = 0.3;
    static final Pace GAME = new Pace(700, () -> Util.getMillis() / 1000.0);
    static Pace pace = GAME;

    record Pace(double pixelsPerSecond, DoubleSupplier seconds) {
    }

    private double startedAt = Double.NaN;
    private boolean finished;

    GraphRenderer.Fade fade(double originX, double originY, double maxDistance) {
        if (finished || ClientConfig.REDUCED_MOTION.get()) {
            return GraphRenderer.Fade.NONE;
        }
        Pace active = pace;
        double now = active.seconds().getAsDouble();
        if (Double.isNaN(startedAt)) {
            startedAt = now;
        }
        double elapsed = now - startedAt;
        double lastSeconds = maxDistance / active.pixelsPerSecond() + GROW_SECONDS;
        if (elapsed > lastSeconds) {
            finished = true;
            return GraphRenderer.Fade.NONE;
        }
        return (x, y) -> grown(elapsed - Math.hypot(x - originX, y - originY) / active.pixelsPerSecond());
    }

    static float grown(double secondsSinceWave) {
        return (float) Math.clamp(secondsSinceWave / GROW_SECONDS, 0, 1);
    }
}
