package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SignService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;

@PrefixGameTestTemplate(false)
public final class DeathGameTests {
    private static final String SKILL = "berserker/skull_splitter";
    private static final String COOLDOWN = "death_test";
    private static final int COOLDOWN_TICKS = 6_000;
    private static final String BOSS = "minecraft:wither";
    private static final double MONSTER_HEALTH = 80;
    private static final Consumer<PlayerEvent.Clone> MOD_THAT_RELEASES_THE_OLD_PLAYER = event -> {
        event.getOriginal().reviveCaps();
        event.getOriginal().invalidateCaps();
    };

    private DeathGameTests() {
    }

    private record Progress(boolean learned, int points, Optional<String> sign) {
        static Progress of(ServerPlayer player) {
            PlayerSkillState state = ModAttachments.state(player);
            return new Progress(state.isAllocated(Scenario.id(SKILL)), state.availablePoints(), state.sign());
        }
    }

    private static ServerPlayer experiencedPlayer(Scenario scenario) {
        ServerPlayer player = scenario.player();
        PlayerSkillState state = scenario.learn(player, "berserker/hub", SKILL);
        SignService.reroll(state, SkillTreeManager.sortedSignIds(), new Random());
        return player;
    }

    private static void dieAndKeepProgress(Scenario scenario) {
        ServerPlayer player = experiencedPlayer(scenario);
        Progress before = Progress.of(player);
        scenario.same(before, Progress.of(scenario.respawn(player)), "progress after death");
    }

    private static List<String> warningsDuring(Runnable action) {
        List<String> warnings = new ArrayList<>();
        AbstractAppender recorder = new AbstractAppender(DeathGameTests.class.getSimpleName(), null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                if (event.getLevel() == Level.WARN && event.getLoggerName().equals(CelestialSkillTree.class.getName())) {
                    warnings.add(event.getMessage().getFormattedMessage());
                }
            }
        };
        recorder.start();
        Logger logger = (Logger) LogManager.getRootLogger();
        logger.addAppender(recorder);
        try {
            action.run();
        } finally {
            logger.removeAppender(recorder);
        }
        return warnings;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void deathKeepsTheTree(GameTestHelper helper) {
        Scenario.run(helper, DeathGameTests::dieAndKeepProgress);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void deathKeepsTheTreeWhenAnotherModReleasesTheOldPlayer(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, false, PlayerEvent.Clone.class, MOD_THAT_RELEASES_THE_OLD_PLAYER);
            try {
                dieAndKeepProgress(scenario);
            } finally {
                MinecraftForge.EVENT_BUS.unregister(MOD_THAT_RELEASES_THE_OLD_PLAYER);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void deathResetsTheTreeWhenKeepOnDeathIsOff(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = experiencedPlayer(scenario);
            Progress before = Progress.of(player);
            boolean configured = ServerConfig.KEEP_ON_DEATH.get();
            ServerConfig.KEEP_ON_DEATH.set(false);
            try {
                Progress after = Progress.of(scenario.respawn(player));
                scenario.check(!after.learned(), "the skill is lost");
                scenario.same(0, after.points(), "points after death");
                scenario.check(!after.sign().equals(before.sign()), "the sign is lost");
            } finally {
                ServerConfig.KEEP_ON_DEATH.set(configured);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void returningFromTheEndKeepsTheTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = experiencedPlayer(scenario);
            Progress before = Progress.of(player);
            scenario.same(before, Progress.of(scenario.returnFromEnd(player)), "progress after the End");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void deathKeepsCooldownsBossKillsStolenNodesAndDifficulty(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = experiencedPlayer(scenario);
            long now = scenario.level().getGameTime();
            ModAttachments.cooldowns(player).tryUse(COOLDOWN, now, COOLDOWN_TICKS);
            ModAttachments.bossKills(player).add(BOSS);
            ModAttachments.stolenNodes(player).put(Scenario.id(SKILL), now + COOLDOWN_TICKS);
            ModAttachments.difficulty(player).health().record(BOSS, MONSTER_HEALTH);
            var bossKills = ModAttachments.bossKills(player);
            var stolenNodes = ModAttachments.stolenNodes(player);
            var monsterHealth = ModAttachments.difficulty(player).health().samples();

            ServerPlayer respawned = scenario.respawn(player);

            scenario.check(!ModAttachments.cooldowns(respawned).tryUse(COOLDOWN, now, COOLDOWN_TICKS), "the cooldown is still running");
            scenario.same(bossKills, ModAttachments.bossKills(respawned), "boss kills");
            scenario.same(stolenNodes, ModAttachments.stolenNodes(respawned), "stolen nodes");
            scenario.same(monsterHealth, ModAttachments.difficulty(respawned).health().samples(), "difficulty");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void missingDataIsReportedOncePerPlayer(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            player.invalidateCaps();
            List<String> warnings = warningsDuring(() -> {
                ModAttachments.state(player);
                ModAttachments.state(player);
            });
            player.reviveCaps();
            scenario.same(1, warnings.size(), "warnings about the missing data");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void waitingToRespawnIsNotReportedAsMissingData(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            player.remove(Entity.RemovalReason.KILLED);
            List<String> warnings = warningsDuring(() -> ModAttachments.state(player));
            scenario.respawn(player);
            scenario.same(List.of(), warnings, "warnings about the missing data");
        });
    }
}
