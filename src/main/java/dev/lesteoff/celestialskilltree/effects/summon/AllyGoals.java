package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.progression.AllyMode;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Function;

public final class AllyGoals {
    private static final int STATION_PRIORITY = 1;
    private static final int RECENT_TICKS = 100;
    private static final int GUARD_SCAN_CHANCE = 10;
    private static final double FOLLOW_SLACK = 4;
    private static final double ARRIVED = 2;
    private static final double SPEED = 1.1;
    private static final Map<Mob, Vec3> ANCHORS = new WeakHashMap<>();

    private AllyGoals() {
    }

    public static void install(Mob ally) {
        SoulSpecies.targetSelector(ally).removeAllGoals(goal -> true);
        SoulSpecies.targetSelector(ally).addGoal(1, new AllyTarget(ally, owner -> AllyOrders.focusFor(owner, ally)
                .filter(focus -> focus.distanceToSqr(ally) <= square(ServerConfig.FOCUS_RANGE.get())).orElse(null)));
        SoulSpecies.targetSelector(ally).addGoal(2, new AllyTarget(ally, owner ->
                recent(owner.getLastHurtByMobTimestamp(), owner) ? owner.getLastHurtByMob() : null));
        SoulSpecies.targetSelector(ally).addGoal(3, new AllyTarget(ally, owner ->
                recent(owner.getLastHurtMobTimestamp(), owner) ? owner.getLastHurtMob() : null));
        SoulSpecies.targetSelector(ally).addGoal(4, new AllyTarget(ally, owner -> intruder(ally, owner)));
        if (SoulSpecies.brainDriven(ally)) {
            BrainAllies.prepare(ally);
        } else {
            SoulSpecies.goalSelector(ally).addGoal(STATION_PRIORITY, new Station(ally));
        }
        anchorHere(ally);
    }

    public static void anchorHere(Mob ally) {
        anchorAt(ally, ally.position());
    }

    static void anchorAt(Mob ally, Vec3 spot) {
        ANCHORS.put(ally, spot);
    }

    public static Optional<Vec3> anchorOf(Mob ally) {
        return Optional.ofNullable(ANCHORS.get(ally));
    }

    static Vec3 anchorFor(Mob ally, ServerPlayer owner) {
        return modeOf(owner) == AllyMode.GUARD ? ANCHORS.getOrDefault(ally, ally.position()) : owner.position();
    }

    static double slackFor(ServerPlayer owner) {
        return modeOf(owner) == AllyMode.GUARD ? ServerConfig.GUARD_RADIUS.get() / 2.0 : FOLLOW_SLACK;
    }

    static boolean strayedTooFar(Mob ally, ServerPlayer owner) {
        return modeOf(owner) != AllyMode.GUARD && ally.distanceToSqr(owner) > square(ServerConfig.FOLLOW_TELEPORT_DISTANCE.get());
    }

    static AllyMode modeOf(ServerPlayer owner) {
        return ModAttachments.souls(owner).mode();
    }

    private static boolean recent(int timestamp, ServerPlayer owner) {
        return owner.tickCount - timestamp < RECENT_TICKS;
    }

    private static LivingEntity intruder(Mob ally, ServerPlayer owner) {
        if (modeOf(owner) != AllyMode.GUARD || ally.getRandom().nextInt(GUARD_SCAN_CHANCE) != 0) {
            return null;
        }
        Vec3 anchor = ANCHORS.getOrDefault(ally, ally.position());
        double radius = ServerConfig.GUARD_RADIUS.get();
        return ally.level().getEntitiesOfClass(LivingEntity.class, new AABB(anchor, anchor).inflate(radius),
                        candidate -> candidate instanceof Enemy && candidate.isAlive() && !Allies.spares(ally, candidate)
                                && candidate.distanceToSqr(anchor) <= radius * radius)
                .stream().min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(anchor))).orElse(null);
    }

    private static double square(double value) {
        return value * value;
    }

    private static final class AllyTarget extends TargetGoal {
        private final Function<ServerPlayer, LivingEntity> wanted;
        private LivingEntity candidate;

        AllyTarget(Mob ally, Function<ServerPlayer, LivingEntity> wanted) {
            super(ally, false);
            this.wanted = wanted;
            setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            Optional<ServerPlayer> owner = Allies.ownerOf(mob).filter(player -> modeOf(player) != AllyMode.PASSIVE);
            candidate = owner.map(wanted).orElse(null);
            return candidate != null && candidate.isAlive() && candidate != mob.getTarget() && !Allies.spares(mob, candidate)
                    && !SoulMarks.spares(mob, candidate);
        }

        @Override
        public boolean canContinueToUse() {
            return Allies.ownerOf(mob).filter(player -> modeOf(player) != AllyMode.PASSIVE).isPresent() && super.canContinueToUse();
        }

        @Override
        public void start() {
            mob.setTarget(candidate);
            super.start();
        }
    }

    private static final class Station extends Goal {
        private final Mob ally;

        Station(Mob ally) {
            this.ally = ally;
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return idle() && anchorDistance().filter(distance -> distance > slack()).isPresent();
        }

        @Override
        public boolean canContinueToUse() {
            return idle() && anchorDistance().filter(distance -> distance > ARRIVED).isPresent();
        }

        @Override
        public void tick() {
            Allies.ownerOf(ally).ifPresent(owner -> {
                Vec3 anchor = anchorFor(ally, owner);
                if (strayedTooFar(ally, owner)) {
                    ally.getNavigation().stop();
                    ally.moveTo(owner.getX(), owner.getY(), owner.getZ(), ally.getYRot(), ally.getXRot());
                } else {
                    ally.getNavigation().moveTo(anchor.x, anchor.y, anchor.z, SPEED);
                }
            });
        }

        @Override
        public void stop() {
            ally.getNavigation().stop();
        }

        private boolean idle() {
            return ally.getTarget() == null || Allies.ownerOf(ally).filter(owner -> modeOf(owner) == AllyMode.PASSIVE).isPresent();
        }

        private Optional<Double> anchorDistance() {
            return Allies.ownerOf(ally).map(owner -> Math.sqrt(ally.distanceToSqr(anchorFor(ally, owner))));
        }

        private double slack() {
            return Allies.ownerOf(ally).map(AllyGoals::slackFor).orElse(FOLLOW_SLACK);
        }
    }
}
