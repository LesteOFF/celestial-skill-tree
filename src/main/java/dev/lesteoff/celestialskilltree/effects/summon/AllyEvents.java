package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.neoforged.neoforge.network.PacketDistributor;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class AllyEvents {
    private static final int LIMIT_CHECK_TICKS = 20;
    private static final int DOMAIN_CHECK_TICKS = 10;
    private static final int ROSTER_TICKS = 4;

    private AllyEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || event.getEntity().level().isClientSide()) {
            return;
        }
        LivingEntity fallen = event.getEntity();
        if (fallen instanceof Mob ally && Allies.isAlly(ally)) {
            Allies.onAllyDied(ally);
        } else if (fallen instanceof ServerPlayer owner) {
            Allies.dismissAll(owner);
        }
        Entity killer = event.getSource().getEntity();
        boolean worthyPrey = !(fallen instanceof Player) && !Allies.isAlly(fallen);
        if (worthyPrey && killer != null && Allies.isAlly(killer)) {
            Allies.ownerOf(killer).ifPresent(owner -> {
                SoulProgress.grantXp(owner, Allies.markOf(killer).species(), fallen.getMaxHealth());
                ClassRequests.rewardKill(owner, BuiltInRegistries.ENTITY_TYPE.getKey(fallen.getType()).toString());
                Triggers.fire(owner, Triggers.ON_ALLY_KILL, fallen);
            });
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Start event) {
        if (event.getExplosion().getDirectSourceEntity() instanceof Creeper creeper && Allies.registered(creeper)) {
            Allies.onAllyDied(creeper);
        }
    }

    @SubscribeEvent
    public static void onAllyHurt(LivingDamageEvent.Post event) {
        if (Allies.isAlly(event.getEntity()) && event.getSource().getEntity() instanceof LivingEntity attacker) {
            Allies.ownerOf(event.getEntity()).ifPresent(owner -> Triggers.fire(owner, Triggers.ON_ALLY_HURT, attacker));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        LivingEntity victim = event.getEntity();
        boolean allyInvolved = attacker != null && (Allies.isAlly(attacker) || Allies.isAlly(victim));
        if (allyInvolved && (Allies.spares(attacker, victim) || SoulMarks.spares(attacker, victim))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target != null && Allies.isAlly(event.getEntity())
                && (Allies.spares(event.getEntity(), target) || SoulMarks.spares(event.getEntity(), target))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (Allies.isAlly(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        if (Allies.isAlly(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        boolean orphan = !event.getLevel().isClientSide() && event.getEntity().getTags().contains(Allies.SUMMONED_TAG)
                && !Allies.registered(event.getEntity());
        if (orphan) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob ally) || !Allies.registered(ally)) {
            return;
        }
        Allies.forget(ally);
        Allies.ownerOf(ally).ifPresent(SoulSyncs::send);
        if (!ally.isRemoved() && ally.getServer() != null) {
            ally.getServer().execute(() -> Allies.dismiss(ally));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && Allies.isAlly(event.getTarget())) {
            Allies.ownerOf(event.getTarget()).ifPresent(owner -> PacketDistributor.sendToPlayer(viewer,
                    Allies.look((Mob) event.getTarget(), owner)));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            Allies.dismissAll(owner);
            AllyRoster.forget(owner.getUUID());
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            Allies.dismissAll(owner);
        }
    }

    @SubscribeEvent
    public static void onAllyTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide() || !(mob.isOnFire() || mob.isNoAi()) || !Allies.isAlly(mob)) {
            return;
        }
        if (mob.isOnFire() && !mob.isInLava()) {
            mob.clearFire();
        }
        Allies.finishReveal(mob);
    }

    @SubscribeEvent
    public static void onOwnerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer owner)) {
            return;
        }
        if (owner.tickCount % DOMAIN_CHECK_TICKS == 0) {
            Allies.refreshDomain(owner);
        }
        if (owner.tickCount % LIMIT_CHECK_TICKS == 0) {
            Allies.enforceLimits(owner);
        }
        if (owner.tickCount % ROSTER_TICKS == 0) {
            AllyRoster.sync(owner);
        }
        AnimationAbilities.hold(owner);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        Allies.forgetEveryone();
        AllyRoster.forgetEveryone();
    }
}
