package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.gametest.LegendaryPurchase;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

final class LegendaryQa {
    private static final String PREFIX = "celestialskilltree_qa_legendary_";
    private static final String STAR = CelestialSkillTree.MODID + ":star_of_world";
    private static final int MAX_SEEDS = 400;
    private static final int OPEN_TICKS = 4;
    private static final int FRAME_TICKS = 60;
    private static final int POINTS = 5000;
    private static final int POINT_CAP = 10_000;
    private static final int LEVEL = 24;
    private static final float XP_PROGRESS = 0.4f;
    private static final int OWNED_SECTORS = 2;
    private static final double ZOOM = 1.1;
    private static final double SECTOR_ZOOM = 0.35;
    private static final int LEGENDARY_BURST_TICKS = 12;
    private static final int STAR_BURST_TICKS = 15;
    private static final Payloads.Economy ECONOMY = new Payloads.Economy(100, 120, true, true, false, false);

    private static final Payloads.WorldRules NO_RULES = Payloads.WorldRules.NONE;

    private static SkillGraphSnapshot graph;
    private static Payloads.StarInfo star;
    private static long seed;

    private LegendaryQa() {
    }

    static void addShots(QaScript qa) {
        qa.then("generate a lucky tree with legendaries", () -> generate(qa));
        shot(qa, "tip", LegendaryQa::fresh, screen -> hover(screen, legendariesBySector().values().iterator().next().get(0)));
        shot(qa, "sector_links", LegendaryQa::fresh, screen -> {
            String legendary = legendariesBySector().values().iterator().next().get(0);
            TreeScreenQa.zoom(screen, SECTOR_ZOOM, legendary);
            TreeScreenQa.hover(screen, legendary);
            TreeScreenQa.zoom(screen, SECTOR_ZOOM, legendary);
        });
        shot(qa, "lucky_pair", LegendaryQa::fresh, screen -> hover(screen, luckySector().get(1)));
        shot(qa, "star_locked", LegendaryQa::fresh, screen -> hover(screen, STAR));
        shot(qa, "star_unlocked", LegendaryQa::owningTwoSectors, screen -> hover(screen, STAR));
        shot(qa, "star_unlocked_shift", LegendaryQa::owningTwoSectors, screen -> {
            ClientConfig.DETAILED_TOOLTIPS.set(true);
            hover(screen, STAR);
        });
        qa.then("turn detailed tooltips off", () -> ClientConfig.DETAILED_TOOLTIPS.set(false));
        purchaseShots(qa, "purchase", () -> legendariesBySector().values().iterator().next().get(0), LEGENDARY_BURST_TICKS);
        purchaseShots(qa, "star_purchase", () -> STAR, STAR_BURST_TICKS);
        qa.then("check the star unlocks with legendaries in two sectors",
                () -> qa.expect("legendaries owned in " + OWNED_SECTORS + " sectors", ownedSectors(owningTwoSectors()) >= OWNED_SECTORS));
    }

    private static void generate(QaScript qa) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        Catalog catalog = SeedTrees.loaded(server);
        for (seed = 1; seed <= MAX_SEEDS; seed++) {
            TreeGenerator.Result result = TreeGenerator.generate(SkillTreeManager.TREE_ID, catalog, seed, TreeDraw.EMPTY,
                    GeneratedTree.limits(server), TreeLayout.SEEDED, new TreeExtras(true, true));
            if (result.graph().isEmpty()) {
                continue;
            }
            graph = result.graph().get();
            if (legendariesBySector().values().stream().anyMatch(ids -> ids.size() >= 2)) {
                star = new Payloads.StarInfo(result.draw().star().orElseThrow().bonuses(), ServerConfig.STAR_SECTOR_SHARE.get(), "");
                qa.expect("seed " + seed + " has the Star of World", graph.contains(STAR));
                return;
            }
        }
        qa.expect("a lucky seed exists below " + MAX_SEEDS, false);
    }

    private static void shot(QaScript qa, String name, Supplier<PlayerSkillState> state, Consumer<SkillTreeScreen> frame) {
        qa.step("open legendary " + name, () -> open(state.get()), () -> qa.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        qa.step("frame legendary " + name, () -> frame.accept((SkillTreeScreen) Minecraft.getInstance().screen),
                () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
        qa.then("capture legendary " + name, () -> qa.capture(PREFIX + name + "_seed" + seed + ".png"));
    }

    private static void purchaseShots(QaScript qa, String name, Supplier<String> node, int ticksIntoBurst) {
        shot(qa, name + "_before", LegendaryQa::owningStar, screen -> TreeScreenQa.zoom(screen, ZOOM, node.get()));
        qa.step("play legendary " + name,
                () -> TreeScreenQa.playPurchase((SkillTreeScreen) Minecraft.getInstance().screen, node.get()),
                () -> qa.ticks() >= ticksIntoBurst, 2 * ticksIntoBurst);
        qa.then("capture legendary " + name, () -> qa.capture(PREFIX + name + "_seed" + seed + ".png"));
    }

    private static PlayerSkillState owningStar() {
        PlayerSkillState state = owningTwoSectors();
        AllocationService.confirm(graph, state, List.of(STAR));
        return state;
    }

    private static void open(PlayerSkillState state) {
        VisualQa.resize(new VisualQa.Resolution(1280, 720, 2));
        ClientSkillState.loadFixture(graph, state, ECONOMY, LEVEL, XP_PROGRESS);
        ClientSkillState.loadFixtureRules(new Payloads.WorldRules(NO_RULES.skyEvent(), NO_RULES.communityTiers(), NO_RULES.community(), NO_RULES.signs(), star));
        VisualQa.hideTutorial();
        Minecraft.getInstance().setScreen(new SkillTreeScreen());
    }

    private static void hover(SkillTreeScreen screen, String nodeId) {
        TreeScreenQa.zoom(screen, ZOOM, nodeId);
        TreeScreenQa.hover(screen, nodeId);
    }

    private static PlayerSkillState fresh() {
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, POINTS, POINT_CAP, true);
        return state;
    }

    private static PlayerSkillState owningTwoSectors() {
        PlayerSkillState state = fresh();
        legendariesBySector().entrySet().stream().limit(OWNED_SECTORS).forEach(entry -> learn(state, entry.getKey(), entry.getValue().get(0)));
        return state;
    }

    private static void learn(PlayerSkillState state, String sector, String legendary) {
        if (state.startingRoot().isEmpty()) {
            graph.nodes().values().stream().filter(node -> node.type() == NodeType.ROOT && sector.equals(node.sector())).findFirst()
                    .ifPresent(root -> AllocationService.confirm(graph, state, List.of(root.id())));
        }
        LegendaryPurchase.learn(graph, state, graph.node(legendary).orElseThrow());
    }

    private static long ownedSectors(PlayerSkillState state) {
        return graph.nodes().values().stream().filter(node -> node.type() == NodeType.LEGENDARY && state.isAllocated(node.id()))
                .map(SkillNodeDefinition::sector).distinct().count();
    }

    private static List<String> luckySector() {
        return legendariesBySector().values().stream().filter(ids -> ids.size() >= 2).findFirst().orElseThrow();
    }

    private static Map<String, List<String>> legendariesBySector() {
        return graph.nodes().values().stream().filter(node -> node.type() == NodeType.LEGENDARY).sorted((a, b) -> a.id().compareTo(b.id()))
                .collect(Collectors.groupingBy(SkillNodeDefinition::sector, TreeMap::new,
                        Collectors.mapping(SkillNodeDefinition::id, Collectors.toList())));
    }
}
