package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.generation.StarDraw;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.progression.StarOfWorld;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@PrefixGameTestTemplate(false)
public final class StarOfWorldGameTests {
    private static final String TREE_ID = "celestialskilltree:star_test";
    private static final String ICON = "celestialskilltree:textures/skill_icons/star_of_world.png";
    private static final String DAMAGE = "minecraft:generic.attack_damage";
    private static final String SPEED = "minecraft:generic.movement_speed";
    private static final String HEALTH = "minecraft:generic.max_health";
    private static final String FALL_DAMAGE = "minecraft:generic.fall_damage_multiplier";
    private static final double EPSILON = 1e-6;

    private StarOfWorldGameTests() {
    }

    private static SkillNodeDefinition node(String id, String sector, NodeType type, Vec2 pos, List<SkillEffect> effects) {
        return new SkillNodeDefinition(id, TREE_ID, sector, type, pos, id, "", ICON, "keystone",
                type.defaultCost(), SkillNodeDefinition.SINGLE_RANK, Requirements.NONE, effects, Set.of(), sector,
                Optional.empty(), NodeTraits.NONE);
    }

    private static SkillConnection link(String a, String b) {
        return new SkillConnection(a + "--" + b, a, b, false, "path", List.of(), false, Optional.empty());
    }

    private static SkillGraphSnapshot miniStarGraph(int sectorCount, int legendariesInFirst) {
        return miniStarGraph(sectorCount, legendariesInFirst, List.of());
    }

    private static SkillGraphSnapshot miniStarGraph(int sectorCount, int legendariesInFirst, List<SkillEffect> keystoneEffects) {
        List<SkillNodeDefinition> nodes = new ArrayList<>();
        List<SkillConnection> links = new ArrayList<>();
        List<Sector> sectors = new ArrayList<>();
        String previousRoot = null;
        for (int index = 0; index < sectorCount; index++) {
            String sector = "celestialskilltree:sec_" + index;
            String rootId = sector + "/hub";
            String keystone1 = sector + "/ks_1";
            String keystone2 = sector + "/ks_2";
            String keystone3 = sector + "/ks_3";
            String damageMinor = sector + "/dmg";
            sectors.add(new Sector(sector, rootId, sector));
            nodes.add(node(rootId, sector, NodeType.ROOT, new Vec2(index * 100.0, 0), List.of()));
            nodes.add(node(damageMinor, sector, NodeType.MINOR, new Vec2(index * 100.0, 20),
                    List.of(new SkillEffect.Attribute(DAMAGE, "add_value", 100.0))));
            nodes.add(node(keystone1, sector, NodeType.KEYSTONE, new Vec2(index * 100.0, 40), keystoneEffects));
            nodes.add(node(keystone2, sector, NodeType.KEYSTONE, new Vec2(index * 100.0 + 20, 40), List.of()));
            nodes.add(node(keystone3, sector, NodeType.KEYSTONE, new Vec2(index * 100.0 + 40, 40), List.of()));
            links.add(link(rootId, damageMinor));
            links.add(link(damageMinor, keystone1));
            links.add(link(damageMinor, keystone2));
            links.add(link(damageMinor, keystone3));
            int legendaries = index == 0 ? legendariesInFirst : 1;
            for (int l = 0; l < legendaries; l++) {
                String legId = sector + "/leg_" + l;
                nodes.add(node(legId, sector, NodeType.LEGENDARY, new Vec2(index * 100.0 + l * 20, 70), List.of()));
                links.add(link(damageMinor, legId));
            }
            if (previousRoot != null) {
                links.add(new SkillConnection(previousRoot + "--" + rootId, previousRoot, rootId,
                        false, "path", List.of(), true, Optional.empty()));
            }
            previousRoot = rootId;
        }
        nodes.add(node(TreeAssembler.STAR_OF_WORLD_ID, HandTreeAssembler.NO_CLASS, NodeType.STAR, new Vec2(0, 0), List.of()));
        sectors.add(Sector.rootless(HandTreeAssembler.NO_CLASS, "gui.celestialskilltree.star_of_world"));
        return new SkillGraphSnapshot(TREE_ID, nodes, links, sectors, List.of());
    }

