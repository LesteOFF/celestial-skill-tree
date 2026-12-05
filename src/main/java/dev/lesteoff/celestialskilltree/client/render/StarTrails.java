package dev.lesteoff.celestialskilltree.client.render;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class StarTrails {
    private static final double TRAIL_RANGE = 128.0;
    private static final double TRAIL_DRAG = 0.3;
    private static final double TRAIL_JITTER = 0.05;

    private StarTrails() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.level == null || minecraft.cameraEntity == null || minecraft.isPaused()) {
            return;
        }
        int particles = switch (minecraft.options.particles().get()) {
            case ALL -> 3;
            case DECREASED -> 1;
            case MINIMAL -> 0;
        };
        if (particles == 0) {
            return;
        }
        for (Entity star : minecraft.level.entitiesForRendering()) {
            if (star instanceof FallingStar && minecraft.cameraEntity.distanceToSqr(star) <= TRAIL_RANGE * TRAIL_RANGE) {
                leaveTrail(star, particles);
            }
        }
    }

    private static void leaveTrail(Entity star, int particles) {
        Vec3 motion = star.getDeltaMovement();
        RandomSource random = star.level().getRandom();
        for (int i = 0; i < particles; i++) {
            star.level().addAlwaysVisibleParticle(ParticleTypes.FIREWORK, true, star.getX(), star.getY(), star.getZ(),
                    trailSpeed(motion.x, random), trailSpeed(motion.y, random), trailSpeed(motion.z, random));
        }
    }

    private static double trailSpeed(double motion, RandomSource random) {
        return -motion * TRAIL_DRAG + random.nextGaussian() * TRAIL_JITTER;
    }
}
