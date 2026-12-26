package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.progression.AllyMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.ExpirableValue;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.warden.AngerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

public final class BrainAllies {
    private static final Field CHOSEN_TARGET = ObfuscationReflectionHelper.findField(Mob.class, "target");
    private static final long ANGER_TICKS = 600;
    private static final List<MemoryModuleType<?>> TARGET_MEMORIES = List.of(MemoryModuleType.ATTACK_TARGET, MemoryModuleType.NEAREST_ATTACKABLE);
    private static final List<MemoryModuleType<?>> ANGER_MEMORIES = List.of(MemoryModuleType.ANGRY_AT);
    private static final List<MemoryModuleType<?>> CLEAR_ON_NEW_TARGET = List.of(MemoryModuleType.WALK_TARGET);
    private static final int WARDEN_EXTRA_ANGER = 20;
    private static final float WALK_SPEED = 1;
    private static final int CLOSE_ENOUGH = 2;

    private BrainAllies() {
    }

    static void prepare(Mob ally) {
        if (ally instanceof AbstractPiglin piglin) {
            piglin.setImmuneToZombification(true);
        }
        if (ally instanceof Hoglin hoglin) {
            hoglin.setImmuneToZombification(true);
        }
    }

    public static void steer(ServerLevel level, LivingEntity entity) {
        if (entity instanceof Mob ally && Allies.isAlly(ally)) {
            Allies.ownerOf(ally).ifPresent(owner -> steer(level, ally, owner));
        }
    }

    private static void steer(ServerLevel level, Mob ally, ServerPlayer owner) {
        Brain<?> brain = ally.getBrain();
        BrainProfiles.Profile profile = BrainProfiles.of(ally.getType());
        forgetFriends(level, ally, brain);
        profile.keepFilled().forEach((memory, ticks) -> keepFilled(brain, memory, ticks));
        profile.ability().ifPresent(ability -> ability.cooldownMemory().ifPresent(memory -> AllyAbilities.steer(ally, owner, brain, ability, memory)));
        if (ally instanceof Warden warden) {
            calm(warden, owner);
        }
        Optional<LivingEntity> target = chosenTarget(ally).filter(LivingEntity::isAlive).filter(candidate -> !Allies.spares(ally, candidate));
        if (target.isPresent() && AllyGoals.modeOf(owner) != AllyMode.PASSIVE) {
            attack(ally, brain, profile, target.get());
            return;
        }
        concat(TARGET_MEMORIES, profile.targetMemories()).forEach(brain::eraseMemory);
        concat(ANGER_MEMORIES, profile.angerMemories()).forEach(brain::eraseMemory);
        walkHome(ally, owner, brain);
    }

    static void provoke(Mob mob, LivingEntity target) {
        if (SoulSpecies.brainDriven(mob)) {
            attack(mob, mob.getBrain(), BrainProfiles.of(mob.getType()), target);
        }
    }

    private static void attack(Mob ally, Brain<?> brain, BrainProfiles.Profile profile, LivingEntity target) {
        if (!brain.getMemory(MemoryModuleType.ATTACK_TARGET).filter(target::equals).isPresent()) {
            concat(CLEAR_ON_NEW_TARGET, profile.clearOnNewTarget()).forEach(brain::eraseMemory);
        }
        concat(TARGET_MEMORIES, profile.targetMemories()).forEach(memory -> remember(brain, memory, target));
        concat(ANGER_MEMORIES, profile.angerMemories()).forEach(memory -> rememberFor(brain, memory, target.getUUID(), ANGER_TICKS));
        if (ally instanceof Warden warden && !warden.getAngerLevel().isAngry()) {
            warden.increaseAngerAt(target, AngerLevel.ANGRY.getMinimumAnger() + WARDEN_EXTRA_ANGER, false);
        }
    }

    private static List<MemoryModuleType<?>> concat(List<MemoryModuleType<?>> defaults, List<MemoryModuleType<?>> extra) {
        return extra.isEmpty() ? defaults : Stream.concat(defaults.stream(), extra.stream()).toList();
    }

    @SuppressWarnings("unchecked")
    private static void remember(Brain<?> brain, MemoryModuleType<?> memory, Object value) {
        brain.setMemory((MemoryModuleType<Object>) memory, value);
    }

    @SuppressWarnings("unchecked")
    private static void rememberFor(Brain<?> brain, MemoryModuleType<?> memory, Object value, long ticks) {
        brain.setMemoryWithExpiry((MemoryModuleType<Object>) memory, value, ticks);
    }

    private static void keepFilled(Brain<?> brain, MemoryModuleType<?> memory, long ticks) {
        rememberFor(brain, memory, Unit.INSTANCE, ticks);
    }

    private static void forgetFriends(ServerLevel level, Mob ally, Brain<?> brain) {
        List<MemoryModuleType<?>> stale = brain.getMemories().entrySet().stream()
                .filter(memory -> memory.getValue().map(ExpirableValue::getValue).filter(value -> befriends(level, ally, value)).isPresent())
                .<MemoryModuleType<?>>map(Map.Entry::getKey).toList();
        stale.forEach(brain::eraseMemory);
    }

    private static boolean befriends(ServerLevel level, Mob ally, Object remembered) {
        Entity entity = remembered instanceof UUID id ? level.getEntity(id) : remembered instanceof Entity known ? known : null;
        return entity != null && Allies.spares(ally, entity);
    }

    private static void calm(Warden warden, ServerPlayer owner) {
        warden.clearAnger(owner);
        Allies.of(owner).forEach(warden::clearAnger);
    }

    private static void walkHome(Mob ally, ServerPlayer owner, Brain<?> brain) {
        if (AllyGoals.strayedTooFar(ally, owner)) {
            ally.getNavigation().stop();
            ally.moveTo(owner.getX(), owner.getY(), owner.getZ(), ally.getYRot(), ally.getXRot());
            return;
        }
        Vec3 anchor = AllyGoals.anchorFor(ally, owner);
        if (ally.distanceToSqr(anchor) > AllyGoals.slackFor(owner) * AllyGoals.slackFor(owner)) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(anchor, WALK_SPEED, CLOSE_ENOUGH));
        }
    }

    private static Optional<LivingEntity> chosenTarget(Mob ally) {
        try {
            return Optional.ofNullable((LivingEntity) CHOSEN_TARGET.get(ally));
        } catch (IllegalAccessException unreachable) {
            throw new IllegalStateException(unreachable);
        }
    }
}
