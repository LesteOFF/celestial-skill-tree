package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class AriseFlames {
    private static final int DRAW_IN_TICKS = 10;
    private static final int REOPEN_TICKS = 12;
    private static final int HOLD_TICKS = 2;
    private static final double FLOOR_PROBE = 1.35;

    private final LivingEntity body;
    private final Vec3 center;
    private final Vec3 side;
    private long drewInAt = -1;
    private long reopensAt;
    private double shown;
    private double lastSpread;
    private double drawFrom;

    AriseFlames(LivingEntity body, SoulPayloads.BossCorpse corpse, long now) {
        this.body = body;
        Vec3 facing = Vec3.directionFromRotation(0, corpse.yaw());
        this.center = corpse.position().add(facing.scale(Math.min(0.75, body.getBbWidth() * 0.5 + 0.18)));
        this.side = new Vec3(-facing.z, 0, facing.x);
        this.reopensAt = now;
    }

    void retract(long now) {
        drawFrom = shown;
        drewInAt = now;
        reopensAt = now + DRAW_IN_TICKS + HOLD_TICKS;
    }

    boolean retracting(long now) {
        return drewInAt >= 0 && now < drewInAt + DRAW_IN_TICKS;
    }

    void tick(ClientLevel level, SoulPayloads.BossCorpse corpse, boolean staged, boolean available, long now) {
        if (staged) {
            reopensAt = Math.max(reopensAt, now + 1);
        }
        if (retracting(now)) {
            shown = drawFrom * (1 - CubicBezier.PICO_SUAVE.ease(now, drewInAt, drewInAt + DRAW_IN_TICKS));
        } else {
            shown = available && !staged ? CubicBezier.GEO_ALL_DAY.ease(now, reopensAt, reopensAt + REOPEN_TICKS) : 0;
            lastSpread = width(corpse, now);
        }
        if (shown <= 0 || now % 2 != 0 || !Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().closerThan(center, 48)) {
            return;
        }
        emitPair(level, now);
    }

    private double width(SoulPayloads.BossCorpse corpse, long now) {
        var window = corpse.window();
        double remaining = Mth.clamp((window.expiresAt() - now) / (double) corpse.windowTicks(), 0, 1);
        double attempts = window.attemptsLeft() / (double) window.attemptsMax();
        double silhouette = Mth.clamp(body.getBbWidth() * 0.45 + body.getBbHeight() * 0.28, 0.70, 2.45);
        return silhouette * (0.57 + 0.43 * remaining * attempts);
    }

    private void emitPair(ClientLevel level, long now) {
        double centerY = floor(level, center) + 0.16;
        double bodyHeight = Mth.clamp(body.getBbHeight() * 0.24, 0.34, 1.35);
        for (int direction = -1; direction <= 1; direction += 2) {
            Vec3 outer = center.add(side.scale(direction * lastSpread));
            Vec3 at = center.lerp(outer, shown);
            double sideY = floor(level, outer) + bodyHeight;
            double flicker = Math.sin(now * 0.54 + direction) * 0.045 * shown;
            double y = Math.max(Mth.lerp(shown, centerY, sideY) + flicker, floor(level, at) + 0.14);
            emit(at, y, now);
        }
    }

    private double floor(ClientLevel level, Vec3 at) {
        BlockHitResult floor = level.clip(new ClipContext(at.add(0, FLOOR_PROBE, 0), at.add(0, -FLOOR_PROBE, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        return floor.getType() == HitResult.Type.BLOCK && !floor.isInside() && floor.getDirection() == Direction.UP
                ? floor.getLocation().y : center.y;
    }

    private static void emit(Vec3 at, double y, long now) {
        var particles = Minecraft.getInstance().particleEngine;
        var flame = particles.createParticle(ParticleTypes.SOUL_FIRE_FLAME, at.x, y, at.z, 0, 0.014, 0);
        if (flame != null) {
            flame.scale(2.15f).setLifetime(4);
        }
        if (now % 4 == 0) {
            var wisp = particles.createParticle(ParticleTypes.SOUL, at.x, y - 0.13, at.z, 0, 0.012, 0);
            if (wisp != null) {
                wisp.scale(0.90f).setLifetime(8);
            }
        }
    }
}
