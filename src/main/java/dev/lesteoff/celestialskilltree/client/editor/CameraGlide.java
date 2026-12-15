package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.Util;

final class CameraGlide {
    private static final double SECONDS = 0.45;

    private Vec2 from;
    private Vec2 to;
    private long startedAt;

    void to(Camera camera, Vec2 target) {
        from = new Vec2(camera.centerX(), camera.centerY());
        to = target;
        startedAt = Util.getMillis();
    }

    void stop() {
        to = null;
    }

    void step(Camera camera) {
        if (to == null) {
            return;
        }
        double progress = Math.min(1, (Util.getMillis() - startedAt) / 1000.0 / SECONDS);
        double eased = CubicBezier.FREIO_LONGO.ease(progress);
        camera.centerOn(from.x() + (to.x() - from.x()) * eased, from.y() + (to.y() - from.y()) * eased);
        if (progress >= 1) {
            to = null;
        }
    }
}
