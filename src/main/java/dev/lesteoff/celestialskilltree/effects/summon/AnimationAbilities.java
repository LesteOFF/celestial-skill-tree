package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class AnimationAbilities {
    private static final int AUTO_COOLDOWN_SECONDS = 20;
    private static final double AUTO_RANGE = 12;
    private static final int RELEASE_GRACE_TICKS = 10;
    private static final int ABILITY_RELEASE_TICKS = 100;
    private static final Map<Mob, Long> RELEASED_UNTIL = new WeakHashMap<>();
    private static boolean playing;

    private AnimationAbilities() {
    }

    public static boolean blocks(Object entity, Object animation) {
        return !playing && entity instanceof Mob ally && heldAttack(ally)
                .flatMap(name -> AnimationCatalog.of(ally.getClass()).flatMap(animated -> animated.named(name)))
                .filter(held -> held == animation).isPresent();
    }

    public static String readable(String attack) {
        return AnimationCatalog.readable(attack);
    }

    public static List<String> attacks(Class<?> type) {
        return AnimationCatalog.of(type).isPresent() ? AnimationCatalog.attacks(type) : MowzieAttacks.attacks(type);
    }

    static Optional<BrainProfiles.Ability> ability(Mob ally, String attack) {
        return Optional.of(attack).filter(attacks(ally.getClass())::contains).map(name -> new BrainProfiles.Ability(
                AnimationCatalog.readable(name), Items.FIRE_CHARGE, Optional.empty(), Optional.of(name), AUTO_COOLDOWN_SECONDS, AUTO_RANGE));
    }

    static Optional<BrainProfiles.Ability> autoAbility(Mob ally) {
        return AnimationCatalog.signatureAttack(ally.getClass()).or(() -> MowzieAttacks.signature(ally.getClass()))
                .flatMap(name -> ability(ally, name));
    }

    static boolean play(Mob ally, String name) {
        Optional<AnimationCatalog.Animated> animated = AnimationCatalog.of(ally.getClass());
        Optional<Object> animation = animated.flatMap(found -> found.named(name));
        long now = ally.level().getGameTime();
        if (animation.isPresent() && set(ally, animated.get(), animation.get())) {
            RELEASED_UNTIL.put(ally, now + AnimationCatalog.duration(animation.get()) + RELEASE_GRACE_TICKS);
            return true;
        }
        if (animation.isEmpty() && MowzieAttacks.force(ally, name)) {
            RELEASED_UNTIL.put(ally, now + ABILITY_RELEASE_TICKS);
            return true;
        }
        CelestialSkillTree.LOGGER.warn("{} could not play {} on command", ally.getType(), name);
        return false;
    }

    static void hold(ServerPlayer owner) {
        long now = owner.serverLevel().getGameTime();
        for (Mob ally : Allies.of(owner)) {
            if (now >= RELEASED_UNTIL.getOrDefault(ally, Long.MIN_VALUE)) {
                heldAttack(ally).ifPresent(name -> stopIfStarted(ally, name));
            }
        }
    }

    private static void stopIfStarted(Mob ally, String name) {
        Optional<AnimationCatalog.Animated> animated = AnimationCatalog.of(ally.getClass());
        if (animated.isPresent()) {
            animated.get().named(name).filter(held -> current(ally, animated.get()) == held).ifPresent(held -> set(ally, animated.get(), animated.get().none()));
        } else if (MowzieAttacks.active(ally).filter(name::equals).isPresent()) {
            MowzieAttacks.interrupt(ally, name);
        }
    }

    private static Optional<String> heldAttack(Mob ally) {
        if (!Allies.isAlly(ally) || Allies.ownerOf(ally).filter(owner -> AllyAbilities.held(owner, ally)).isEmpty()) {
            return Optional.empty();
        }
        return AllyAbilities.ability(ally).flatMap(BrainProfiles.Ability::animation);
    }

    private static boolean set(Mob ally, AnimationCatalog.Animated animated, Object animation) {
        playing = true;
        try {
            animated.setter().invoke(ally, animation);
            return true;
        } catch (ReflectiveOperationException | RuntimeException unplayable) {
            CelestialSkillTree.LOGGER.warn("Could not set an animation on {}", ally.getType(), unplayable);
            return false;
        } finally {
            playing = false;
        }
    }

    private static Object current(Mob ally, AnimationCatalog.Animated animated) {
        try {
            return animated.getter().invoke(ally);
        } catch (ReflectiveOperationException | RuntimeException unreadable) {
            return null;
        }
    }
}
