package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SignService;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

final class UsabilityQa {
    private static final String HUB = "celestialskilltree:duelist/hub";
    private static final VisualQa.Resolution NORMAL = new VisualQa.Resolution(1280, 720, 2);
    private static final VisualQa.Resolution BIG_GUI = new VisualQa.Resolution(1280, 720, 3);
    private static final Map<String, String> SAMPLE_COUNTERS = Map.of("store_damage", "+6", "target_streak", "+30%",
            "dodge_stacks", "3/5", "refund_mana", "2/4", "break_streak", "7/10");
    private static final int DRAW_TICKS = 10;
    private static final int GLIDE_TICKS = 30;

    private UsabilityQa() {
    }

    static void addSteps(QaScript qa, Runnable openFreshTree, Runnable openLearnedTree) {
        addTourSteps(qa, openFreshTree);
        addKeyboardSteps(qa, openLearnedTree);
        addSearchSteps(qa, openLearnedTree);
        addMarksSteps(qa, openLearnedTree);
        addSignSteps(qa, openLearnedTree);
        addCommunityKeyboardSteps(qa);
        addShortcutSteps(qa, openLearnedTree);
        addTooltipSteps(qa, openLearnedTree);
        addPriceSteps(qa, openFreshTree);
    }

    private static void addTourSteps(QaScript qa, Runnable openFreshTree) {
        qa.step("open the tree for the first time", () -> {
            openFreshTree.run();
            ClientConfig.TREE_TOUR_SEEN.set(false);
        }, () -> qa.ticks() >= GLIDE_TICKS, 2 * GLIDE_TICKS);
        for (String stop : List.of("root", "mark", "confirm")) {
            qa.then("capture the tour: " + stop, () -> qa.capture("tour_" + stop + ".png"));
            qa.pause("let the shot finish", 2);
            qa.then("go on with the tour", () -> press(GLFW.GLFW_KEY_ENTER));
            qa.pause("draw the next stop", DRAW_TICKS);
        }
        qa.then("the tour ends", () -> qa.expect("the tour is remembered as seen", ClientConfig.TREE_TOUR_SEEN.get()));
    }

    private static void addKeyboardSteps(QaScript qa, Runnable openLearnedTree) {
        open(qa, "the tree for the keyboard", openLearnedTree);
        qa.then("walk with the arrows", () -> {
            TreeScreenQa.zoom(tree(), 1.0, HUB);
            TreeScreenQa.focus(tree(), HUB);
            TreeScreenQa.hoverNothing(tree());
            press(GLFW.GLFW_KEY_RIGHT);
            qa.expect("an arrow moves the focus", !HUB.equals(TreeScreenQa.focused(tree())));
        });
        qa.pause("draw the focused skill", GLIDE_TICKS);
        qa.then("capture the focused skill", () -> qa.capture("keyboard_focus_tooltip.png"));
        qa.pause("let the shot finish", 2);
        qa.then("open the reset question", () -> TreeScreenQa.setup(tree(), List.of(), false, true));
        qa.pause("draw the question", DRAW_TICKS);
        qa.then("select the other button", () -> press(GLFW.GLFW_KEY_RIGHT));
        qa.pause("draw the selected button", DRAW_TICKS);
        qa.then("capture the selected button", () -> qa.capture("reset_question_by_keyboard.png"));
    }

    private static void addSearchSteps(QaScript qa, Runnable openLearnedTree) {
        open(qa, "the tree for the search", openLearnedTree);
        qa.then("search the whole tree", () -> {
            TreeScreenQa.fit(tree());
            TreeScreenQa.hoverNothing(tree());
            TreeScreenQa.search(tree(), "damage");
        });
        qa.pause("draw the results", GLIDE_TICKS);
        qa.then("zoom out", () -> TreeScreenQa.fit(tree()));
        qa.pause("draw the veil", DRAW_TICKS);
        qa.then("capture the results", () -> qa.capture("search_veil.png"));
    }

    private static void addMarksSteps(QaScript qa, Runnable openLearnedTree) {
        open(qa, "the tree for the marks", openLearnedTree);
        AtomicReference<String> marked = new AtomicReference<>();
        qa.then("mark a skill, close and come back", () -> {
            TreeScreenQa.clickNode(tree(), skillWithinReach());
            marked.set(TreeScreenQa.pending(tree()));
            press(GLFW.GLFW_KEY_ESCAPE);
            qa.expect("one Esc closes the tree with marks", Minecraft.getInstance().screen == null);
            Minecraft.getInstance().setScreen(new SkillTreeScreen());
        });
        qa.pause("draw the tree again", GLIDE_TICKS);
        qa.then("the marks are still there", () -> {
            qa.expect("the marks survive closing the tree", marked.get(), TreeScreenQa.pending(tree()));
            qa.expect("something was marked", !TreeScreenQa.pendingNodes(tree()).isEmpty());
            TreeScreenQa.fit(tree());
            TreeScreenQa.focusConfirm(tree());
        });
        qa.pause("draw the confirm tooltip", GLIDE_TICKS);
        qa.then("capture the confirm tooltip", () -> qa.capture("confirm_tooltip_gains.png"));
    }

