package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.gametest.framework.GameTest;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GameTestSelection {
    private static final Map<String, List<Class<?>>> GROUPS = Map.ofEntries(
            Map.entry("skill", List.of(SkillGameTests.class, MirrorGameTests.class, DeathGameTests.class)),
            Map.entry("combat", List.of(AttributeGameTests.class, AttunementGameTests.class)),
            Map.entry("specialization", List.of(SpecializationWorldGameTests.class, SpecializationCatalogGameTests.class, SpecializationDrawGameTests.class)),
            Map.entry("api", List.of(ApiEventGameTests.class)),
            Map.entry("integration", List.of(IntegrationGameTests.class, ModularGearGameTests.class, TetraGameTests.class)),
            Map.entry("colonist", List.of(ColonistGameTests.class)),
            Map.entry("editor", List.of(EditorNetworkGameTests.class, EditorCommandGameTests.class,
                    EffectRecipeGameTests.class, ClipboardGameTests.class)),
            Map.entry("handtree", List.of(HandTreeGameTests.class, HandTreeOperationsGameTests.class,
                    TreeFolderGameTests.class, TreeOriginGameTests.class)),
            Map.entry("layout", List.of(LayoutGameTests.class, LayoutOverrideGameTests.class,
                    LegacyLayoutGameTests.class, TreeSizeGameTests.class)),
            Map.entry("shape", List.of(RealLayoutGameTests.class, ShapeGameTests.class, TreeDrawGameTests.class)),
            Map.entry("bridges", List.of(BridgeGameTests.class, BridgeRouteGameTests.class)),
            Map.entry("seed", List.of(SeedLayoutGameTests.class)),
            Map.entry("world", List.of(WorldGameTests.class, SkyCompatGameTests.class)),
            Map.entry("severe", List.of(SevereBugGameTests.class)),
            Map.entry("medium", List.of(MediumBugGameTests.class)),
            Map.entry("performance",List.of(PerformanceGameTests.class)),
            Map.entry("lang",List.of(LangGameTests.class)),
            Map.entry("bench", List.of(ServerBenchGameTests.class)),
            Map.entry("legendary", List.of(LegendaryArcanistArtificerColonistGameTests.class,
                    LegendaryBerserkerGuardianGameTests.class, LegendaryCatalogGameTests.class,
                    LegendaryDrawGameTests.class, LegendaryDuelistMarksmanGameTests.class,
                    LegendaryLayoutGameTests.class, LegendaryMageGameTests.class, LegendaryWorldGameTests.class,
                    StarOfWorldGameTests.class)));

    private static final Set<Class<?>> SELF_REGISTERED =
            Set.of(IntegrationGameTests.class, TetraGameTests.class, SkyCompatGameTests.class, ServerBenchGameTests.class);

    private static final Set<String> REQUESTED = Arrays.stream(System.getProperty("celestialskilltree.tests", "").split(","))
            .map(String::trim).filter(name -> !name.isEmpty()).collect(Collectors.toSet());

    private GameTestSelection() {
    }

    @SubscribeEvent
    static void registerSuites(RegisterGameTestsEvent event) {
        requireKnownNames();
        GROUPS.values().stream().flatMap(List::stream).filter(suite -> !SELF_REGISTERED.contains(suite))
                .forEach(suite -> register(event, suite));
    }

    static void register(RegisterGameTestsEvent event, Class<?> suite) {
        boolean wholeSuite = REQUESTED.isEmpty() || GROUPS.entrySet().stream()
                .anyMatch(group -> REQUESTED.contains(group.getKey()) && group.getValue().contains(suite));
        testsOf(suite).filter(test -> wholeSuite || REQUESTED.contains(test.getName())).forEach(event::register);
    }

    private static Stream<Method> testsOf(Class<?> suite) {
        return Arrays.stream(suite.getDeclaredMethods()).filter(method -> method.isAnnotationPresent(GameTest.class));
    }

    private static void requireKnownNames() {
        Set<String> known = new TreeSet<>(GROUPS.keySet());
        GROUPS.values().forEach(suites -> suites.stream().flatMap(GameTestSelection::testsOf)
                .forEach(test -> known.add(test.getName())));
        List<String> unknown = REQUESTED.stream().filter(name -> !known.contains(name)).toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown game tests " + unknown + "; groups: " + new TreeSet<>(GROUPS.keySet()));
        }
    }
}
