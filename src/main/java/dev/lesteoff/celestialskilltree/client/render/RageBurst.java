package dev.lesteoff.celestialskilltree.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

public final class RageBurst {
    private RageBurst() {
    }

    public static void draw(Vec3 center) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.cameraEntity == null || client.cameraEntity.distanceToSqr(center) > 64 * 64) {
            return;
        }
        int points = switch (client.options.particles().get()) {
            case ALL -> 128;
            case DECREASED -> 64;
            case MINIMAL -> 16;
        };
        for (int i = 0; i < points; i++) {
            double angle = (2 * Math.PI) * i / points;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            spark(client, center.add(x * 0.55, 0.35, z * 0.55), x * 0.48, 0.024, z * 0.48, 9, i % 2 == 0);
            if (i % 2 == 0) {
                double speed = 0.16 + client.level.random.nextDouble() * 0.14;
                spark(client, center.add(0, 0.65, 0), x * speed, client.level.random.nextDouble() * 0.28, z * speed, 15, false);
            }
        }
    }

    private static void spark(Minecraft client, Vec3 point, double x, double y, double z, int lifetime, boolean gold) {
        Particle spark = client.particleEngine.createParticle(ParticleTypes.END_ROD, point.x, point.y, point.z, 0, 0, 0);
        if (spark != null) {
            spark.setParticleSpeed(x, y, z);
            spark.setLifetime(lifetime);
            spark.setColor(1f, gold ? 0.7f : 0.16f, 0.035f);
            spark.scale(gold ? 2.6f : 2f);
        }
    }
}
