package dev.lesteoff.celestialskilltree.client.summon;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

final class SoulStreams {
    private static final float DUST_SIZE = 1.1f;
    private static final double ARC_LIFT = 1.4;
    private static final double JITTER = 0.08;
    private static final double TRAIL_STEP = 0.06;
    private static final int TRAIL_LENGTH = 5;
    private static final double HAND_DROP = 0.45;
    private static final double HAND_REACH = 0.5;
    private static final double CHEST_DROP = 0.6;
    private static final double WISP_LIFT = 0.35;
    private static final int WISP_LENGTH = 3;
    private static final float WISP_SIZE = 0.6f;
    private static final double WISP_JITTER = 0.02;
    private static final int GATHERED_MOTES = 9;
    private static final int BURST_POINTS = 14;
    private static final double BURST_RADIUS = 0.24;
    private static final float BURST_SIZE = 0.7f;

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

    static void wisp(ClientLevel level, Vec3 from, Vec3 to, double head, int rgb) {
        Vec3 control = from.add(to).scale(0.5).add(0, WISP_LIFT, 0);
        for (int step = 0; step < WISP_LENGTH; step++) {
            double at = head - step * TRAIL_STEP;
            if (at >= 0 && at <= 1) {
                dust(level, bezier(from, control, to, at), rgb, WISP_SIZE, WISP_JITTER);
            }
        }
    }

    static void burst(ClientLevel level, Vec3 center, int rgb) {
        for (int point = 0; point < BURST_POINTS; point++) {
            double angle = Mth.TWO_PI * point / BURST_POINTS;
            double ring = BURST_RADIUS * (0.6 + 0.4 * level.getRandom().nextDouble());
            dust(level, center.add(Math.cos(angle) * ring, Math.sin(angle) * ring * 0.6, Math.sin(angle) * ring), rgb, BURST_SIZE, 0);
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

    static void vortex(ClientLevel level, Vec3 center, Vec3 axis, double radius, double length, double spin, int rgb,
                       Vec3 camera, double minCameraDistance) {
        for (Vec3 at : spiralPoints(center, axis, radius, length, spin, camera, minCameraDistance)) {
            dust(level, at, rgb, WISP_SIZE, WISP_JITTER);
        }
    }

    static List<Vec3> spiralPoints(Vec3 center, Vec3 axis, double radius, double length, double spin, Vec3 camera,
                                   double minCameraDistance) {
        Vec3 forward = axis.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : axis.normalize();
        Vec3 reference = Math.abs(forward.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = forward.cross(reference).normalize();
        Vec3 up = right.cross(forward).normalize();
        double minDistSqr = minCameraDistance * minCameraDistance;
        int points = 6;
        List<Vec3> result = new ArrayList<>(points);
        for (int point = 0; point < points; point++) {
            double share = (point + 0.5) / points;
            double angle = spin + Mth.TWO_PI * point / points;
            double ring = radius * (0.35 + 0.65 * share);
            Vec3 at = center.add(forward.scale(length * share))
                    .add(right.scale(Math.cos(angle) * ring))
                    .add(up.scale(Math.sin(angle) * ring));
            if (at.distanceToSqr(camera) >= minDistSqr) {
                result.add(at);
            }
        }
        return result;
    }

    static void gather(ClientLevel level, AABB body, double progress, int rgb) {
        Vec3 chest = body.getCenter();
        RandomSource random = level.getRandom();
        double pull = Mth.clamp((progress - 0.15) / 0.8, 0, 1);
        for (int mote = 0; mote < GATHERED_MOTES && progress > 0.15; mote++) {
            Vec3 edge = new Vec3(Mth.lerp(random.nextDouble(), body.minX, body.maxX), Mth.lerp(random.nextDouble(), body.minY, body.maxY),
                    Mth.lerp(random.nextDouble(), body.minZ, body.maxZ));
            dust(level, edge.lerp(chest, pull), mote % 3 == 0 ? rgb : 0x1A1628, WISP_SIZE, WISP_JITTER);
        }
    }

    static void fling(ClientLevel level, Vec3 from, Vec3 outward, int rgb, Vec3 camera, double minCameraDistance) {
        RandomSource random = level.getRandom();
        Vec3 direction = outward.lengthSqr() < 1.0E-6 ? new Vec3(0, -1, 0) : outward.normalize();
        double minDistSqr = minCameraDistance * minCameraDistance;
        for (int speck = 0; speck < 3; speck++) {
            Vec3 at = from.add((random.nextDouble() - 0.5) * 0.14, (random.nextDouble() - 0.5) * 0.14, (random.nextDouble() - 0.5) * 0.14);
            if (at.distanceToSqr(camera) >= minDistSqr) {
                dust(level, at, speck == 0 ? 0x1A1628 : rgb, WISP_SIZE, WISP_JITTER);
            }
        }
        Vec3 puff = from.add(direction.scale(0.08));
        if (puff.distanceToSqr(camera) >= minDistSqr) {
            level.addParticle(ParticleTypes.SMOKE, puff.x, puff.y, puff.z,
                    direction.x * 0.05 + (random.nextDouble() - 0.5) * 0.04,
                    direction.y * 0.03 - 0.02,
                    direction.z * 0.05 + (random.nextDouble() - 0.5) * 0.04);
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
        dust(level, at, rgb, DUST_SIZE, JITTER);
    }

    private static void dust(ClientLevel level, Vec3 at, int rgb, float size, double jitter) {
        RandomSource random = level.getRandom();
        Vector3f color = new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f);
        level.addParticle(new DustParticleOptions(color, size), at.x + random.nextGaussian() * jitter,
                at.y + random.nextGaussian() * jitter, at.z + random.nextGaussian() * jitter, 0, 0, 0);
    }

    private static Vec3 bezier(Vec3 from, Vec3 control, Vec3 to, double t) {
        double rest = 1 - t;
        return from.scale(rest * rest).add(control.scale(2 * rest * t)).add(to.scale(t * t));
    }
}
