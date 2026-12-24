package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.compat.astralsorcery.AstralSorceryCompat;
import dev.lesteoff.celestialskilltree.compat.nomansland.NoMansLandCompat;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.server.SkyEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Supplier;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class SkyCompatGameTests {    private static final String CONSTELLATIONS = "hellfirepvp.astralsorcery.common.lib.ConstellationsAS";
    private static final String RESEARCH = "hellfirepvp.astralsorcery.common.research.ResearchHelper";
    private static final long DAY_TICKS = 24_000L;
    private static final int SKY_TICKS = 2;
    private static final long MIDNIGHT = 18_000L;
    private static final int LUNAR_ECLIPSE_PERIOD_DAYS = 68;

    private SkyCompatGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded(AstralSorceryCompat.MOD_ID) || ModList.get().isLoaded(NoMansLandCompat.MOD_ID)) {
            GameTestSelection.register(event, SkyCompatGameTests.class);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void memorizingAConstellationRewardsStarFragments(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (!AstralSorceryCompat.isLoaded()) {
                return;
            }
            ServerPlayer player = scenario.blankPlayer();
            int fragmentsBefore = starFragments(player);
            boolean memorized = (Boolean) Reflection.callStatic(RESEARCH, "memorizeConstellation", player, armara());
            scenario.check(memorized, "Astral Sorcery accepts the memorized constellation");
            scenario.check(starFragments(player) - fragmentsBefore == ServerConfig.ASTRAL_CONSTELLATION_FRAGMENTS.get(),
                    "memorizing gives its Star Fragments");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = "astralsorcery_lunar_eclipse")
    public static void theStarShowerFollowsTheAstralSorceryLunarEclipse(GameTestHelper helper) {
        if (!AstralSorceryCompat.isLoaded() || !ServerConfig.STAR_SHOWER_ENABLED.get() || !ServerConfig.STAR_SHOWER_FOLLOWS_ASTRAL_SORCERY.get()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        long start = level.getDayTime();
        long eclipseDay = (start / DAY_TICKS / LUNAR_ECLIPSE_PERIOD_DAYS + 1) * LUNAR_ECLIPSE_PERIOD_DAYS;
        level.setDayTime(eclipseDay * DAY_TICKS + MIDNIGHT);
        helper.runAfterDelay(SKY_TICKS, () -> {
            boolean lunarEclipse = AstralSorceryCompat.isLunarEclipseDay(level);
            SkyEvents.force(level.getServer(), SkyEvent.NONE);
            SkyEvent atMidnight = SkyEvents.current();
            int stopped = MinorBugGameTests.run(level.getServer(), "world stop");
            restoreSky(level, start);
            helper.assertTrue(stopped == 0, "stopping an event Astral Sorcery controls is a failure");
            helper.assertTrue(lunarEclipse, "day " + eclipseDay + " is an Astral Sorcery lunar eclipse day");
            helper.assertTrue(atMidnight == SkyEvent.STAR_SHOWER, "midnight of the lunar eclipse is a star shower, but was " + atMidnight);
            helper.succeed();
        });
    }

    private static void restoreSky(ServerLevel level, long dayTime) {
        level.setDayTime(dayTime);
        SkyEvents.force(level.getServer(), SkyEvent.NONE);
    }

    private static Object armara() {
        return ((Supplier<?>) Reflection.staticField(CONSTELLATIONS, "ARMARA")).get();
    }

    private static int starFragments(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.STAR_FRAGMENT.get());
    }
}
