package dev.lesteoff.celestialskilltree.client.render;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class StarTrails {
    private static final double TRAIL_RANGE = 128.0;
    private static final double TRAIL_DRAG = 0.3;
    private static final double TRAIL_JITTER = 0.05;

    private StarTrails() {
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity star = event.getEntity();
        if (!(star instanceof FallingStar) || !star.level().isClientSide()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.cameraEntity == null || minecraft.cameraEntity.distanceToSqr(star) > TRAIL_RANGE * TRAIL_RANGE) {
            return;
        }
        int particles = switch (minecraft.options.particles().get()) {
            case ALL -> 3;
            case DECREASED -> 1;
            case MINIMAL -> 0;
        };
        Vec3 motion = star.getDeltaMovement();
        RandomSource random = star.getRandom();
        for (int i = 0; i < particles; i++) {
            star.level().addAlwaysVisibleParticle(ParticleTypes.FIREWORK, true, star.getX(), star.getY(), star.getZ(),
                    trailSpeed(motion.x, random), trailSpeed(motion.y, random), trailSpeed(motion.z, random));
        }
    }

    private static double trailSpeed(double motion, RandomSource random) {
        return -motion * TRAIL_DRAG + random.nextGaussian() * TRAIL_JITTER;
    }
}
