package dev.lesteoff.celestialskilltree.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

public final class RicochetTrail {
    private static final int LIFETIME = 16;

    private RicochetTrail() {
    }

    public static void draw(Vec3 start, Vec3 end) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.cameraEntity == null || client.cameraEntity.distanceToSqr(end) > 64 * 64) {
            return;
        }
        int density = switch (client.options.particles().get()) {
            case ALL -> 8;
            case DECREASED -> 4;
            case MINIMAL -> 0;
        };
        if (density == 0) {
            return;
        }
        int steps = Math.min(128, (int) Math.ceil(start.distanceTo(end) * density));
        for (int i = 0; i < steps; i++) {
            Vec3 point = start.lerp(end, (double) i / steps);
            spark(client, point, 1.6f, false);
            if (i % 2 == 0) {
                spark(client, point, 0.9f, true);
            }
        }
        spark(client, start, 3.5f, true);
        spark(client, end, 4.5f, true);
    }

    private static void spark(Minecraft client, Vec3 point, float scale, boolean core) {
        Particle spark = client.particleEngine.createParticle(ParticleTypes.END_ROD, point.x, point.y, point.z, 0, 0, 0);
        if (spark == null) {
            return;
        }
        spark.setColor(core ? 1f : 0.65f, core ? 0.94f : 0.32f, 1f);
        spark.setLifetime(LIFETIME);
        spark.scale(scale);
    }
}
