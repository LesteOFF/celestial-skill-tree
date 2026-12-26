package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.AllyMode;
import dev.lesteoff.celestialskilltree.progression.MarkPhase;
import dev.lesteoff.celestialskilltree.progression.MarkRules;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import dev.lesteoff.celestialskilltree.server.Gestures;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class SoulMarks {
    private static final String REFUSED = "hud.celestialskilltree.summoner.mark.refused";
    private static final int STRUCK_TICKS = 60;
    private static final int SYNC_TICKS = 4;
    private static final int SMOULDER_TICKS = 10;
    private static final int PROVOKE_TICKS = 20;
    private static final int REACH = 1;
    private static final double TAUNTED_PACE = 0.5;
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private static final class Mark {
        private final Mob mob;
        private final boolean boss;
        private double progress;
        private long nearAt;
        private long struckAt = Long.MIN_VALUE / 2;
        private MarkPhase phase = MarkPhase.FILLING;
        private boolean pathOpen = true;
        private List<WrappedGoal> fears = List.of();

        private Mark(Mob mob, long now) {
            this.mob = mob;
            this.boss = SoulSpecies.isBoss(mob.getType());
            this.nearAt = now;
        }

        private int stage() {
            return MarkRules.stage(progress);
        }

        private boolean full() {
            return progress >= 1;
        }

        private String species() {
            return SoulSpecies.key(mob.getType());
        }
    }

    private SoulMarks() {
    }

    public static void mark(ServerPlayer player) {
        AllyOrders.aimedEnemy(player).ifPresent(aimed -> {
            if (!(aimed instanceof Mob mob) || !mark(player, mob)) {
                player.displayClientMessage(Component.translatable(REFUSED, aimed.getDisplayName()), true);
            }
        });
    }

    public static boolean mark(ServerPlayer player, Mob mob) {
        if (marked(player).filter(mob::equals).isPresent()) {
            return true;
        }
        Mark fresh = new Mark(mob, now(player));
        boolean owned = Allies.isAlly(mob) || mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null;
        if (owned || !ClassRequests.isSummoner(player) || Extraction.busy(player) || hunterOf(mob).isPresent()
                || !near(player, fresh) || !SoulSpecies.eligible(player.serverLevel(), mob.getType())) {
            return false;
        }
        if (forget(player.getUUID())) {
            SoulSyncs.send(player);
        }
        MARKS.put(player.getUUID(), fresh);
        fresh.fears = MarkFury.embolden(mob);
        provoke(mob, player);
        scoutPath(fresh);
        Gestures.raised(player);
        mob.level().playSound(null, mob.blockPosition(), ModSounds.MARK.get(), SoundSource.PLAYERS, 1, 1);
        send(player, fresh);
        return true;
    }

    public static Optional<Mob> marked(ServerPlayer player) {
        return markOf(player).map(mark -> mark.mob);
    }

    public static double progress(ServerPlayer player) {
        return markOf(player).map(mark -> mark.progress).orElse(0.0);
    }

    public static Optional<MarkPhase> phase(ServerPlayer player) {
        return markOf(player).map(mark -> mark.phase);
    }

    public static void advance(ServerPlayer player, double amount) {
        markOf(player).ifPresent(mark -> {
            int before = mark.stage();
            mark.progress = Math.clamp(mark.progress + amount, 0, 1);
            ModAttachments.souls(player).recordMark(mark.species(), mark.progress);
            if (mark.stage() == before) {
                return;
            }
            MarkFury.hasten(mark.mob, ServerConfig.markRules().speedBonus(mark.stage(), resistance(player)));
            if (mark.stage() > before) {
                MarkFury.outburst(mark.mob);
            }
            if (mark.full()) {
                unleash(player, mark.mob);
            }
        });
    }

    static boolean spares(Entity ally, Entity target) {
        return !MARKS.isEmpty() && Allies.ownerOf(ally).filter(SoulMarks::taunts).flatMap(SoulMarks::markOf)
                .filter(mark -> mark.mob == target && !mark.full()).isPresent();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (UUID hunter : List.copyOf(MARKS.keySet())) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(hunter);
            if (player == null) {
                forget(hunter);
            } else {
                tick(player, MARKS.get(hunter));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        hunterOf(victim).ifPresent(player -> {
            Mark mark = MARKS.get(player.getUUID());
            boolean won = mark.full() && credited(player, event.getSource(), victim);
            if (won) {
                end(player, mark, MarkPhase.TAKEN);
                Extraction.claim(player, victim);
            } else {
                lose(player, mark);
            }
        });
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        hunterOf(attacker).ifPresent(player -> {
            Mark mark = MARKS.get(player.getUUID());
            if (event.getEntity() == player) {
                mark.struckAt = now(player);
            }
            event.setAmount((float) (event.getAmount() * (1 + ServerConfig.markRules().damageBonus(mark.stage(), resistance(player)))));
        });
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        MARKS.clear();
    }

    private static void tick(ServerPlayer player, Mark mark) {
        if (!player.isAlive() || player.level() != mark.mob.level() || !mark.mob.isAlive()) {
            lose(player, mark);
            return;
        }
        MarkRules rules = ServerConfig.markRules();
        long now = now(player);
        double pace = 0;
        boolean near = near(player, mark);
        if (near) {
            mark.nearAt = now;
            if (now % PROVOKE_TICKS == 0) {
                holdAttention(player, mark);
                scoutPath(mark);
            }
            pace = mark.full() ? 0 : pace(player, mark, now);
            advance(player, pace * rules.fillPerTick(mark.boss, player.getAttributeValue(ModAttributes.MARK_SPEED)));
        } else if (now - mark.nearAt > rules.graceTicks(player.getAttributeValue(ModAttributes.MARK_GRACE))) {
            advance(player, -rules.drainPerTick());
            if (mark.progress <= 0) {
                end(player, mark, MarkPhase.LOST);
                return;
            }
        }
        mark.phase = MarkPhase.of(near, mark.full(), pace > 0);
        if (now % SMOULDER_TICKS == 0) {
            MarkFury.smoulder(mark.mob, mark.stage());
        }
        if (now % SYNC_TICKS == 0) {
            send(player, mark);
        }
    }

    private static double pace(ServerPlayer player, Mark mark, long now) {
        LivingEntity target = mark.mob.getTarget();
        if (now - mark.struckAt < STRUCK_TICKS || target == player && reaches(mark, player)) {
            return 1;
        }
        boolean taunted = target != null && taunts(player) && Allies.ownerOf(target).filter(player::equals).isPresent();
        return taunted && reaches(mark, target) ? TAUNTED_PACE : 0;
    }

    private static boolean reaches(Mark mark, LivingEntity target) {
        Mob mob = mark.mob;
        if (mob.isWithinMeleeAttackRange(target)) {
            return true;
        }
        boolean stuckInVehicle = mob.getVehicle() != null && !(mob.getVehicle() instanceof LivingEntity);
        return !stuckInVehicle && mark.pathOpen;
    }

    private static void scoutPath(Mark mark) {
        LivingEntity target = mark.mob.getTarget();
        Path path = target == null ? null : mark.mob.getNavigation().createPath(target, REACH);
        if (path != null) {
            mark.pathOpen = path.canReach();
        }
    }

    private static void holdAttention(ServerPlayer player, Mark mark) {
        if (taunts(player) && !mark.full()) {
            List<Mob> shadows = Allies.of(player).stream().filter(ally -> ally.level() == mark.mob.level()).toList();
            shadows.stream().filter(ally -> ally.getTarget() == mark.mob).forEach(ally -> ally.setTarget(null));
            double range = ServerConfig.markRules().rangeOf(mark.boss);
            Optional<Mob> closest = shadows.stream().filter(ally -> ally.distanceToSqr(mark.mob) <= range * range)
                    .min(Comparator.comparingDouble(ally -> ally.distanceToSqr(mark.mob)));
            if (closest.isPresent()) {
                if (mark.mob.getTarget() == null || !Allies.isAlly(mark.mob.getTarget())) {
                    provoke(mark.mob, closest.get());
                }
                return;
            }
        }
        if (mark.mob.getTarget() == null) {
            provoke(mark.mob, player);
        }
    }

    private static void provoke(Mob mob, LivingEntity target) {
        if (target.canBeSeenAsEnemy()) {
            mob.setTarget(target);
            BrainAllies.provoke(mob, target);
        }
    }

    private static void unleash(ServerPlayer player, Mob mob) {
        provoke(mob, player);
        if (taunts(player) && AllyGoals.modeOf(player) != AllyMode.PASSIVE) {
            Allies.of(player).forEach(ally -> ally.setTarget(mob));
        }
    }

    private static boolean credited(ServerPlayer player, DamageSource source, LivingEntity victim) {
        Entity killer = source.getEntity();
        return killer == player || victim.getKillCredit() == player
                || killer != null && Allies.ownerOf(killer).filter(player::equals).isPresent();
    }

    private static void lose(ServerPlayer player, Mark mark) {
        end(player, mark, MarkPhase.LOST);
        player.level().playSound(null, player.blockPosition(), ModSounds.CONVERT_FAIL.get(), SoundSource.PLAYERS, 1, 1);
    }

    private static void end(ServerPlayer player, Mark mark, MarkPhase ending) {
        forget(player.getUUID());
        mark.phase = ending;
        send(player, mark);
        SoulSyncs.send(player);
    }

    private static boolean forget(UUID hunter) {
        Mark mark = MARKS.remove(hunter);
        if (mark != null) {
            MarkFury.hasten(mark.mob, 0);
            MarkFury.frighten(mark.mob, mark.fears);
        }
        return mark != null;
    }

    private static boolean near(ServerPlayer player, Mark mark) {
        double range = ServerConfig.markRules().rangeOf(mark.boss);
        return mark.mob.distanceToSqr(player) <= range * range;
    }

    private static boolean taunts(ServerPlayer player) {
        return player.getAttributeValue(ModAttributes.SHADOW_AGGRO) > 0;
    }

    private static double resistance(ServerPlayer player) {
        return player.getAttributeValue(ModAttributes.FURY_RESISTANCE);
    }

    private static Optional<Mark> markOf(ServerPlayer player) {
        return Optional.ofNullable(MARKS.get(player.getUUID()));
    }

    private static Optional<ServerPlayer> hunterOf(Entity mob) {
        if (MARKS.isEmpty() || mob == null || mob.getServer() == null) {
            return Optional.empty();
        }
        return MARKS.entrySet().stream().filter(entry -> entry.getValue().mob == mob).findFirst()
                .map(entry -> mob.getServer().getPlayerList().getPlayer(entry.getKey()));
    }

    private static long now(ServerPlayer player) {
        return player.serverLevel().getGameTime();
    }

    private static void send(ServerPlayer player, Mark mark) {
        SoulPayloads.MarkState state = new SoulPayloads.MarkState(mark.mob.getId(), (float) mark.progress, mark.phase);
        if (player.connection != null && player.connection.hasChannel(state)) {
            PacketDistributor.sendToPlayer(player, state);
        }
    }
}