    private static void addSignSteps(QaScript qa, Runnable openLearnedTree) {
        AtomicReference<Payloads.WorldRules> rules = new AtomicReference<>();
        open(qa, "the tree for the signs", openLearnedTree);
        qa.then("read the birth chart with one sign", () -> {
            rules.set(ClientSkillState.worldRules());
            SignService.set(ClientSkillState.state().orElseThrow(), rules.get().signIds().getFirst());
            VisualQa.resize(BIG_GUI);
            TreeScreenQa.openSign(tree());
        });
        qa.pause("draw one sign", DRAW_TICKS);
        qa.then("capture one sign", () -> qa.capture("birth_sign_one_big_gui.png"));
        qa.pause("let the shot finish", 2);
        qa.then("get a second sign", () -> ClientSkillState.loadFixtureRules(withSecondSign(rules.get())));
        qa.pause("draw two signs", DRAW_TICKS);
        qa.then("capture two signs", () -> qa.capture("birth_sign_two_big_gui.png"));
        qa.pause("let the shot finish", 2);
        qa.then("back to the normal size", () -> VisualQa.resize(NORMAL));
        qa.pause("draw two signs again", DRAW_TICKS);
        qa.then("capture two signs at the normal size", () -> qa.capture("birth_sign_two.png"));
        qa.pause("let the shot finish", 2);
        qa.then("close with the tree key", () -> {
            press(GLFW.GLFW_KEY_O);
            qa.expect("the tree key closes the birth chart", Minecraft.getInstance().screen == null);
            ClientSkillState.loadFixtureRules(rules.get());
        });
    }

    private static void addCommunityKeyboardSteps(QaScript qa) {
        open(qa, "the community for the keyboard", () -> Minecraft.getInstance().setScreen(new CommunityScreen(null)));
        qa.then("walk between the stars", () -> {
            CommunityScreen community = (CommunityScreen) Minecraft.getInstance().screen;
            String before = TreeScreenQa.selectedStar(community);
            List.of(GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN).forEach(key -> {
                if (before.equals(TreeScreenQa.selectedStar(community))) {
                    press(key);
                }
            });
            qa.expect("an arrow selects another star", !before.equals(TreeScreenQa.selectedStar(community)));
        });
        qa.pause("draw the selected star", DRAW_TICKS);
        qa.then("capture the selected star", () -> qa.capture("community_star_by_keyboard.png"));
        qa.pause("let the shot finish", 2);
        qa.then("leave the community", () -> Minecraft.getInstance().setScreen(null));
    }

