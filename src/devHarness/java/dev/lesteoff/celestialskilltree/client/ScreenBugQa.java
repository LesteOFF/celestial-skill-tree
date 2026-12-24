package dev.lesteoff.celestialskilltree.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

final class ScreenBugQa {
    private static final String CLASS = "celestialskilltree:copy_class";
    private static final String ROOT = "celestialskilltree:copy_root";
    private static final String ORIGINAL = "celestialskilltree:copy_original";
    private static final String COPY = "celestialskilltree:copy_copy";
    private static final String ICON = "celestialskilltree:textures/skill_icons/big_heart.png";
    private static final String LONGEST_NAME = "WWWWWWWWWWWWWWWW";
    private static final int POINTS = 10;
    private static final Payloads.Economy AT_THE_LIMIT = new Payloads.Economy(100, POINTS, true, true, false, false);
    private static final VisualQa.Resolution WIDE = new VisualQa.Resolution(1280, 720, 2);
    private static final VisualQa.Resolution SHORT = new VisualQa.Resolution(1280, 480, 2);
    private static final int LEVELS = 3;
    private static final int DRAW_TICKS = 10;
    private static final int GLIDE_TICKS = 30;

    private ScreenBugQa() {
    }

    static void addSteps(QaScript qa, Runnable openTree, Runnable openTreeWithSealedSkills) {
        addCameraSteps(qa, openTree);
        addCopySteps(qa);
        addUndoSteps(qa);
        addSealedSteps(qa, openTreeWithSealedSkills);
        addCommunitySteps(qa);
    }

    private static void addUndoSteps(QaScript qa) {
        qa.then("the tree changes and the player undoes", () -> {
            ClientSkillState.loadFixture(treeWithoutCopies(), new PlayerSkillState(), AT_THE_LIMIT, 24, 0.4f);
            TreeScreenQa.undo(tree());
            qa.expect("undo never marks a skill that no longer exists", List.of(), TreeScreenQa.pendingNodes(tree()));
        });
        qa.pause("draw the changed tree", DRAW_TICKS);
    }

    private static void addSealedSteps(QaScript qa, Runnable openTreeWithSealedSkills) {
        qa.step("open a tree with sealed skills", openTreeWithSealedSkills, () -> qa.ticks() >= DRAW_TICKS, 2 * DRAW_TICKS);
        qa.then("click a sealed skill", () -> qa.expect("clicking a sealed skill explains why",
                TreeScreenQa.clickingASealedSkillExplainsWhy(tree())));
        qa.pause("draw the explanation", DRAW_TICKS);
        qa.then("capture the explanation", () -> qa.capture("sealed_skill_message.png"));
    }

    private static void addCameraSteps(QaScript qa, Runnable openTree) {
        AtomicReference<TreeScreenQa.View> whole = new AtomicReference<>();
        qa.then("the opening wave plays once", () -> qa.expect("the opening wave never plays again", TreeScreenQa.revealPlaysOnce()));
        qa.step("open the tree for the camera checks", openTree, () -> qa.ticks() >= DRAW_TICKS, 2 * DRAW_TICKS);
        qa.then("see the whole tree", () -> {
            TreeScreenQa.fit(tree());
            TreeScreenQa.openClassList(tree());
            whole.set(TreeScreenQa.view(tree()));
        });
        qa.pause("draw the sector list", DRAW_TICKS);
        qa.then("right click a sector", () -> qa.expect("the right button does not pick a sector", !TreeScreenQa.rightClickPicksAClass(tree())));
        qa.then("fly to a sector", () -> TreeScreenQa.pickSecondClass(tree()));
        qa.pause("fly for a moment", 2);
        qa.then("ask for the whole tree during the flight", () -> TreeScreenQa.fit(tree()));
        qa.pause("wait past the end of the flight", GLIDE_TICKS);
        qa.then("the camera obeys", () -> qa.expectNear("the flight does not pull the camera back", whole.get().zoom(),
                TreeScreenQa.view(tree()).zoom()));
        qa.then("hide the interface with a question open", () -> {
            TreeScreenQa.showHelp(tree());
            Minecraft.getInstance().options.hideGui = true;
        });
        qa.pause("draw the window alone", DRAW_TICKS);
        qa.then("capture the window with the interface hidden", () -> qa.capture("panel_with_interface_hidden.png"));
        qa.pause("let the shot finish", 2);
        qa.then("show the interface", () -> Minecraft.getInstance().options.hideGui = false);
    }

    private static void addCopySteps(QaScript qa) {
        qa.step("open a tree with a mirrored copy", ScreenBugQa::openCopyTree, () -> qa.ticks() >= DRAW_TICKS, 2 * DRAW_TICKS);
        qa.then("click the copy", () -> {
            TreeScreenQa.clickNode(tree(), COPY);
            qa.expect("clicking the copy marks the original", List.of(ORIGINAL), TreeScreenQa.pendingNodes(tree()));
        });
        qa.pause("draw the marked copy", GLIDE_TICKS);
        qa.then("capture the marked copy at the point limit", () -> qa.capture("marked_copy_at_point_limit.png"));
        qa.then("mark every level through the copy", () -> {
            TreeScreenQa.clickNode(tree(), COPY);
            TreeScreenQa.clickNode(tree(), COPY);
            qa.expect("the copy marks every level", "1 node(s), " + LEVELS + " point(s)", TreeScreenQa.pending(tree()));
        });
        qa.pause("draw every marked level", GLIDE_TICKS);
        qa.then("capture every marked level", () -> qa.capture("copy_with_every_level_marked.png"));
        qa.then("click the full copy", () -> {
            TreeScreenQa.clickNode(tree(), COPY);
            qa.expect("clicking the full copy removes the mark", List.of(), TreeScreenQa.pendingNodes(tree()));
        });
    }

