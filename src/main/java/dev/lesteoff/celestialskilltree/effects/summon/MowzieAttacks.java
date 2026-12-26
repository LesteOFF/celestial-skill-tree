package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

final class MowzieAttacks {
    private static final String HANDLER = "com.bobmowzie.mowziesmobs.server.ability.AbilityHandler";
    private static final String ABILITY_TYPE = "com.bobmowzie.mowziesmobs.server.ability.AbilityType";
    private static final String ACTIVE = "getActiveAbilityType";
    private static final Pattern NOT_AN_ATTACK = Pattern.compile("DIE|HURT|TALK|IDLE|LAUGH|SPAWN|BELLY|TEST|DISAPPEAR|GUARD|BLESS|BLOCK");
    private static final Optional<Api> API = load();
    private static final ClassValue<Map<String, Object>> TYPES = new ClassValue<>() {
        @Override
        protected Map<String, Object> computeValue(Class<?> type) {
            return API.map(api -> abilityTypes(type, api.abilityType())).orElse(Map.of());
        }
    };

    private record Api(Object handler, Class<?> abilityType, Method send, Method interrupt) {
    }

    private MowzieAttacks() {
    }

    static List<String> attacks(Class<?> type) {
        return TYPES.get(type).keySet().stream().filter(name -> !NOT_AN_ATTACK.matcher(name).find()).toList();
    }

    static Optional<String> signature(Class<?> type) {
        List<String> attacks = attacks(type);
        return attacks.isEmpty() ? Optional.empty() : Optional.of(attacks.getLast());
    }

    static boolean force(Mob ally, String name) {
        return call(ally, name, Api::send);
    }

    static void interrupt(Mob ally, String name) {
        call(ally, name, Api::interrupt);
    }

    static Optional<String> active(Mob ally) {
        try {
            Object active = ally.getClass().getMethod(ACTIVE).invoke(ally);
            return TYPES.get(ally.getClass()).entrySet().stream().filter(entry -> entry.getValue() == active).map(Map.Entry::getKey).findFirst();
        } catch (ReflectiveOperationException | RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    private static boolean call(Mob ally, String name, Function<Api, Method> method) {
        Optional<Object> type = Optional.ofNullable(TYPES.get(ally.getClass()).get(name));
        if (API.isEmpty() || type.isEmpty()) {
            return false;
        }
        try {
            method.apply(API.get()).invoke(API.get().handler(), ally, type.get());
            return true;
        } catch (ReflectiveOperationException | RuntimeException failed) {
            CelestialSkillTree.LOGGER.warn("Could not drive the {} ability of {}", name, ally.getType(), failed);
            return false;
        }
    }

    private static Optional<Api> load() {
        try {
            ClassLoader loader = MowzieAttacks.class.getClassLoader();
            Class<?> handlerType = Class.forName(HANDLER, false, loader);
            Class<?> abilityType = Class.forName(ABILITY_TYPE, false, loader);
            Object handler = handlerType.getField("INSTANCE").get(null);
            return Optional.of(new Api(handler, abilityType, handlerType.getMethod("sendAbilityMessage", LivingEntity.class, abilityType),
                    handlerType.getMethod("sendInterruptAbilityMessage", LivingEntity.class, abilityType)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError absent) {
            return Optional.empty();
        }
    }

    private static Map<String, Object> abilityTypes(Class<?> type, Class<?> abilityType) {
        Map<String, Object> types = new LinkedHashMap<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && abilityType.isAssignableFrom(field.getType()) && field.trySetAccessible()) {
                    try {
                        Optional.ofNullable(field.get(null)).ifPresent(value -> types.putIfAbsent(field.getName(), value));
                    } catch (IllegalAccessException unreadable) {
                        CelestialSkillTree.LOGGER.debug("Skipping ability {} of {}", field.getName(), type, unreadable);
                    }
                }
            }
        }
        return types;
    }
}
