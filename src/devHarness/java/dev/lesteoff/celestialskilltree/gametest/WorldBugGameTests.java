package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.NodeSources;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.generation.StarDraw;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.ProgressionService;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.progression.XpCurve;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.CommunityTree;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;

@PrefixGameTestTemplate(false)
public final class WorldBugGameTests {
    private static final String BATCH = "world_bugs";
    private static final String CLASS = "celestialskilltree:pack_class";
    private static final String ROOT = "celestialskilltree:pack_root";
    private static final String SHIELD = "celestialskilltree:pack_shield";
    private static final String SHIELD_COPY = "celestialskilltree:pack_shield_copy";
    private static final String BEYOND = "celestialskilltree:pack_beyond";
    private static final String ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";
    private static final String NO_REQUIREMENTS = "{}";
    private static final int OWNER_LEVEL = 4;
    private static final int SAMPLE_SEEDS = 12;

    private WorldBugGameTests() {
    }

    private static HandTree.HandNode node(String id, String kind, double x, String group, String requires, String mirrorOf) {
        Optional<String> classId = kind.equals("star") ? Optional.empty() : Optional.of(CLASS);
        return new HandTree.HandNode(id, kind, classId, new Vec2(x, 0), id, "", ICON, kind.equals("root") ? 1 : 2, 1, new JsonArray(), 1.0,
                Optional.empty(), Optional.ofNullable(group), Optional.empty(), false, 1.0,
                JsonParser.parseString(requires).getAsJsonObject(), Optional.ofNullable(mirrorOf));
    }

    private static HandTree.HandLink link(String a, String b) {
        return new HandTree.HandLink(a, b, "path", List.of(), false);
    }

    private static HandTree tree(List<HandTree.HandNode> nodes, List<HandTree.HandLink> links) {
        return new HandTree(HandTree.VERSION, List.of(new HandTree.HandClass(CLASS, "Pack", 0x336699, ICON)), nodes, links, List.of(),
                Optional.empty());
    }

    private static HandTree mirrorTree(HandTree.HandNode... extra) {
        List<HandTree.HandNode> nodes = new ArrayList<>(List.of(
                node(ROOT, "root", 0, null, NO_REQUIREMENTS, null),
                node(SHIELD, "minor", 60, null, NO_REQUIREMENTS, null),
                node(SHIELD_COPY, "minor", 120, null, NO_REQUIREMENTS, SHIELD),
                node(BEYOND, "minor", 180, null, "{'all_of':['" + SHIELD_COPY + "']}", null)));
        nodes.addAll(List.of(extra));
        return tree(nodes, List.of(link(ROOT, SHIELD), link(SHIELD_COPY, BEYOND)));
    }

    static void withHandTree(Scenario scenario, HandTree handTree, Consumer<MinecraftServer> body) {
        MinecraftServer server = scenario.server();
        WorldSkillData data = WorldSkillData.of(server);
        TreeDraw drawBefore = data.treeDraw().draw();
        try {
            TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
            TreeFolderGameTests.writeRawFiles(TreeFolder.folder(), handTree);
            body.accept(server);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } finally {
            TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
            data.setTreeOrigin(TreeOrigin.DRAWN);
            data.setTreeDraw(drawBefore);
            GeneratedTree.generateFor(server);
        }
    }

