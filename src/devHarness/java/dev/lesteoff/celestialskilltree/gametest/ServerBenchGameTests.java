package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.EliteMobs;
import dev.lesteoff.celestialskilltree.effects.EquipmentEvents;
import dev.lesteoff.celestialskilltree.effects.MiningEvents;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.effects.WeaponClasses;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.DiscoveryService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import dev.lesteoff.celestialskilltree.effects.summon.BrainAllies;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class ServerBenchGameTests {
    private static final boolean ENABLED = Boolean.getBoolean("celestialskilltree.bench");
    private static final String REPORT_FILE = "celestialskilltree_bench_server.txt";
    private static final int ROUNDS = 7;
    private static volatile Object sink;
    private static final long ROUND_BUDGET_NANOS = 100_000_000L;
    private static final int GRANTED_POINTS = 1_000_000;
    private static final int ELITE_NODES = 8;
    private static final int BRAIN_ALLIES = 20;

    private ServerBenchGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ENABLED) {
            event.register(ServerBenchGameTests.class);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 400)
    public static void timeTheServerHotPaths(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            SkillGraphSnapshot graph = scenario.graph();
            int learned = learnEverything(graph, ModAttachments.state(player));
            EffectEngine.refresh(player);
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            player.setItemSlot(EquipmentSlot.MAINHAND, sword);
            ItemStack worn = sword.copy();
            worn.setDamageValue(1);
            List<String> report = new ArrayList<>();
            report.add("full build: " + learned + " of " + graph.nodes().size() + " skills, " + EffectEngine.build(player).triggers().size() + " triggers");
            report.add(measure("Triggers.fire (on_hurt)", () -> { Triggers.fire(player, "on_hurt", null); return player; }));
            report.add(measure("CompiledBuild.compile", () -> CompiledBuild.compile(graph, ModAttachments.state(player))));
            report.add(measure("EffectEngine.refresh", () -> { EffectEngine.refresh(player); return player; }));
            report.add(measure("equipment change (durability only)", () -> {
                EquipmentEvents.onEquipmentChange(new LivingEquipmentChangeEvent(player, EquipmentSlot.MAINHAND, sword, worn));
                return player;
            }));
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
            report.add(measure("BreakSpeed (pickaxe on stone)", () -> {
                PlayerEvent.BreakSpeed event = new PlayerEvent.BreakSpeed(player, Blocks.STONE.defaultBlockState(), 1f, BlockPos.ZERO);
                MiningEvents.onBreakSpeed(event);
                return event.getNewSpeed();
            }));
            report.add(measure("WeaponClasses.isWeapon", () -> WeaponClasses.isWeapon(sword)));
            report.add(measure("DiscoveryService.keys", () -> DiscoveryService.keys(graph)));
            report.add(measure("Reflection.call", () -> Reflection.call("bench", "length")));
            report.add(measure("zombie creation alone", () -> EntityType.ZOMBIE.create(scenario.level())));
            report.add(measure("EliteMobs.empower (incl. zombie creation)", () -> {
                Zombie zombie = EntityType.ZOMBIE.create(scenario.level());
                return EliteMobs.empower(zombie, zombie.getRandom(), ELITE_NODES);
            }));
            report.addAll(brainAllies(scenario));
            report.forEach(CelestialSkillTree.LOGGER::info);
            write(report);
        });
    }

    @SuppressWarnings("unchecked")
    private static List<String> brainAllies(Scenario scenario) {
        ServerPlayer owner = SummonGameTests.summoner(scenario, BRAIN_ALLIES, "minecraft:hoglin");
        List<Mob> allies = new ArrayList<>();
        for (int ally = 0; ally < BRAIN_ALLIES; ally++) {
            allies.add(SummonGameTests.summon(scenario, owner));
        }
        Hoglin wild = scenario.track(EntityType.HOGLIN.create(scenario.level()));
        Mob first = allies.getFirst();
        Brain<Mob> allyBrain = (Brain<Mob>) first.getBrain();
        Brain<Hoglin> wildBrain = wild.getBrain();
        return List.of(
                measure("BrainAllies.steer (one hoglin ally)", () -> { BrainAllies.steer(scenario.level(), first); return first; }),
                measure("BrainAllies.steer (" + BRAIN_ALLIES + " hoglin allies)", () -> {
                    allies.forEach(ally -> BrainAllies.steer(scenario.level(), ally));
                    return owner;
                }),
                measure("Brain.tick (hoglin ally, incl. steer)", () -> { allyBrain.tick(scenario.level(), first); return first; }),
                measure("Brain.tick (wild hoglin)", () -> { wildBrain.tick(scenario.level(), wild); return wild; }));
    }

    private static int learnEverything(SkillGraphSnapshot graph, PlayerSkillState state) {
        LedgerService.grant(state, GRANTED_POINTS, GRANTED_POINTS, true);
        Deque<String> frontier = new ArrayDeque<>(List.of(graph.roots().get(0)));
        Set<String> seen = new HashSet<>(frontier);
        int learned = 0;
        while (!frontier.isEmpty()) {
            String id = frontier.poll();
            if (AllocationService.confirm(graph, state, List.of(id)).ok()) {
                learned++;
                graph.neighbours(id).stream().filter(seen::add).forEach(frontier::add);
            }
        }
        return learned;
    }

    private static String measure(String label, Supplier<?> work) {
        int iterations = warmUp(work);
        double[] perCall = new double[ROUNDS];
        for (int round = 0; round < ROUNDS; round++) {
            long roundStart = System.nanoTime();
            for (int i = 0; i < iterations; i++) {
                sink = work.get();
            }
            perCall[round] = (System.nanoTime() - roundStart) / 1_000.0 / iterations;
        }
        Arrays.sort(perCall);
        return String.format("%-45s %10.2f us/call (median of %d x %d)", label, perCall[ROUNDS / 2], ROUNDS, iterations);
    }

    private static int warmUp(Supplier<?> work) {
        long start = System.nanoTime();
        int calls = 0;
        while (System.nanoTime() - start < ROUND_BUDGET_NANOS) {
            sink = work.get();
            calls++;
        }
        return calls;
    }

    private static void write(List<String> report) {
        try {
            Files.write(Path.of(REPORT_FILE), report);
        } catch (IOException unwritable) {
            CelestialSkillTree.LOGGER.error("could not write the server bench report", unwritable);
        }
    }
}
