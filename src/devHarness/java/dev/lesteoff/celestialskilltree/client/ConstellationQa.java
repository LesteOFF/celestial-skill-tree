package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import dev.lesteoff.celestialskilltree.progression.PathFinder;

import java.util.List;

final class ConstellationQa {
    private static final int SIZE = 2700;
    private static final String START = "celestialskilltree:berserker/hub";
    private static final String END = "celestialskilltree:mage/hub";

    static QaScript plan() {
        var qa = new QaScript("Short", ShortQa.REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.NORMAL, 8472931L);
        qa.then("camera", MediaQa::setUpCamera);
        qa.then("frame", () -> ShortQa.resizeFrame(1920, 1080));
        int index = 0;
        for (var biome : List.of(Biomes.PLAINS, Biomes.FROZEN_PEAKS, Biomes.CHERRY_GROVE)) {
            int shot = ++index;
            qa.then("daylight", () -> InWorldQa.command("time set " + (shot == 3 ? 11900 : 2000)));
            qa.then("landscape", () -> MediaQa.teleportToBiome(biome, 16, 25f, 14f));
            qa.pause("load", 540);
            qa.then("capture", () -> qa.capture("land-" + shot + ".png"));
        }
        qa.then("square", () -> {
            ShortQa.resizeFrame(SIZE, SIZE);
            TreeScreenQa.paceReveal(100000, () -> net.minecraft.Util.getMillis() / 1000.0);
        });
        qa.pause("resize", 12);
        for (String seed : List.of("8472931", "Emberveil", "-19384726", "Frostspire", "502781", "Velthorn", "39180422")) {
            qa.then("generate", () -> open(qa, seed));
            qa.pause("reveal", 32);
            qa.then("save", () -> save(qa, seed));
        }
        qa.pause("write", 16);
        qa.whenFinished(TreeScreenQa::restoreReveal);
        qa.whenFinished(() -> Minecraft.getInstance().stop());
        return qa;
    }

    private static void open(QaScript qa, String seed) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        var result = TreeGenerator.generate(SkillTreeManager.TREE_ID, SeedTrees.loaded(server),
                WorldOptions.parseSeed(seed).orElseThrow(), TreeDraw.EMPTY, GeneratedTree.limits(server),
                TreeLayout.SEEDED, new TreeExtras(true, true));
        var rules = Payloads.WorldRules.NONE;
        var bonuses = result.draw().star().orElseThrow().bonuses();
        var star = new Payloads.StarInfo(bonuses, ServerConfig.STAR_SECTOR_SHARE.get(), "");
        bonuses.forEach(b -> qa.note(seed + " bonus " + b.attribute() + " " + b.percent()));
        var economy = new Payloads.Economy(100, 120, true, true, false, false);
        ClientSkillState.loadFixture(result.graph().orElseThrow(), new PlayerSkillState(), economy, 24, 0.4f);
        ClientSkillState.loadFixtureRules(new Payloads.WorldRules(rules.skyEvent(), rules.communityTiers(), rules.community(), rules.signs(), star));
        VisualQa.hideTutorial();
        var screen = new SkillTreeScreen();
        Minecraft.getInstance().setScreen(screen);
        TreeScreenQa.hoverNothing(screen);
        TreeScreenQa.fit(screen);
    }

    private static void save(QaScript qa, String seed) {
        var screen = (SkillTreeScreen) Minecraft.getInstance().screen;
        var graph = ClientSkillState.graph().orElseThrow();
        var state = new PlayerSkillState();
        LedgerService.grant(state, 5000, 10000, true);
        AllocationService.confirm(graph, state, List.of(START));
        var path = PathFinder.route(graph, state, List.of(), END).filter(PathFinder.Route::valid).orElseThrow();
        qa.note(seed + " route " + START + " " + String.join(" ", path.newNodes()));
        for (var node : graph.nodes().values()) {
            if (node.isRoot() || node.type() == NodeType.LEGENDARY || path.newNodes().contains(node.id())) {
                var pos = TreeScreenQa.pixelOf(screen, node.position(), SIZE);
                qa.note(seed + " node " + node.id() + " " + pos.x() + " " + pos.y() + " " + node.icon());
            }
        }
        qa.capture(seed + "-v2.png");
    }
}
