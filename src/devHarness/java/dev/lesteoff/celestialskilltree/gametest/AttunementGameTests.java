package dev.lesteoff.celestialskilltree.gametest;

import com.mojang.serialization.JsonOps;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.AttunementEvents;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.progression.Difficulty;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
public final class AttunementGameTests {
    private static final String RECKLESS_FURY = "berserker/reckless_fury";
    private static final double STRONG_HEALTH = 1_000;
    private static final float KILLING_BLOW = 1_000_000f;
    private static final float HEAVY_HIT = 8f;
    private static final List<EntityType<? extends Monster>> STRONG_TYPES =
            List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER);

    private AttunementGameTests() {
    }

    private static void attuned(Runnable body) {
        ServerConfig.ATTUNEMENT_ENABLED.set(true);
        try {
            body.run();
        } finally {
            ServerConfig.ATTUNEMENT_ENABLED.set(false);
        }
    }

    private static void killStrongMonsters(Scenario scenario, ServerPlayer player) {
        STRONG_TYPES.forEach(type -> {
            Mob monster = scenario.mob(type);
            monster.getAttribute(Attributes.MAX_HEALTH).setBaseValue(STRONG_HEALTH);
            monster.setHealth(1f);
            Scenario.strike(monster, player.damageSources().playerAttack(player), KILLING_BLOW);
            scenario.check(monster.isDeadOrDying(), type + " dies");
        });
    }

    private static double modifierSum(ServerPlayer player, boolean dealt) {
        return EffectEngine.build(player).damage().stream().map(CompiledBuild.Keyed::effect)
                .filter(modifier -> modifier.dealt() == dealt).mapToDouble(modifier -> modifier.amount()).sum();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void killingStrongMonstersRaisesTheTreeButNotItsDrawbacks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            scenario.learn(player, "berserker/hub", RECKLESS_FURY);
            double bonus = modifierSum(player, true);
            double drawback = modifierSum(player, false);
            scenario.check(bonus > 0 && drawback > 0, "the build has a bonus and a drawback");
            attuned(() -> {
                killStrongMonsters(scenario, player);
                double factor = AttunementEvents.of(player).percentOffense();
                scenario.atLeast(3, factor, "factor after four strong types");
                scenario.near(bonus * factor, modifierSum(player, true), "bonus after");
                scenario.near(drawback, modifierSum(player, false), "drawback after");
            });
            EffectEngine.refresh(player);
            scenario.near(bonus, modifierSum(player, true), "bonus with attunement off");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void hitsTakenFromMonstersAreMeasured(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            scenario.afterSpawnProtection(() -> attuned(() -> {
                Zombie zombie = scenario.mob(EntityType.ZOMBIE);
                Scenario.strike(player, player.damageSources().mobAttack(zombie), HEAVY_HIT);
                Scenario.strike(player, player.damageSources().generic(), HEAVY_HIT);
                List<Difficulty.Sample> samples = player.getData(ModAttachments.DIFFICULTY).damage().samples();
                scenario.same(1, samples.size(), "measured monster types");
                scenario.check(samples.get(0).value() > 0, "the hit was measured");
            }));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theHistorySurvivesSavingAndDeath(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            attuned(() -> killStrongMonsters(scenario, player));
            Difficulty difficulty = player.getData(ModAttachments.DIFFICULTY);
            List<Difficulty.Sample> before = difficulty.health().samples();
            scenario.same(STRONG_TYPES.size(), before.size(), "measured monster types");
            Difficulty saved = StateCodecs.DIFFICULTY.encodeStart(JsonOps.INSTANCE, difficulty)
                    .flatMap(json -> StateCodecs.DIFFICULTY.parse(JsonOps.INSTANCE, json)).getOrThrow();
            scenario.same(before, saved.health().samples(), "history after saving");
            ServerPlayer respawned = scenario.respawn(player);
            scenario.same(before, respawned.getData(ModAttachments.DIFFICULTY).health().samples(), "history after death");
        });
    }
}