    private static void addCommunitySteps(QaScript qa) {
        AtomicReference<Payloads.WorldRules> rules = new AtomicReference<>();
        qa.step("open the community with long names", () -> {
            rules.set(ClientSkillState.worldRules());
            ClientSkillState.loadFixtureRules(withLongNames(rules.get()));
            VisualQa.resize(WIDE);
            Minecraft.getInstance().setScreen(new CommunityScreen(null));
            if (!TreeScreenQa.communityPanelsOpen()) {
                TreeScreenQa.toggleCommunityPanels();
            }
        }, () -> qa.ticks() >= GLIDE_TICKS, 2 * GLIDE_TICKS);
        qa.then("both panels are open", () -> qa.expect("both community panels are open", TreeScreenQa.communityPanelsOpen()));
        qa.then("capture the long names", () -> qa.capture("community_long_names.png"));
        qa.step("make the window short", () -> VisualQa.resize(SHORT), () -> qa.ticks() >= GLIDE_TICKS, 2 * GLIDE_TICKS);
        qa.then("capture the short window", () -> qa.capture("community_short_window.png"));
        qa.then("click the ranking title", () -> qa.expect("the ranking title opens the full list when the ranking does not fit",
                TreeScreenQa.clickingTheRankingTitleOpensTheFullList(community())));
        qa.pause("draw the full list", DRAW_TICKS);
        qa.then("capture the full list", () -> qa.capture("community_full_list.png"));
        qa.then("close the full list", () -> qa.expect("only the left button closes the list",
                TreeScreenQa.onlyTheLeftButtonClosesTheList(community())));
        qa.then("leave the community", () -> {
            ClientSkillState.loadFixtureRules(rules.get());
            Minecraft.getInstance().setScreen(null);
            VisualQa.resize(WIDE);
        });
    }

    private static Payloads.WorldRules withLongNames(Payloads.WorldRules rules) {
        List<Payloads.Patron> patrons = IntStream.range(0, Payloads.Community.SHORT_RANKING)
                .mapToObj(place -> new Payloads.Patron(LONGEST_NAME, 123_456_789L - place)).toList();
        List<Payloads.StarProgress> stars = rules.community().stars().stream().map(star -> new Payloads.StarProgress(star.id(),
                star.donated(), star.status(), patrons.subList(0, Payloads.StarProgress.MAX_PATRONS))).toList();
        return new Payloads.WorldRules(rules.skyEvent(), rules.communityTiers(),
                new Payloads.Community(stars, patrons, 1, 123_456_789L, 0, patrons.size()), rules.signs(), rules.star());
    }

    private static void openCopyTree() {
        SkillGraphSnapshot graph = copyTree();
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, POINTS, POINTS, true);
        AllocationService.confirm(graph, state, List.of(ROOT));
        ClientSkillState.loadFixture(graph, state, AT_THE_LIMIT, 24, 0.4f);
        Minecraft.getInstance().setScreen(new SkillTreeScreen());
    }

    private static SkillGraphSnapshot copyTree() {
        return assemble(List.of(node(ROOT, "root", 0, Optional.empty()), node(ORIGINAL, "minor", 72, Optional.empty()),
                node(COPY, "minor", 144, Optional.of(ORIGINAL))), List.of(new HandTree.HandLink(ROOT, ORIGINAL, "path", List.of(), false)));
    }

    private static SkillGraphSnapshot treeWithoutCopies() {
        return assemble(List.of(node(ROOT, "root", 0, Optional.empty())), List.of());
    }

    private static SkillGraphSnapshot assemble(List<HandTree.HandNode> nodes, List<HandTree.HandLink> links) {
        HandTree tree = new HandTree(HandTree.VERSION, List.of(new HandTree.HandClass(CLASS, "Copies", 0xFF336699, ICON)), nodes, links,
                List.of(), Optional.empty());
        ValidationReport report = new ValidationReport();
        return HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report)
                .orElseThrow(() -> new IllegalStateException(report.errors().toString()));
    }

    private static HandTree.HandNode node(String id, String kind, double x, Optional<String> mirrorOf) {
        return new HandTree.HandNode(id, kind, Optional.of(CLASS), new Vec2(x, 0), "Heart", "", ICON, 1, LEVELS, new JsonArray(), 1.0,
                Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0, new JsonObject(), mirrorOf);
    }

    private static SkillTreeScreen tree() {
        return (SkillTreeScreen) Minecraft.getInstance().screen;
    }

    private static CommunityScreen community() {
        return (CommunityScreen) Minecraft.getInstance().screen;
    }
}
