package dev.lesteoff.celestialskilltree.gametest;

import com.mojang.serialization.JsonOps;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import dev.lesteoff.celestialskilltree.effects.summon.AriseStaging;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.Set;

@PrefixGameTestTemplate(false)
public final class AriseGameTests {
    private static final String WITHER = "minecraft:wither";
    private static final String WARDEN = "minecraft:warden";

    private AriseGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void wardenStagingResistsAndUsesCustomSound(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            AriseStaging wither = AriseStaging.of(WITHER);
            AriseStaging warden = AriseStaging.of(WARDEN);
            scenario.check(ModSounds.ARISE_TOUCH.getId().equals(wither.touchSound()), "wither uses default arise touch sound");
            scenario.check(ModSounds.ARISE_TOUCH_WARDEN.getId().equals(warden.touchSound()), "warden uses custom arise touch sound");
            scenario.check(!wither.resists() && warden.resists(), "warden resists while wither does not");
            scenario.check(AriseCinematics.resistTicks(warden, true) == AriseCinematics.RESIST_TICKS,
                    "warden adds resist ticks on success");
            scenario.check(AriseCinematics.resistTicks(warden, false) == 0 && AriseCinematics.resistTicks(wither, true) == 0,
                    "failure and non-resisting bosses add zero resist ticks");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void automaticStagingKneelsForLowAndClearsTallWideBosses(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            AriseStaging low = AriseStaging.automatic(1.4f, 0.9f);
            AriseStaging ghast = AriseStaging.automatic(4.0f, 4.0f);
            AriseStaging giant = AriseStaging.automatic(3.0f, 5.5f);
            scenario.check(low.kneel() && !ghast.kneel() && !giant.kneel(), "only low bosses kneel automatically");
            scenario.check(ghast.chestSurface() >= 2.20f && ghast.contactMargin() >= 0.70f && ghast.bodyTilt() <= 8f,
                    "wide tall boss keeps player outside visual mesh");
            scenario.check(giant.touchHeight() * 5.5f > 1.62f && giant.touchHeight() * 5.5f <= 1.90f,
                    "tall boss raises hand touch above eye height");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void failurePushbackStepsBackHalfAPace(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Vec3 ready = new Vec3(0, 0, -2.0);
            Vec3 end = new Vec3(0, 0, -0.8);
            Vec3 pushed = AriseCinematics.pushbackSpot(ready, end);
            Vec3 nearReady = new Vec3(0, 0, -1.0);
            scenario.check(Math.abs(pushed.distanceTo(end) - AriseCinematics.PUSHBACK_DISTANCE) < 1.0E-4,
                    "failure pushback moves half a pace toward ready");
            scenario.check(AriseCinematics.pushbackSpot(nearReady, end).equals(nearReady),
                    "failure pushback never overshoots ready");
            scenario.check(AriseCinematics.pushbackSpot(end, end).equals(end),
                    "stationary failure pushback does not move");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void firstBossSummonMarksSoulSummonedOnce(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.getAttribute(ModAttributes.SUMMON_CAP).setBaseValue(3);
            SoulBook book = ModAttachments.souls(player);
            book.learn(WITHER);
            book.select(WITHER);
            scenario.check(!book.soul(WITHER).orElseThrow().summoned(), "fresh boss soul is not summoned yet");
            var first = Allies.summon(player);
            scenario.check(first.isPresent(), "first wither summon succeeds");
            scenario.check(book.soul(WITHER).orElseThrow().summoned(), "first boss summon marks soul as summoned");
            SoulBook decoded = StateCodecs.SOULS.parse(JsonOps.INSTANCE,
                    StateCodecs.SOULS.encodeStart(JsonOps.INSTANCE, book).getOrThrow()).getOrThrow();
            scenario.check(decoded.soul(WITHER).orElseThrow().summoned(), "summoned flag persists through codec");
            Allies.dismissAll(player);
            scenario.check(!book.markSummoned(WITHER), "second markSummoned returns false");
            var second = Allies.summon(player);
            scenario.check(second.isPresent(), "second wither summon still succeeds");
            Allies.dismissAll(player);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void suiteFilterSelectsSuitesClassesAndMethods(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Set<Method> arise = GameTestSuites.resolve("arise", false);
            Set<Method> pair = GameTestSuites.resolve("arise,attunement", false);
            Set<Method> single = GameTestSuites.resolve("AriseGameTests.failurePushbackStepsBackHalfAPace", false);
            Set<Method> all = GameTestSuites.resolve("", false);
            scenario.check(arise.size() == 5, "arise suite selects only its 5 tests");
            scenario.check(pair.size() == arise.size() + 3, "comma filter combines suites");
            scenario.check(single.size() == 1, "qualified class.method filter selects one test");
            scenario.check(all.size() > pair.size(), "empty filter selects all default suites");
            boolean rejected = false;
            try {
                GameTestSuites.resolve("does_not_exist", false);
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }
            scenario.check(rejected, "unknown filter fails fast");
        });
    }
}
