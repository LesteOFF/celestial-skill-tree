package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class GameTestSuites {
    private static final String FILTER_PROPERTY = "celestialskilltree.gametest";
    private static final String BENCH_PROPERTY = "celestialskilltree.bench";

    enum Suite {
        API("api", ApiEventGameTests.class),
        ATTRIBUTES("attributes", AttributeGameTests.class),
        ATTUNEMENT("attunement", AttunementGameTests.class),
        SKILLS("skills", SkillGameTests.class),
        WORLD("world", WorldGameTests.class),
        SUMMON("summon", SummonGameTests.class),
        ARISE("arise", AriseGameTests.class),
        INTEGRATION("integration", IntegrationGameTests.class, IntegrationGameTests::available, true),
        SKY("sky", SkyCompatGameTests.class, SkyCompatGameTests::available, true),
        BENCH("bench", ServerBenchGameTests.class, () -> true, false);

        private final String key;
        private final Class<?> testClass;
        private final BooleanSupplier available;
        private final boolean includedByDefault;

        Suite(String key, Class<?> testClass) {
            this(key, testClass, () -> true, true);
        }

        Suite(String key, Class<?> testClass, BooleanSupplier available, boolean includedByDefault) {
            this.key = key;
            this.testClass = testClass;
            this.available = available;
            this.includedByDefault = includedByDefault;
        }

        String key() {
            return key;
        }

        Class<?> testClass() {
            return testClass;
        }

        boolean isAvailable() {
            return available.getAsBoolean();
        }

        boolean isIncludedByDefault() {
            return includedByDefault;
        }
    }

    private GameTestSuites() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        String filter = System.getProperty(FILTER_PROPERTY, "");
        boolean bench = Boolean.getBoolean(BENCH_PROPERTY);
        Set<Method> selected = resolve(filter, bench);
        selected.forEach(event::register);
        if (!filter.isBlank()) {
            CelestialSkillTree.LOGGER.info("Registered {} gametest(s) matching filter '{}'", selected.size(), filter);
        }
    }

    static Set<Method> resolve(String rawFilter, boolean bench) {
        List<String> tokens = parseTokens(rawFilter);
        Set<Method> selected = new LinkedHashSet<>();
        if (tokens.isEmpty()) {
            for (Suite suite : Suite.values()) {
                if ((suite.isIncludedByDefault() || (bench && suite == Suite.BENCH)) && suite.isAvailable()) {
                    selected.addAll(testMethods(suite.testClass()));
                }
            }
            return selected;
        }
        for (String token : tokens) {
            Set<Method> matched = matchToken(token);
            if (matched.isEmpty()) {
                throw new IllegalArgumentException("Unknown gametest filter '" + token + "'. Known suites: " + knownSuites());
            }
            selected.addAll(matched);
        }
        return selected;
    }

    static String knownSuites() {
        return Arrays.stream(Suite.values()).map(Suite::key).collect(Collectors.joining(", "));
    }

    private static List<String> parseTokens(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(token -> !token.isEmpty())
                .toList();
    }

    private static Set<Method> matchToken(String token) {
        String lower = token.toLowerCase(Locale.ROOT).replace(':', '.').replace('#', '.');
        for (Suite suite : Suite.values()) {
            if (suite.key().equals(lower)) {
                if (!suite.isAvailable()) {
                    throw new IllegalStateException("Gametest suite '" + suite.key() + "' requires optional mods that are not loaded");
                }
                return testMethods(suite.testClass());
            }
        }
        Set<Method> matched = new LinkedHashSet<>();
        for (Suite suite : Suite.values()) {
            if (!suite.isAvailable()) {
                continue;
            }
            String className = suite.testClass().getSimpleName().toLowerCase(Locale.ROOT);
            for (Method method : testMethods(suite.testClass())) {
                String methodName = method.getName().toLowerCase(Locale.ROOT);
                String qualified = className + "." + methodName;
                if (className.equals(lower) || methodName.equals(lower) || qualified.equals(lower)
                        || qualified.contains(lower)) {
                    matched.add(method);
                }
            }
        }
        return matched;
    }

    private static Set<Method> testMethods(Class<?> testClass) {
        Set<Method> methods = new LinkedHashSet<>();
        for (Method method : testClass.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GameTest.class)) {
                methods.add(method);
            }
        }
        return methods;
    }
}
