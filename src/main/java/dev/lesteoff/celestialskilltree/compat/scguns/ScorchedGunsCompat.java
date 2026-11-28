package dev.lesteoff.celestialskilltree.compat.scguns;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.CombatEvents;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class ScorchedGunsCompat {
    public static final String MOD_ID = "scguns";
    private static final String RELOADED = "top.ribs.scguns.event.GunReloadEvent$Post";
    private static final String PROJECTILE_HIT = "top.ribs.scguns.event.GunProjectileHitEvent";
    private static final String BULLET = "top.ribs.scguns.entity.projectile.ProjectileEntity";
    private static final String DETAILED_HIT = "top.ribs.scguns.util.math.ExtendedEntityRayTraceResult";

    private ScorchedGunsCompat() {
    }

    public static void register() {
        Reflection.requireTypes(RELOADED, PROJECTILE_HIT, BULLET, DETAILED_HIT);
        OptionalEvents.listen(MOD_ID, RELOADED, ScorchedGunsCompat::onReloaded);
        OptionalEvents.listen(MOD_ID, PROJECTILE_HIT, ScorchedGunsCompat::onProjectileHit);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, EntityJoinLevelEvent.class,
                event -> OptionalEvents.guard(MOD_ID, () -> rememberBulletOrigin(event.getEntity())));
    }

    private static void onReloaded(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Triggers.fire(player, Triggers.ON_RELOAD, null);
        }
    }

    private static void onProjectileHit(Event event) {
        Object hit = Reflection.call(event, "getRayTrace");
        boolean headshot = Reflection.isInstance(DETAILED_HIT, hit) && (boolean) Reflection.call(hit, "isHeadshot");
        if (headshot && shooter(Reflection.call(event, "getProjectile")) instanceof ServerPlayer player) {
            Triggers.fire(player, Triggers.ON_HEADSHOT, ((EntityHitResult) hit).getEntity() instanceof LivingEntity victim ? victim : null);
        }
    }

    private static void rememberBulletOrigin(Entity entity) {
        boolean playerBullet = !entity.level().isClientSide() && Reflection.isInstance(BULLET, entity)
                && shooter(entity) instanceof ServerPlayer;
        if (playerBullet) {
            CombatEvents.rememberOrigin(entity);
        }
    }

    private static Object shooter(Object bullet) {
        return Reflection.call(bullet, "getShooter");
    }
}