    private static void addShortcutSteps(QaScript qa, Runnable openLearnedTree) {
        open(qa, "the tree for the shortcuts", openLearnedTree);
        qa.then("search with and without accents", () -> {
            List<String> plain = TreeScreenQa.hits(tree(), "damage");
            qa.expect("the search finds something", !plain.isEmpty());
            qa.expect("accents do not change the search", plain, TreeScreenQa.hits(tree(), "dámãge"));
            TreeScreenQa.hits(tree(), "");
        });
        qa.then("open the stats with a mouse button", () -> {
            InputConstants.Key usual = TreeKeys.STATS.getKey();
            TreeKeys.STATS.setKey(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_4));
            tree().mouseClicked(tree().width / 2.0, tree().height / 2.0, GLFW.GLFW_MOUSE_BUTTON_4);
            qa.expect("an extra mouse button opens the stats", TreeScreenQa.statsOpen(tree()));
            TreeKeys.STATS.setKey(usual);
            press(GLFW.GLFW_KEY_C);
            qa.expect("the stats key closes the stats", !TreeScreenQa.statsOpen(tree()));
        });
        AtomicReference<TreeScreenQa.View> jumped = new AtomicReference<>();
        qa.then("go home with reduced motion", () -> {
            ClientConfig.REDUCED_MOTION.set(true);
            TreeScreenQa.fit(tree());
            jumped.set(TreeScreenQa.view(tree()));
            press(GLFW.GLFW_KEY_HOME);
        });
        qa.pause("draw one frame", 2);
        qa.then("the camera is already home", () -> {
            qa.expect("the camera moved", !jumped.get().equals(TreeScreenQa.view(tree())));
            jumped.set(TreeScreenQa.view(tree()));
        });
        qa.pause("wait as long as a glide", GLIDE_TICKS);
        qa.then("the camera did not glide", () -> {
            qa.expect("the camera stays where it jumped", jumped.get(), TreeScreenQa.view(tree()));
            ClientConfig.REDUCED_MOTION.set(false);
        });
    }

    private static void addTooltipSteps(QaScript qa, Runnable openLearnedTree) {
        open(qa, "the tree for the tooltips", openLearnedTree);
        qa.then("hover a skill with the stats open", () -> {
            ClientConfig.HIGH_CONTRAST.set(true);
            press(GLFW.GLFW_KEY_C);
            TreeScreenQa.zoom(tree(), 1.0, HUB);
            TreeScreenQa.hoverAt(tree(), HUB, 0.3, 0.4);
        });
        captureTooltip(qa, "stats_open_tooltip.png");
        qa.then("hover a critical damage skill", () -> {
            ClientConfig.HIGH_CONTRAST.set(false);
            press(GLFW.GLFW_KEY_C);
            TreeScreenQa.hover(tree(), skillWith(node -> node.effects().stream().anyMatch(effect ->
                    effect instanceof SkillEffect.Attribute attribute && attribute.attribute().equals(ModAttributes.CRIT_DAMAGE.getId().toString()))));
        });
        captureTooltip(qa, "critical_damage_tooltip.png");
        qa.then("hover a legendary in a small window", () -> {
            VisualQa.resize(BIG_GUI);
            ClientConfig.DETAILED_TOOLTIPS.set(true);
            TreeScreenQa.hover(tree(), skillWith(node -> node.type() == NodeType.LEGENDARY));
        });
        captureTooltip(qa, "tall_tooltip.png");
        qa.then("back to the normal size", () -> {
            ClientConfig.DETAILED_TOOLTIPS.set(false);
            VisualQa.resize(NORMAL);
        });
    }

    private static void addPriceSteps(QaScript qa, Runnable openFreshTree) {
        open(qa, "the tree for the price", openFreshTree);
        qa.then("read the price", () -> TreeScreenQa.focusBuy(tree()));
        captureTooltip(qa, "price_in_levels.png");
    }

    static void captureTooltip(QaScript qa, String fileName) {
        qa.pause("draw " + fileName, GLIDE_TICKS);
        qa.then("capture " + fileName, () -> qa.capture(fileName));
        qa.pause("let the shot finish", 2);
    }

    private static String skillWith(Predicate<SkillNodeDefinition> wanted) {
        return ClientSkillState.graph().orElseThrow().nodes().values().stream().filter(wanted).findFirst().orElseThrow().id();
    }

    static void addHudSteps(QaScript qa) {
        qa.then("show the legendary counters", () -> {
            Minecraft.getInstance().setScreen(null);
            Map<String, String> counters = countersInTree();
            qa.expect("the tree has a legendary with a counter", !counters.isEmpty());
            LegendaryHud.show(counters);
        });
        qa.pause("draw the counters", DRAW_TICKS);
        qa.then("capture the counters", () -> qa.capture("legendary_counters_hud.png"));
        qa.then("hide the counters", LegendaryHud::clear);
        qa.step("get enough XP for a point", () -> {
            PointReminder.forget();
            InWorldQa.command("experience add @s 30 levels");
        },
                () -> ClientSkillState.xpBalance() >= ClientSkillState.economy().nextPointCost(), 10 * GLIDE_TICKS);
        qa.pause("draw the reminder", DRAW_TICKS);
        qa.then("capture the reminder", () -> qa.capture("point_reminder.png"));
        qa.then("take the XP back", () -> InWorldQa.command("experience set @s 0 levels"));
    }

    private static Map<String, String> countersInTree() {
        Map<String, String> counters = new HashMap<>(SAMPLE_COUNTERS);
        counters.keySet().retainAll(ClientSkillState.graph().orElseThrow().nodes().values().stream()
                .flatMap(node -> node.effects().stream()).filter(SkillEffect.Special.class::isInstance)
                .map(effect -> ((SkillEffect.Special) effect).kind()).toList());
        return counters;
    }

    private static String skillWithinReach() {
        SkillGraphSnapshot graph = ClientSkillState.graph().orElseThrow();
        PlayerSkillState state = ClientSkillState.state().orElseThrow();
        return state.allocations().keySet().stream().flatMap(id -> graph.neighbours(id).stream()).filter(id -> !state.isAllocated(id))
                .filter(id -> PathFinder.route(graph, state, List.of(), id)
                        .filter(route -> route.valid() && route.newNodes().size() == 1).isPresent())
                .findFirst().orElseThrow();
    }

    private static Payloads.WorldRules withSecondSign(Payloads.WorldRules rules) {
        return new Payloads.WorldRules(rules.skyEvent(), rules.communityTiers(), rules.community(), rules.signs(), rules.star(),
                rules.signIds().get(rules.signIds().size() / 2));
    }

    private static void open(QaScript qa, String what, Runnable open) {
        qa.step("open " + what, open, () -> qa.ticks() >= DRAW_TICKS, 2 * DRAW_TICKS);
    }

    private static void press(int key) {
        Screen screen = Minecraft.getInstance().screen;
        screen.keyPressed(key, 0, 0);
    }

    private static SkillTreeScreen tree() {
        return (SkillTreeScreen) Minecraft.getInstance().screen;
    }
}
