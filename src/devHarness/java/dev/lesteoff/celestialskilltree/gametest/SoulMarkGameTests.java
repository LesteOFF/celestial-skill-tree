package dev.lesteoff.celestialskilltree.gametest;

import com.mojang.serialization.JsonOps;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.classes.ClassTrees;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import dev.lesteoff.celestialskilltree.effects.summon.Extraction;
import dev.lesteoff.celestialskilltree.effects.summon.SoulMarks;
import dev.lesteoff.celestialskilltree.progression.MarkPhase;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class SoulMarkGameTests {
    private static final String HUSK = "minecraft:husk";
    private static final String ZOMBIE = "minecraft:zombie";
    private static final String SKELETON = "minecraft:skeleton";
    private static final String WITHER = "minecraft:wither";
    private static final String AGGRO_NAME = "skill.celestialskilltree.summoner.aggro.name";
    private static final float LETHAL = 10_000f;
    private static final float BLOW = 4;
    private static final double RATE_TOLERANCE = 0.008;
    private static final double SKY = 40;
    private static final double PILLAR = 6;
    private static final int ATTENTION_TICKS = 25;
    private static final int REPORT_TICKS = 3;
    private static final int MEASURED_TICKS = 90;
    private static final int STRUCK_MEASURED_TICKS = 30;
    private static final int STUCK_TICKS = 120;
    private static final int ATTACK_TICKS = 120;
    private static final int SETTLE_TICKS = 20;

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 300)
    public static void aProvokedHuskAttacksTheHunter(GameTestHelper helper) {
        provokedMobAttacks(helper, EntityType.HUSK);
    }

    private SoulMarkGameTests() {
    }

    private static <E extends Mob> E beside(Scenario scenario, ServerPlayer player, EntityType<E> type, double blocks) {
        E mob = scenario.track(type.create(scenario.level()));
        mob.moveTo(player.getX() + blocks, player.getY(), player.getZ());
        mob.setNoAi(true);
        scenario.level().addFreshEntity(mob);
        return mob;
    }

    private static Mob spawnThinking(Scenario scenario, GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob mob = scenario.track(helper.spawn(type, Scenario.CENTER));
        scenario.keepLoaded(mob.position());
        return mob;
    }

    private static <E extends Mob> E marked(Scenario scenario, ServerPlayer player, EntityType<E> type, double blocks) {
        E mob = beside(scenario, player, type, blocks);
        scenario.check(SoulMarks.mark(player, mob), "the mark takes hold");
        return mob;
    }

    private static void slay(Scenario scenario, Mob victim, DamageSource source) {
        Scenario.strike(victim, source, LETHAL);
        scenario.check(victim.isDeadOrDying(), "the victim died");
    }

    private static SoulBook book(ServerPlayer player) {
        return ModAttachments.souls(player);
    }

    private static void ranged(Scenario scenario, double expected, double actual, String what) {
        scenario.check(Math.abs(expected - actual) < RATE_TOLERANCE, what + ": expected " + expected + " but was " + actual);
    }

    private static double fill(int ticks) {
        return ticks * ServerConfig.markRules().fillPerTick(false, 0);
    }

    private static void unmarked(Scenario scenario, ServerPlayer player) {
        scenario.same(Optional.empty(), SoulMarks.marked(player), "marked mob");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aFullBarKillLearnsTheSpeciesAndItsSoulLingersBeforeTheSigil(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob victim = marked(scenario, player, EntityType.ZOMBIE, 3);
            SoulMarks.advance(player, 1);
            scenario.same(0L, (long) SummonGameTests.sigilsAround(scenario, victim.position()).size(), "sigils before the kill");
            slay(scenario, victim, player.damageSources().playerAttack(player));
            scenario.same(1L, (long) book(player).soul(ZOMBIE).map(Soul::level).orElse(0), "the learned soul's level");
            scenario.same(0L, (long) SummonGameTests.sigilsAround(scenario, victim.position()).size(), "sigils while the soul lingers");
            scenario.check(!Extraction.busy(player), "a common soul leaves the hunter free");
            unmarked(scenario, player);
            scenario.after(Extraction.CORPSE_TICKS + 2, () -> scenario.same(1L,
                    (long) SummonGameTests.sigilsAround(scenario, victim.position()).size(), "sigils once the soul is collected"));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aFullBarKillOfAKnownSpeciesGivesXp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3, ZOMBIE);
            Mob victim = marked(scenario, player, EntityType.ZOMBIE, 3);
            SoulMarks.advance(player, 1);
            slay(scenario, victim, player.damageSources().playerAttack(player));
            scenario.check(book(player).soul(ZOMBIE).orElseThrow().xp() > 0, "a known soul gains xp");
            scenario.same(1L, (long) book(player).souls().size(), "souls");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void killingBeforeTheBarIsFullLosesTheSoulAndKeepsTheBestMark(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob victim = marked(scenario, player, EntityType.ZOMBIE, 3);
            SoulMarks.advance(player, 0.6);
            slay(scenario, victim, player.damageSources().playerAttack(player));
            scenario.check(book(player).souls().isEmpty(), "nothing learned");
            scenario.near(0.6, book(player).bestMark(ZOMBIE), "best mark");
            unmarked(scenario, player);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aShadowsKillOnAFullBarCounts(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3, SKELETON);
            Mob shadow = SummonGameTests.summon(scenario, player);
            Mob victim = marked(scenario, player, EntityType.ZOMBIE, 3);
            SoulMarks.advance(player, 1);
            Arrow arrow = scenario.track(new Arrow(scenario.level(), shadow, new ItemStack(Items.ARROW), null));
            slay(scenario, victim, player.damageSources().arrow(arrow, shadow));
            scenario.check(book(player).soul(ZOMBIE).isPresent(), "the shadow's kill earns the soul");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aDeathWithoutTheHuntersHandTeachesNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob victim = marked(scenario, player, EntityType.ZOMBIE, 3);
            SoulMarks.advance(player, 1);
            slay(scenario, victim, player.damageSources().lava());
            scenario.check(book(player).souls().isEmpty(), "nothing learned");
            unmarked(scenario, player);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void theBarFillsWhileTheMobHuntsTheHunter(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            marked(scenario, player, EntityType.HUSK, 3);
            scenario.after(MEASURED_TICKS, () -> ranged(scenario, fill(MEASURED_TICKS), SoulMarks.progress(player), "progress"));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void theBarStaysWhileTheMobHuntsSomethingElse(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = marked(scenario, player, EntityType.HUSK, 3);
            Cow cow = beside(scenario, player, EntityType.COW, 4);
            mob.setTarget(cow);
            scenario.after(MEASURED_TICKS, () -> {
                scenario.same(cow, mob.getTarget(), "the mob's target");
                scenario.near(0, SoulMarks.progress(player), "progress");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void beingHitByTheMarkedMobFillsTheBar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = marked(scenario, player, EntityType.HUSK, 3);
            mob.setTarget(beside(scenario, player, EntityType.COW, 4));
            scenario.afterSpawnProtection(() -> {
                Scenario.strike(player, player.damageSources().mobAttack(mob), 1);
                scenario.after(STRUCK_MEASURED_TICKS,
                        () -> ranged(scenario, fill(STRUCK_MEASURED_TICKS), SoulMarks.progress(player), "progress"));
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aMobSittingInABoatDoesNotFillTheBar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            player.teleportTo(player.getX(), player.getY() + SKY, player.getZ());
            Mob mob = beside(scenario, player, EntityType.HUSK, 5);
            Boat boat = scenario.track(new Boat(scenario.level(), mob.getX(), mob.getY(), mob.getZ()));
            boat.setNoGravity(true);
            scenario.level().addFreshEntity(boat);
            scenario.check(mob.startRiding(boat, true), "the mob boards the boat");
            scenario.check(SoulMarks.mark(player, mob), "the mark takes hold");
            scenario.after(MEASURED_TICKS, () -> {
                scenario.same(boat, mob.getVehicle(), "the mob's vehicle");
                scenario.near(0, SoulMarks.progress(player), "progress");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aMarkedMobInABoatReportsStuck(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            player.teleportTo(player.getX(), player.getY() + SKY, player.getZ());
            Mob mob = beside(scenario, player, EntityType.HUSK, 5);
            Boat boat = scenario.track(new Boat(scenario.level(), mob.getX(), mob.getY(), mob.getZ()));
            boat.setNoGravity(true);
            scenario.level().addFreshEntity(boat);
            scenario.check(mob.startRiding(boat, true), "the mob boards the boat");
            scenario.check(SoulMarks.mark(player, mob), "the mark takes hold");
            reports(scenario, player, MarkPhase.FILLING, "phase of a fresh mark");
            scenario.after(ATTENTION_TICKS, () -> reports(scenario, player, MarkPhase.STUCK, "phase in the boat"));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aDistantHunterReportsFar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            marked(scenario, player, EntityType.HUSK, 3);
            SoulMarks.advance(player, 0.5);
            player.teleportTo(player.getX() - 20, player.getY(), player.getZ());
            scenario.after(REPORT_TICKS, () -> {
                scenario.near(0.5, SoulMarks.progress(player), "progress inside the grace");
                reports(scenario, player, MarkPhase.FAR, "phase out of range");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aFullBarReportsFull(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            marked(scenario, player, EntityType.HUSK, 3);
            SoulMarks.advance(player, 1);
            scenario.after(REPORT_TICKS, () -> reports(scenario, player, MarkPhase.FULL, "phase of a full bar"));
        });
    }

    private static void reports(Scenario scenario, ServerPlayer player, MarkPhase expected, String what) {
        scenario.same(Optional.of(expected), SoulMarks.phase(player), what);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 300)
    public static void aMobUnderAPillarDoesNotFillTheBar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = spawnThinking(scenario, helper, EntityType.HUSK);
            player.teleportTo(mob.getX(), mob.getY() + PILLAR, mob.getZ());
            scenario.check(SoulMarks.mark(player, mob), "the mark takes hold");
            scenario.after(STUCK_TICKS, () -> {
                scenario.check(mob.tickCount >= STUCK_TICKS / 2, "the mob only ticked " + mob.tickCount + " times");
                scenario.check(SoulMarks.progress(player) <= fill(STUCK_TICKS) / 4,
                        "a mob that cannot reach the hunter filled the bar to " + SoulMarks.progress(player)
                                + " (unhindered would be " + fill(STUCK_TICKS) + ", mob at " + mob.position() + ", hunter at "
                                + player.position() + ", path " + mob.getNavigation().getPath() + ")");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aDistantHunterLosesProgressOnlyAfterTheGrace(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            marked(scenario, player, EntityType.HUSK, 3);
            SoulMarks.advance(player, 0.5);
            player.teleportTo(player.getX() - 20, player.getY(), player.getZ());
            int grace = (int) ServerConfig.markRules().graceTicks(0);
            scenario.after(grace - 5, () -> {
                scenario.near(0.5, SoulMarks.progress(player), "progress inside the grace");
                scenario.after(65, () -> ranged(scenario, 0.5 - 60 * ServerConfig.markRules().drainPerTick(),
                        SoulMarks.progress(player), "progress after draining"));
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void theMarkFadesWhenAFarBarRunsEmpty(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            marked(scenario, player, EntityType.HUSK, 3);
            SoulMarks.advance(player, 0.02);
            player.teleportTo(player.getX() - 20, player.getY(), player.getZ());
            scenario.after(MEASURED_TICKS, () -> unmarked(scenario, player));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theFuryQuickensAtEachThird(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = marked(scenario, player, EntityType.ZOMBIE, 3);
            double calm = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
            SoulMarks.advance(player, 0.34);
            scenario.near(calm * 1.15, mob.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed at one third");
            SoulMarks.advance(player, 0.33);
            scenario.near(calm * 1.30, mob.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed at two thirds");
            SoulMarks.advance(player, 1);
            scenario.near(calm * 1.45, mob.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed when full");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theFuryStrengthensBlowsAfterTheFirstThird(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = marked(scenario, player, EntityType.ZOMBIE, 3);
            Cow victim = beside(scenario, player, EntityType.COW, 4);
            SoulMarks.advance(player, 0.34);
            scenario.near(BLOW, blow(victim, player, mob), "damage at one third");
            SoulMarks.advance(player, 0.33);
            scenario.near(BLOW * 1.3f, blow(victim, player, mob), "damage at two thirds");
            SoulMarks.advance(player, 1);
            scenario.near(BLOW * 1.6f, blow(victim, player, mob), "damage when full");
        });
    }

    private static float blow(Cow victim, ServerPlayer player, Mob attacker) {
        victim.setHealth(victim.getMaxHealth());
        return Scenario.strike(victim, player.damageSources().mobAttack(attacker), BLOW);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void furyResistanceSoftensTheFuryUpToHalf(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            softened(scenario, 0.2, 0.8);
            softened(scenario, 0.9, 0.5);
        });
    }

    private static void softened(Scenario scenario, double resistance, double felt) {
        ServerPlayer player = SummonGameTests.summoner(scenario, 3);
        Scenario.set(player, ModAttributes.FURY_RESISTANCE, resistance);
        Mob mob = marked(scenario, player, EntityType.ZOMBIE, 3);
        double calm = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        SoulMarks.advance(player, 1);
        scenario.near(calm * (1 + 0.45 * felt), mob.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed with resistance " + resistance);
        scenario.near(BLOW * (1 + 0.6 * felt), blow(beside(scenario, player, EntityType.COW, 4), player, mob),
                "damage with resistance " + resistance);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void switchingTheMarkCalmsTheFirstMob(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob first = marked(scenario, player, EntityType.ZOMBIE, 3);
            double calm = first.getAttributeValue(Attributes.MOVEMENT_SPEED);
            SoulMarks.advance(player, 1);
            Mob second = marked(scenario, player, EntityType.ZOMBIE, 4);
            scenario.near(calm, first.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed of the released mob");
            scenario.same(Optional.of(second), SoulMarks.marked(player), "marked mob");
            scenario.near(0, SoulMarks.progress(player), "progress of the new mark");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void markingIsRefusedWithoutClassOrCap(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer classless = SummonGameTests.summoner(scenario, 3);
            ModAttachments.classes(classless).deactivate(ClassRequests.SUMMONER);
            refused(scenario, classless, beside(scenario, classless, EntityType.ZOMBIE, 3), "without the summoner class");
            ServerPlayer capless = SummonGameTests.summoner(scenario, 0);
            refused(scenario, capless, beside(scenario, capless, EntityType.ZOMBIE, 3), "without summon_cap");
        });
    }

    private static void refused(Scenario scenario, ServerPlayer player, Mob mob, String why) {
        scenario.check(!SoulMarks.mark(player, mob), "the mark is refused " + why);
        unmarked(scenario, player);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void alliesPetsAndHarmlessMobsCannotBeMarked(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3, ZOMBIE);
            refused(scenario, player, SummonGameTests.summon(scenario, player), "on an ally");
            Wolf pet = beside(scenario, player, EntityType.WOLF, 3);
            pet.tame(player);
            refused(scenario, player, pet, "on a tamed pet");
            refused(scenario, player, beside(scenario, player, EntityType.COW, 4), "on a cow");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anotherHuntersMarkCannotBeTaken(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer first = SummonGameTests.summoner(scenario, 3);
            ServerPlayer second = SummonGameTests.summoner(scenario, 3);
            Mob mob = marked(scenario, first, EntityType.ZOMBIE, 3);
            refused(scenario, second, mob, "on a mob another player marked");
            scenario.same(Optional.of(mob), SoulMarks.marked(first), "the first hunter's mark");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aMobOutOfRangeCannotBeMarked(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = beside(scenario, player, EntityType.ZOMBIE, 3);
            player.teleportTo(player.getX() - 20, player.getY(), player.getZ());
            refused(scenario, player, mob, "out of range");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void markingTheSameMobAgainKeepsTheProgress(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob mob = marked(scenario, player, EntityType.ZOMBIE, 3);
            SoulMarks.advance(player, 0.4);
            scenario.check(SoulMarks.mark(player, mob), "marking again is accepted");
            scenario.near(0.4, SoulMarks.progress(player), "progress");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theMarkProvokesNeutralMobs(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            for (EntityType<? extends Mob> type : java.util.List.of(EntityType.WOLF, EntityType.ENDERMAN, EntityType.FOX)) {
                scenario.same(player, marked(scenario, player, type, 3).getTarget(), type + " target");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theMarkGivesABrainMobItsAttackTarget(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob hoglin = marked(scenario, player, EntityType.HOGLIN, 3);
            scenario.same(Optional.of(player), hoglin.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET), "attack target");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 300)
    public static void aProvokedWolfAttacksTheHunter(GameTestHelper helper) {
        provokedMobAttacks(helper, EntityType.WOLF);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 300)
    public static void aProvokedFoxAttacksTheHunter(GameTestHelper helper) {
        provokedMobAttacks(helper, EntityType.FOX);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aMarkedFoxStopsFleeingUntilReleased(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Mob fox = beside(scenario, player, EntityType.FOX, 3);
            long fears = fears(fox);
            scenario.check(fears > 0, "a wild fox flees");
            scenario.check(SoulMarks.mark(player, fox), "the mark takes hold");
            scenario.same(0L, fears(fox), "fears while marked");
            marked(scenario, player, EntityType.ZOMBIE, 4);
            scenario.same(fears, fears(fox), "fears after the release");
        });
    }

    private static long fears(Mob mob) {
        GoalSelector goals = ObfuscationReflectionHelper.getPrivateValue(Mob.class, mob, "goalSelector");
        return goals.getAvailableGoals().stream().map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof AvoidEntityGoal<?> || goal instanceof PanicGoal).count();
    }

    private static void provokedMobAttacks(GameTestHelper helper, EntityType<? extends Mob> type) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            scenario.afterSpawnProtection(() -> {
                Mob mob = spawnThinking(scenario, helper, type);
                scenario.after(SETTLE_TICKS, () -> {
                    player.teleportTo(mob.getX() + 1.5, mob.getY(), mob.getZ());
                    scenario.check(SoulMarks.mark(player, mob), "the mark takes hold");
                    scenario.after(ATTACK_TICKS, () -> scenario.check(player.getLastHurtByMob() == mob,
                            type + " never hurt the hunter; mob " + mob.position() + " hunter " + player.position()
                                    + " target " + mob.getTarget() + " ticks " + mob.tickCount));
                });
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aMarkedCreeperThatExplodesTeachesNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            player.teleportTo(player.getX(), player.getY() + SKY, player.getZ());
            Creeper creeper = marked(scenario, player, EntityType.CREEPER, 6);
            creeper.setNoGravity(true);
            SoulMarks.advance(player, 1);
            creeper.ignite();
            scenario.after(MEASURED_TICKS, () -> {
                scenario.check(creeper.isRemoved(), "the creeper exploded");
                scenario.check(book(player).souls().isEmpty(), "nothing learned");
                unmarked(scenario, player);
            });
        });
    }

    private static ServerPlayer aggroHunter(Scenario scenario) {
        ServerPlayer player = SummonGameTests.summoner(scenario, 3, ZOMBIE);
        Scenario.set(player, ModAttributes.SHADOW_AGGRO, 1);
        return player;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aggroShadowsHoldBackAndDrawTheMarkedMob(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = aggroHunter(scenario);
            Mob shadow = SummonGameTests.summon(scenario, player);
            Mob mob = marked(scenario, player, EntityType.HUSK, 3);
            scenario.after(ATTENTION_TICKS, () -> {
                scenario.same(shadow, mob.getTarget(), "the marked mob's target");
                shadow.setTarget(mob);
                scenario.check(shadow.getTarget() != mob, "the shadow does not target the marked mob");
                scenario.near(0, Scenario.strike(mob, player.damageSources().mobAttack(shadow), BLOW), "shadow damage");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 300)
    public static void aggroBarFillsAtHalfPaceWhileTheMobFightsAShadow(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = aggroHunter(scenario);
            Mob shadow = SummonGameTests.summon(scenario, player);
            Mob mob = marked(scenario, player, EntityType.HUSK, 3);
            scenario.after(ATTENTION_TICKS, () -> {
                scenario.same(shadow, mob.getTarget(), "the marked mob's target");
                double before = SoulMarks.progress(player);
                scenario.after(MEASURED_TICKS,
                        () -> ranged(scenario, fill(MEASURED_TICKS) / 2, SoulMarks.progress(player) - before, "progress gained"));
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aggroShadowsAttackOnceTheBarIsFull(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = aggroHunter(scenario);
            Mob shadow = SummonGameTests.summon(scenario, player);
            Mob mob = marked(scenario, player, EntityType.HUSK, 3);
            SoulMarks.advance(player, 1);
            scenario.same(mob, shadow.getTarget(), "the shadow's target");
            scenario.check(Scenario.strike(mob, player.damageSources().mobAttack(shadow), BLOW) > 0, "the shadow hurts the marked mob");
        });
    }

    private static ServerPlayer slayMarkedWither(Scenario scenario) {
        ServerPlayer player = SummonGameTests.summoner(scenario, 3);
        Mob wither = marked(scenario, player, EntityType.WITHER, 3);
        SoulMarks.advance(player, 1);
        slay(scenario, wither, player.damageSources().playerAttack(player));
        scenario.check(book(player).soul(WITHER).isPresent(), "the soul is learned at death");
        return player;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void theBossCinematicStartsAfterTheCorpse(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = slayMarkedWither(scenario);
            scenario.check(!AriseCinematics.playing(player), "the cinematic waits for the corpse");
            scenario.check(Extraction.busy(player), "the hunter is busy meanwhile");
            scenario.after(Extraction.CORPSE_TICKS + 2,
                    () -> scenario.check(AriseCinematics.playing(player), "the cinematic started by itself"));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void dyingBeforeTheCinematicKeepsTheBossSoul(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = slayMarkedWither(scenario);
            player.kill();
            scenario.after(Extraction.CORPSE_TICKS + 2, () -> {
                scenario.check(!AriseCinematics.playing(player), "no cinematic for a dead hunter");
                scenario.check(book(player).soul(WITHER).isPresent(), "the soul is kept");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theSoulBookCodecKeepsBestMarks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SoulBook book = new SoulBook();
            book.recordMark(HUSK, 0.7);
            book.recordMark(HUSK, 0.3);
            SoulBook restored = StateCodecs.SOULS.encodeStart(JsonOps.INSTANCE, book)
                    .flatMap(json -> StateCodecs.SOULS.parse(JsonOps.INSTANCE, json)).getOrThrow();
            scenario.near(0.7, restored.bestMark(HUSK), "best mark after saving");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theSummonerTreeHoldsTheAggroKeystone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> scenario.check(ClassTrees.get(ClassRequests.SUMMONER).orElseThrow().graph().nodes().values()
                .stream().anyMatch(node -> node.nameKey().equals(AGGRO_NAME)), "the aggro keystone is in the tree"));
    }
}
