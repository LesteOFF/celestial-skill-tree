package dev.lesteoff.celestialskilltree.client.summon;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class SoulStreams {
    private static final float DUST_SIZE = 1.1f;
    private static final double ARC_LIFT = 1.4;
    private static final double JITTER = 0.08;
    private static final double TRAIL_STEP = 0.06;
    private static final int TRAIL_LENGTH = 5;
    private static final double HAND_DROP = 0.45;
    private static final double HAND_REACH = 0.5;
    private static final double CHEST_DROP = 0.6;

    private SoulStreams() {
    }

    static Vec3 hand(Entity owner) {
        return owner.getEyePosition().add(owner.getLookAngle().scale(HAND_REACH)).subtract(0, HAND_DROP, 0);
    }

    static Vec3 chest(Entity owner) {
        return owner.getEyePosition().subtract(0, CHEST_DROP, 0);
    }

    static void stream(ClientLevel level, Vec3 from, Vec3 to, double head, int rgb) {
        Vec3 control = from.add(to).scale(0.5).add(0, ARC_LIFT, 0);
        for (int step = 0; step < TRAIL_LENGTH; step++) {
            double at = head - step * TRAIL_STEP;
            if (at >= 0 && at <= 1) {
                dust(level, bezier(from, control, to, at), rgb);
            }
        }
        if (head >= 0 && head <= 1) {
            Vec3 tip = bezier(from, control, to, head);
            level.addParticle(ParticleTypes.SOUL, tip.x, tip.y, tip.z, 0, 0.01, 0);
        }
    }

    static void vortex(ClientLevel level, Vec3 center, double radius, double height, double spin, int rgb) {
        int points = 6;
        for (int point = 0; point < points; point++) {
            double angle = spin + Mth.TWO_PI * point / points;
            double y = height * point / points;
            dust(level, center.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius), rgb);
        }
    }

    static void rise(ClientLevel level, Vec3 center, double spread, int count, boolean smoke) {
        RandomSource random = level.getRandom();
        for (int particle = 0; particle < count; particle++) {
            double x = center.x + (random.nextDouble() - 0.5) * spread;
            double z = center.z + (random.nextDouble() - 0.5) * spread;
            level.addParticle(smoke ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SCULK_SOUL, x, center.y + random.nextDouble() * 0.3, z, 0,
                    0.04 + random.nextDouble() * 0.04, 0);
        }
    }

    private static void dust(ClientLevel level, Vec3 at, int rgb) {
        RandomSource random = level.getRandom();
        Vector3f color = new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f);
        level.addParticle(new DustParticleOptions(color, DUST_SIZE), at.x + random.nextGaussian() * JITTER,
                at.y + random.nextGaussian() * JITTER, at.z + random.nextGaussian() * JITTER, 0, 0, 0);
    }

    private static Vec3 bezier(Vec3 from, Vec3 control, Vec3 to, double t) {
        double rest = 1 - t;
        return from.scale(rest * rest).add(control.scale(2 * rest * t)).add(to.scale(t * t));
    }
}
