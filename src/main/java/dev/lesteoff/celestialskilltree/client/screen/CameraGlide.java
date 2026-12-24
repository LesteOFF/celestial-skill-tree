package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.Util;

public final class CameraGlide {
    private static final double SECONDS = 0.45;

    private Vec2 from;
    private Vec2 to;
    private double fromZoom;
    private double toZoom;
    private long startedAt;

    public void to(Camera camera, Vec2 target) {
        to(camera, target, camera.zoom);
    }

    public void to(Camera camera, Vec2 target, double zoom) {
        from = new Vec2(camera.centerX(), camera.centerY());
        to = target;
        fromZoom = camera.zoom;
        toZoom = zoom;
        startedAt = Util.getMillis();
    }

    public void stop() {
        to = null;
    }

    public void step(Camera camera) {
        if (to == null) {
            return;
        }
        double progress = ClientConfig.REDUCED_MOTION.get() ? 1 : Math.min(1, (Util.getMillis() - startedAt) / 1000.0 / SECONDS);
        double eased = CubicBezier.FREIO_LONGO.ease(progress);
        camera.zoom = fromZoom * Math.pow(toZoom / fromZoom, eased);
        camera.centerOn(from.x() + (to.x() - from.x()) * eased, from.y() + (to.y() - from.y()) * eased);
        if (progress >= 1) {
            to = null;
        }
    }
}