    private static PlayerSkillState fundedState() {
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, 500, 1000, false);
        return state;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starBonusesAlwaysDoSomething(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            AttributeSupplier player = DefaultAttributes.getSupplier(EntityType.PLAYER);
            for (long seed = 0; seed < 500; seed++) {
                for (StarDraw.StarBonus bonus : LegendaryDrawer.drawStar(seed, Optional.empty()).orElseThrow().bonuses()) {
                    Holder<Attribute> attribute = BuiltInRegistries.ATTRIBUTE
                            .getHolder(ResourceLocation.parse(bonus.attribute())).orElseThrow();
                    helper.assertTrue(player.hasAttribute(attribute),
                            "player does not have " + bonus.attribute());
                    double base = player.getBaseValue(attribute);
                    helper.assertTrue(attribute.value().sanitizeValue(base * (1 + bonus.percent())) > base,
                            "percentage of " + bonus.attribute() + " changes nothing");
                    helper.assertTrue(!bonus.attribute().equals("minecraft:generic.step_height"),
                            "a few percent of step height never clears a block");
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starLockedUntilTwoSectors(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(4, 1);
            PlayerSkillState state = fundedState();
            AllocationService.confirm(graph, state, List.of("celestialskilltree:sec_0/hub"));
            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/dmg", "celestialskilltree:sec_0/leg_0"));

            AllocationService.BatchResult locked = AllocationService.confirm(graph, state, List.of(TreeAssembler.STAR_OF_WORLD_ID));
            scenario.check(!locked.ok(), "star refused with only 1 sector");
            scenario.same(RejectReason.STAR_LOCKED, locked.rejection().orElseThrow().reason(), "reject reason STAR_LOCKED");

            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_1/hub", "celestialskilltree:sec_1/dmg", "celestialskilltree:sec_1/leg_0"));
            AllocationService.BatchResult unlocked = AllocationService.confirm(graph, state, List.of(TreeAssembler.STAR_OF_WORLD_ID));
            scenario.check(unlocked.ok(), "star accepted with 2 sectors: " + unlocked.rejection());
            scenario.check(state.isAllocated(TreeAssembler.STAR_OF_WORLD_ID), "star allocated");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starCountsSectorsNotLegendaries(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(4, 2);
            PlayerSkillState state = fundedState();
            AllocationService.confirm(graph, state, List.of("celestialskilltree:sec_0/hub"));
            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/dmg",
                    "celestialskilltree:sec_0/leg_0", "celestialskilltree:sec_0/leg_1"));
            scenario.check(!StarOfWorld.unlocked(graph, state), "2 legendaries in the same sector still count as 1 sector");
            AllocationService.BatchResult locked = AllocationService.confirm(graph, state, List.of(TreeAssembler.STAR_OF_WORLD_ID));
            scenario.same(RejectReason.STAR_LOCKED, locked.rejection().orElseThrow().reason(), "refused with STAR_LOCKED");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starUnlocksInSmallTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(2, 1);
            scenario.same(2, StarOfWorld.requiredSectors(graph), "tree with 2 legendary sectors requires 2");
            PlayerSkillState state = fundedState();
            AllocationService.confirm(graph, state, List.of("celestialskilltree:sec_0/hub"));
            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/dmg", "celestialskilltree:sec_0/leg_0",
                    "celestialskilltree:sec_1/hub", "celestialskilltree:sec_1/dmg", "celestialskilltree:sec_1/leg_0"));
            scenario.check(StarOfWorld.unlocked(graph, state), "unlocked at 2/2 sectors");
            scenario.check(AllocationService.confirm(graph, state, List.of(TreeAssembler.STAR_OF_WORLD_ID)).ok(), "purchase succeeds");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starInitialBonuses(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(3, 1);
            PlayerSkillState state = fundedState();
            StarDraw star = new StarDraw(List.of(
                    new StarDraw.StarBonus(DAMAGE, 0.08),
                    new StarDraw.StarBonus(SPEED, 0.05)));
            List<SkillEffect> effects = StarOfWorld.effects(graph, state, star, 0.025);
            scenario.same(2, effects.size(), "only the 2 initial bonuses");
            scenario.same(new SkillEffect.Attribute(DAMAGE, "add_multiplied_base", 0.08), effects.get(0), "first bonus");
            scenario.same(new SkillEffect.Attribute(SPEED, "add_multiplied_base", 0.05), effects.get(1), "second bonus");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starCopiesOncePerSector(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(3, 1);
            PlayerSkillState state = fundedState();
            StarDraw star = new StarDraw(List.of(new StarDraw.StarBonus(HEALTH, 0.05)));
            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/hub", "celestialskilltree:sec_0/dmg", "celestialskilltree:sec_0/ks_1"));

            CompiledBuild withOneKeystone = CompiledBuild.compile(graph, new PlayerSkillState(),
                    Map.of(TreeAssembler.STAR_OF_WORLD_ID, StarOfWorld.effects(graph, state, star, 0.025)));
            double fromOne = withOneKeystone.attributeSums().getOrDefault(CompiledBuild.sumKey(DAMAGE, "add_value"), 0.0);
            scenario.check(Math.abs(fromOne - 2.5) < EPSILON, "one keystone copies 2.5 damage, got " + fromOne);

            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/ks_2", "celestialskilltree:sec_0/ks_3"));
            CompiledBuild withThreeKeystones = CompiledBuild.compile(graph, new PlayerSkillState(),
                    Map.of(TreeAssembler.STAR_OF_WORLD_ID, StarOfWorld.effects(graph, state, star, 0.025)));
            double fromThree = withThreeKeystones.attributeSums().getOrDefault(CompiledBuild.sumKey(DAMAGE, "add_value"), 0.0);
            scenario.check(Math.abs(fromThree - 2.5) < EPSILON, "three keystones still copy 2.5 damage, got " + fromThree);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starCopiesOnlyHelpfulEffects(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(3, 1, List.of(
                    new SkillEffect.Attribute(SPEED, "add_value", -0.4),
                    new SkillEffect.Attribute(FALL_DAMAGE, "add_value", -0.4)));
            PlayerSkillState state = fundedState();
            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/hub", "celestialskilltree:sec_0/dmg", "celestialskilltree:sec_0/ks_1"));

            List<SkillEffect> effects = StarOfWorld.effects(graph, state, new StarDraw(List.of()), 0.025);
            scenario.check(effects.contains(new SkillEffect.Attribute(DAMAGE, "add_value", 2.5)), "copies the damage gain: " + effects);
            scenario.check(effects.stream().noneMatch(effect -> effect instanceof SkillEffect.Attribute attribute && attribute.attribute().equals(SPEED)),
                    "drops the speed loss: " + effects);
            scenario.check(effects.stream().anyMatch(effect -> effect instanceof SkillEffect.Attribute attribute
                    && attribute.attribute().equals(FALL_DAMAGE) && Math.abs(attribute.amount() + 0.01) < EPSILON),
                    "keeps the fall damage reduction: " + effects);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starIgnoresLegendaryAsKeystone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = miniStarGraph(3, 1);
            PlayerSkillState state = fundedState();
            StarDraw star = new StarDraw(List.of(new StarDraw.StarBonus(HEALTH, 0.05)));
            AllocationService.confirm(graph, state, List.of(
                    "celestialskilltree:sec_0/hub", "celestialskilltree:sec_0/dmg", "celestialskilltree:sec_0/leg_0"));

            CompiledBuild compiled = CompiledBuild.compile(graph, new PlayerSkillState(),
                    Map.of(TreeAssembler.STAR_OF_WORLD_ID, StarOfWorld.effects(graph, state, star, 0.025)));
            double copiedDamage = compiled.attributeSums().getOrDefault(CompiledBuild.sumKey(DAMAGE, "add_value"), 0.0);
            scenario.check(Math.abs(copiedDamage) < EPSILON, "legendary without ordinary keystone copies nothing, got " + copiedDamage);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starOnlyForOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            TreeDraw previousDraw = data.treeDraw().draw();
            SkillGraphSnapshot graph = SkillTreeManager.graph().orElseThrow();
            ServerPlayer owner = scenario.blankPlayer();
            ServerPlayer bystander = scenario.blankPlayer();
            try {
                StarDraw star = new StarDraw(List.of(new StarDraw.StarBonus(DAMAGE, 0.10)));
                data.setTreeDraw(new TreeDraw(previousDraw.classes(), previousDraw.shortcutClass(), Optional.of(star)));

                PlayerSkillState ownerState = ModAttachments.state(owner);
                LedgerService.grant(ownerState, 5000, 10000, false);
                SkillNodeDefinition root = graph.nodes().values().stream().filter(SkillNodeDefinition::isRoot).findFirst().orElseThrow();
                scenario.check(AllocationService.confirm(graph, ownerState, List.of(root.id())).ok(), "learn root");
                int needed = StarOfWorld.requiredSectors(graph);
                Set<String> claimedSectors = new java.util.HashSet<>();
                for (SkillNodeDefinition node : graph.nodes().values()) {
                    if (claimedSectors.size() >= needed) {
                        break;
                    }
                    if (node.type() == NodeType.LEGENDARY && claimedSectors.add(node.sector())) {
                        scenario.check(LegendaryPurchase.learn(graph, ownerState, node), "learn legendary " + node.id());
                    }
                }
                AllocationService.BatchResult bought = AllocationService.confirm(graph, ownerState, List.of(TreeAssembler.STAR_OF_WORLD_ID));
                scenario.check(bought.ok(), "owner buys star: " + bought.rejection());
                EffectEngine.refresh(owner);
                EffectEngine.refresh(bystander);

                double ownerBonus = EffectEngine.build(owner).attributeSums()
                        .getOrDefault(CompiledBuild.sumKey(DAMAGE, "add_multiplied_base"), 0.0);
                double bystanderBonus = EffectEngine.build(bystander).attributeSums()
                        .getOrDefault(CompiledBuild.sumKey(DAMAGE, "add_multiplied_base"), 0.0);
                scenario.check(ownerBonus >= 0.10 - EPSILON, "owner receives star bonus, got " + ownerBonus);
                scenario.check(Math.abs(bystanderBonus) < EPSILON, "bystander receives no star bonus, got " + bystanderBonus);
            } finally {
                data.setTreeDraw(previousDraw);
                EffectEngine.refresh(owner);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starNameUsesServerName(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String previous = ServerConfig.STAR_SERVER_NAME.get();
            try {
                scenario.same("Star of Aurora", StarOfWorld.name(true, "Aurora").getString(), "dedicated server with name");
                scenario.same("Star of World", StarOfWorld.name(true, "").getString(), "dedicated server with empty name");
                scenario.same("Star of World", StarOfWorld.name(false, "Aurora").getString(), "integrated server ignores server name");
                ServerConfig.STAR_SERVER_NAME.set("");
                scenario.same("Star of World", StarOfWorld.name(scenario.server()).getString(), "server lookup fallback");
            } finally {
                ServerConfig.STAR_SERVER_NAME.set(previous);
            }
        });
    }
}