    static void loadHandTree(MinecraftServer server) {
        WorldSkillData.of(server).setTreeOrigin(TreeOrigin.DEFAULT);
        GeneratedTree.generateFor(server);
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "celestialskilltree " + command);
    }

    private static void unlock(ServerPlayer player, String skills) {
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(OWNER_LEVEL),
                "celestialskilltree player @s node unlock " + skills + " grant_cost");
    }

    private static void sameTreeAfterRestarts(Scenario scenario, Catalog catalog, String what) {
        for (long seed = 1; seed <= SAMPLE_SEEDS; seed++) {
            TreeGenerator.Result born = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY);
            TreeGenerator.Result restarted = TreeGenerator.generate(RealTree.TREE, catalog, seed, born.draw());
            TreeGenerator.Result again = TreeGenerator.generate(RealTree.TREE, catalog, seed, restarted.draw());
            String where = what + ", seed " + seed;
            scenario.same(born.graph().orElseThrow().nodes(), restarted.graph().orElseThrow().nodes(), where + ": first restart");
            scenario.same(born.graph().orElseThrow().nodes(), again.graph().orElseThrow().nodes(), where + ": second restart");
        }
    }

    private static Catalog catalogOf(Map<String, JsonElement> themes) {
        return CatalogFixtures.parseMany(CatalogFixtures.classFile(), themes).catalog().orElseThrow();
    }

    private static Map<String, JsonElement> themes(int count, int notablesEach) {
        Map<String, JsonElement> themes = new TreeMap<>();
        for (int theme = 0; theme < count; theme++) {
            JsonObject[] notables = new JsonObject[notablesEach];
            for (int notable = 0; notable < notablesEach; notable++) {
                notables[notable] = CatalogFixtures.conditionalNotable("n" + theme + "_" + notable);
            }
            themes.put(CatalogFixtures.THEME + theme, CatalogFixtures.themeWith(notables));
        }
        return themes;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aCrowdedSectorStaysTheSameAfterARestart(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            sameTreeAfterRestarts(scenario, catalogOf(CatalogFixtures.sampleThemes(6, "hole_a", "hole_b", "hole_c", "hole_d", "hole_e",
                    "hole_f", "hole_g", "hole_h")), "more black holes than orbits");
            sameTreeAfterRestarts(scenario, catalogOf(themes(4, 32)), "more notables than room");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aSkillBesideABlackHoleStaysTheSameAfterARestart(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            sameTreeAfterRestarts(scenario, catalogOf(themes(8, 0)), "no notables");
            Map<String, JsonElement> few = themes(8, 0);
            few.putAll(themes(1, 2));
            sameTreeAfterRestarts(scenario, catalogOf(few), "two notables");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void aHandMadeTreeGetsItsStarBonuses(GameTestHelper helper) {
        Scenario.run(helper, scenario -> withHandTree(scenario,
                mirrorTree(node(TreeAssembler.STAR_OF_WORLD_ID, "star", 300, null, NO_REQUIREMENTS, null)), server -> {
                    WorldSkillData data = WorldSkillData.of(server);
                    data.setTreeDraw(TreeDraw.EMPTY);
                    loadHandTree(server);
                    Optional<StarDraw> star = data.treeDraw().draw().star();
                    scenario.check(star.isPresent() && !star.get().bonuses().isEmpty(), "the star has bonuses");
                    scenario.check(data.treeDraw().draw().classes().isEmpty(), "nothing else is drawn");
                    GeneratedTree.generateFor(server);
                    scenario.same(star, data.treeDraw().draw().star(), "the bonuses stay after a reload");
                }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void aBrokenTreeIsNeverSwitchedTo(GameTestHelper helper) {
        Scenario.run(helper, scenario -> withHandTree(scenario,
                mirrorTree(node("celestialskilltree:pack_lost", "minor", 300, null, NO_REQUIREMENTS, null)), server -> {
                    String before = scenario.graph().fingerprint();
                    run(server, "tree use_default confirm");
                    scenario.same(TreeOrigin.DRAWN, WorldSkillData.of(server).treeOrigin(), "the world keeps its tree");
                    scenario.same(before, scenario.graph().fingerprint(), "the active tree is untouched");
                }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void aBrokenDatapackLeavesTheHandMadeTreeAlone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> withHandTree(scenario, mirrorTree(), server -> {
            try {
                Field pending = GeneratedTree.class.getDeclaredField("pending");
                pending.setAccessible(true);
                Object healthy = pending.get(null);
                Method accept = GeneratedTree.class.getDeclaredMethod("accept", CatalogParser.Outcome.class, LayoutOverrides.class,
                        ValidationReport.class, List.class, Map.class);
                accept.setAccessible(true);
                try {
                    CatalogParser.Outcome empty = new CatalogParser.Outcome(Optional.empty(), new ValidationReport());
                    accept.invoke(null, empty, LayoutOverrides.EMPTY, new ValidationReport(), List.of("skill_themes/a:b: unreadable JSON"), Map.of());
                    loadHandTree(server);
                    scenario.same(SkillTreeManager.LoadResult.APPLIED, SkillTreeManager.lastResult(), "a broken theme does not matter");
                    scenario.check(scenario.graph().contains(SHIELD), "the hand-made tree is active");
                    accept.invoke(null, empty, LayoutOverrides.EMPTY, new ValidationReport(), List.of("skill_migrations/a:b: unreadable JSON"), Map.of());
                    GeneratedTree.generateFor(server);
                    scenario.same(SkillTreeManager.LoadResult.KEPT_PREVIOUS, SkillTreeManager.lastResult(), "a broken migration still counts");
                } finally {
                    pending.set(null, healthy);
                }
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(failure);
            }
        }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theEditorStartsFromSkillsChangedByScripts(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var resources = scenario.server().getResourceManager();
            String id = "celestialskilltree:testers/changed";
            JsonObject original = CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("sample"));
            JsonObject doubled = original.deepCopy();
            doubled.getAsJsonObject("minor").getAsJsonArray("effects").get(0).getAsJsonObject().addProperty("amount", 2.0);
            Consumer<SkillEvents.CatalogLoading> script = event -> {
                event.getCatalog().addTheme(id, original);
                event.getCatalog().addTheme(id, doubled);
            };
            NeoForge.EVENT_BUS.addListener(SkillEvents.CatalogLoading.class, script);
            try {
                scenario.same(doubled, TreeFolder.catalogFiles(resources).get(NodeSources.themePath(id)), "the changed theme is converted");
            } finally {
                NeoForge.EVENT_BUS.unregister(script);
            }
            scenario.check(!SkillTreeReloadListener.readCatalog(resources, new ArrayList<>()).themes().containsKey(id), "it is not in the files");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void configPricesApplyToAHandMadeTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> withHandTree(scenario, mirrorTree(), server -> {
            int before = ServerConfig.COST_MINOR.get();
            try {
                ServerConfig.COST_MINOR.set(7);
                loadHandTree(server);
                scenario.same(7, scenario.graph().nodes().get(SHIELD).cost(), "price of a minor");
            } finally {
                ServerConfig.COST_MINOR.set(before);
            }
        }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void copiesOwnedByOlderVersionsAreDropped(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            PlayerSkillState state = new PlayerSkillState();
            List.of(ROOT, SHIELD, SHIELD_COPY).forEach(id -> state.grantForEditor(id, id.equals(ROOT)));
            Reconciler.reconcile(state, assembled(scenario, mirrorTree()), Map.of());
            scenario.check(state.isAllocated(SHIELD) && !state.isAllocated(SHIELD_COPY), "only the original stays");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void thePointLimitCountsGrantedPoints(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            PlayerSkillState state = new PlayerSkillState();
            LedgerService.grant(state, 40, 120, false);
            ProgressionService.Settings settings = new ProgressionService.Settings(true, 120, XpCurve.DEFAULT);
            scenario.same(80, ProgressionService.purchasePoints(state, Long.MAX_VALUE, settings, 120).bought(), "points left to buy");
            scenario.same(120, state.totalPoints(), "total points");
            scenario.check(!ProgressionService.purchasePoint(state, Long.MAX_VALUE, settings).ok(), "nothing left to buy");
        });
    }

    private static SkillGraphSnapshot assembled(Scenario scenario, HandTree handTree) {
        ValidationReport report = new ValidationReport();
        Optional<SkillGraphSnapshot> graph = HandTreeAssembler.assemble(handTree, KnownIds.PERMISSIVE, report);
        scenario.check(!report.hasErrors(), "the tree assembles: " + report.errors());
        return graph.orElseThrow();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void requiringACopyAcceptsTheOriginal(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            PlayerSkillState state = new PlayerSkillState();
            LedgerService.grant(state, 10, 100, true);
            AllocationService.BatchResult result = AllocationService.confirm(assembled(scenario, mirrorTree()), state, List.of(ROOT, SHIELD, BEYOND));
            scenario.check(result.ok(), "the original meets the requirement: " + result.rejection());
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void mistakesInADatapackAreReported(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            requiringBothSidesOfAChoiceWarns(scenario);
            aMisspelledExclusivePartnerWarns(scenario);
            wrongValuesInADatapackWarn(scenario);
        });
    }

    private static void requiringBothSidesOfAChoiceWarns(Scenario scenario) {
        String left = "celestialskilltree:pack_left";
        String right = "celestialskilltree:pack_right";
        HandTree impossible = tree(List.of(node(ROOT, "root", 0, null, NO_REQUIREMENTS, null),
                        node(left, "minor", 60, "pair", NO_REQUIREMENTS, null), node(right, "minor", -60, "pair", NO_REQUIREMENTS, null),
                        node(BEYOND, "minor", 120, null, "{'all_of':['" + left + "','" + right + "']}", null)),
                List.of(link(ROOT, left), link(ROOT, right), link(ROOT, BEYOND)));
        ValidationReport report = new ValidationReport();
        scenario.check(HandTreeAssembler.assemble(impossible, KnownIds.PERMISSIVE, report).isPresent(), "the tree still loads: " + report.errors());
        scenario.same(1L, warnings(report, "exclude each other"), "warnings about the choice");
    }

    private static long warnings(ValidationReport report, String text) {
        return report.warnings().stream().filter(issue -> issue.message().contains(text)).count();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theExtraLegendaryStaysInItsSector(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = LegendaryDrawGameTests.syntheticCatalog();
            List<String> before = LegendaryDrawGameTests.SECTORS.subList(1, 4);
            int luckyWorlds = 0;
            for (long seed = 1; seed <= 500; seed++) {
                Map<String, List<String>> born = LegendaryDrawer.draw(catalog::legendariesOf, before, seed, TreeDraw.EMPTY);
                if (born.values().stream().allMatch(legendaries -> legendaries.size() == 1)) {
                    continue;
                }
                luckyWorlds++;
                TreeDraw saved = new TreeDraw(born.entrySet().stream()
                        .map(entry -> new TreeDraw.ClassDraw(entry.getKey(), Map.of(), List.of(), entry.getValue())).toList());
                Map<String, List<String>> grown = LegendaryDrawer.draw(catalog::legendariesOf, LegendaryDrawGameTests.SECTORS, seed, saved);
                born.forEach((sector, legendaries) -> scenario.same(legendaries, grown.get(sector), "legendaries of " + sector));
                scenario.same(1, grown.get(LegendaryDrawGameTests.SECTORS.getFirst()).size(), "legendaries of the new sector");
            }
            scenario.check(luckyWorlds > 10, "lucky worlds sampled: " + luckyWorlds);
        });
    }

    private static void aMisspelledExclusivePartnerWarns(Scenario scenario) {
        Map<String, JsonElement> keystones = Map.of(
                "celestialskilltree:testers/typo", keystone("celestialskilltree:testers/lef"),
                "celestialskilltree:testers/left", keystone("celestialskilltree:testers/right"),
                "celestialskilltree:testers/right", keystone("celestialskilltree:testers/left"));
        CatalogParser.Outcome parsed = new CatalogParser(McKnownIds.INSTANCE).parse(new CatalogSources(
                Map.of(CatalogFixtures.CLASS, CatalogFixtures.classFile()), CatalogFixtures.sampleThemes(6), keystones, Optional.empty()));
        Catalog catalog = parsed.catalog().orElseThrow(() -> new IllegalStateException(parsed.report().issues().toString()));
        TreeGenerator.Result result = TreeGenerator.generate(RealTree.TREE, catalog, 1, TreeDraw.EMPTY);
        scenario.check(result.graph().isPresent(), "the tree still loads");
        scenario.same(1L, warnings(result.report(), "'celestialskilltree:testers/lef'"), "warnings about the typo");
        scenario.same(1L, warnings(result.report(), "players can own both"), "warnings about partners");
    }

    private static JsonObject keystone(String partner) {
        JsonObject keystone = CatalogFixtures.attributeNotable("keystone");
        keystone.remove("id");
        keystone.addProperty("class", CatalogFixtures.CLASS);
        keystone.addProperty("text", "Plain description.");
        keystone.addProperty("exclusive_with", partner);
        return keystone;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void twoModsCanShareASkillName(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String own = GraphParser.derivedId("moda:hub", "moda:spark");
            String other = GraphParser.derivedId("moda:hub", "modb:spark");
            scenario.check(!own.equals(other), "each link has its own id: " + own + " and " + other);
            scenario.same("moda:edge/hub--spark", own, "links inside one mod keep their id");
        });
    }

    private static void wrongValuesInADatapackWarn(Scenario scenario) {
        JsonObject json = new JsonObject();
        json.addProperty("toggleable", "yes");
        json.addProperty("tier", 2.9);
        json.add("max_rank", new JsonPrimitive(3));
        json.addProperty("hidden", true);
        ValidationReport report = new ValidationReport();
        JsonFields fields = new JsonFields(json, "test", "", report);
        scenario.check(!fields.flag("toggleable"), "read as before");
        scenario.same(2, fields.integer("tier", 0), "read as before");
        scenario.same(2, report.warnings().size(), "one warning for each wrong value");
        scenario.same(3, fields.integer("max_rank", 0), "a whole number");
        scenario.check(fields.flag("hidden"), "a real flag");
        scenario.same(2, report.issues().size(), "right values are quiet");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void unlockCommandsChargeTheRightPrice(GameTestHelper helper) {
        Scenario.run(helper, scenario -> withHandTree(scenario, mirrorTree(), server -> {
            loadHandTree(server);
            ServerPlayer first = scenario.blankPlayer();
            unlock(first, ROOT);
            scenario.check(ModAttachments.state(first).isAllocated(ROOT), "the root is learned");
            scenario.same(0, ModAttachments.state(first).availablePoints(), "the free root leaves no point behind");
            for (int attempt = 0; attempt < 8; attempt++) {
                ServerPlayer player = scenario.blankPlayer();
                unlock(player, "random 50");
                PlayerSkillState state = ModAttachments.state(player);
                scenario.same(3, state.allocations().size(), "every skill is learned");
                scenario.same(0, state.availablePoints(), "no point is left behind");
            }
        }));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void aHugeCommunityAmountIsRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String star = CommunityTree.stars().getFirst().id();
            scenario.communityProgress(Map.of(star, 5L));
            run(scenario.server(), "world community add " + star + " " + Long.MAX_VALUE);
            scenario.same(5L, (long) CommunityTree.progress(scenario.server()).getOrDefault(star, 0L), "the star keeps its experience");
            run(scenario.server(), "world community add " + star + " 10");
            scenario.same(15L, (long) CommunityTree.progress(scenario.server()).getOrDefault(star, 0L), "a normal amount still works");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void resettingTheCommunityAsksFirst(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String star = CommunityTree.stars().getFirst().id();
            ServerPlayer donor = scenario.blankPlayer();
            scenario.communityProgress(Map.of(star, 5L));
            WorldSkillData.of(scenario.server()).credit(donor.getUUID(), "donor", star, 5);
            run(scenario.server(), "world community reset");
            scenario.same(5L, (long) CommunityTree.progress(scenario.server()).getOrDefault(star, 0L), "nothing changes without confirm");
            run(scenario.server(), "world community reset confirm");
            scenario.same(0L, (long) CommunityTree.progress(scenario.server()).getOrDefault(star, 0L), "the star is empty after confirm");
            scenario.same(Map.of(), CommunityTree.patrons(scenario.server()), "the donors are forgotten");
        });
    }
}
