package dev.lesteoff.celestialskilltree.effects.summon;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

final class AnimationCatalog {
    private static final String SETTER = "setAnimation";
    private static final String GETTER = "getAnimation";
    private static final String DURATION = "getDuration";
    private static final String NONE = "NO_ANIMATION";
    private static final Pattern NOT_AN_ATTACK = Pattern.compile(
            "NO_ANIMATION|DEATH|DIE|IDLE|HURT|PHASE|SPAWN|SLEEP|WALK|ACTIVATE|STUN|AWAKE|EMERGE|RETREAT|POKED|BREAK|COUNTER|BLOCK|TAUNT|REST");
    private static final ClassValue<Optional<Animated>> ANIMATED = new ClassValue<>() {
        @Override
        protected Optional<Animated> computeValue(Class<?> type) {
            return discover(type);
        }
    };

    record Animated(Method setter, Method getter, Object none, Map<String, Object> animations) {
        Optional<Object> named(String name) {
            return Optional.ofNullable(animations.get(name));
        }
    }

    private AnimationCatalog() {
    }

    static Optional<Animated> of(Class<?> type) {
        return ANIMATED.get(type);
    }

    static List<String> attacks(Class<?> type) {
        return of(type).map(animated -> animated.animations().entrySet().stream()
                .filter(entry -> !NOT_AN_ATTACK.matcher(entry.getKey()).find())
                .sorted(Comparator.comparingInt((Map.Entry<String, Object> entry) -> duration(entry.getValue())).reversed())
                .map(Map.Entry::getKey).toList()).orElse(List.of());
    }

    static Optional<String> signatureAttack(Class<?> type) {
        return attacks(type).stream().findFirst();
    }

    static int duration(Object animation) {
        try {
            return (int) animation.getClass().getMethod(DURATION).invoke(animation);
        } catch (ReflectiveOperationException | RuntimeException unknown) {
            return 0;
        }
    }

    static String readable(String constant) {
        String words = constant.replace("_ANIMATION", "").replace("_ATTACK", "").replace("_ABILITY", "").replace('_', ' ').toLowerCase(Locale.ROOT).trim();
        return words.isEmpty() ? constant : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static Optional<Animated> discover(Class<?> type) {
        Optional<Method> setter = method(type, SETTER, 1);
        Optional<Method> getter = method(type, GETTER, 0);
        if (setter.isEmpty() || getter.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> animations = staticValues(type, setter.get().getParameterTypes()[0]);
        Object none = animations.get(NONE);
        return none == null ? Optional.empty() : Optional.of(new Animated(setter.get(), getter.get(), none, animations));
    }

    private static Map<String, Object> staticValues(Class<?> type, Class<?> valueType) {
        Map<String, Object> values = new LinkedHashMap<>();
        Deque<Class<?>> pending = new ArrayDeque<>(List.of(type));
        while (!pending.isEmpty()) {
            Class<?> current = pending.poll();
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && valueType.isAssignableFrom(field.getType()) && field.trySetAccessible()) {
                    read(field).ifPresent(value -> values.putIfAbsent(field.getName(), value));
                }
            }
            Optional.ofNullable(current.getSuperclass()).ifPresent(pending::add);
            pending.addAll(List.of(current.getInterfaces()));
        }
        return values;
    }

    private static Optional<Object> read(Field field) {
        try {
            return Optional.ofNullable(field.get(null));
        } catch (IllegalAccessException unreadable) {
            return Optional.empty();
        }
    }

    private static Optional<Method> method(Class<?> type, String name, int parameters) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == parameters && !method.isBridge() && method.trySetAccessible()) {
                    return Optional.of(method);
                }
            }
        }
        return Optional.empty();
    }
}
