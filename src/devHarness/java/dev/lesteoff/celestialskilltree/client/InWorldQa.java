package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.EditorBugQa;
import dev.lesteoff.celestialskilltree.client.editor.EditorQa;
import dev.lesteoff.celestialskilltree.client.editor.EditorUsabilityQa;
import dev.lesteoff.celestialskilltree.client.render.SkyTint;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.qa.LegendaryDemo;
import dev.lesteoff.celestialskilltree.server.TreeViewers;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class InWorldQa {
    static final String WORLD = "celestialskilltree_qa";
    private static final long WORLD_SEED = 20261006L;
    private static final String SHOT_PREFIX = "celestialskilltree_qa_ingame_";
    private static final String SHOT_SUFFIX = "_1280x720.png";
    private static final String GUARDIAN = "celestialskilltree:guardian";
    private static final int WINDOW_WIDTH = 1280;
    private static final int WINDOW_HEIGHT = 720;
    private static final String DRAFT_NAME = "Kept change";
    private static final String APPLIED_OVER_NAME = "Applied over";
    private static final String RELOADED_SECTOR = "Reloaded sector";
    private static final int WORLD_LOAD_TICKS = 2400;
    private static final int SERVER_ANSWER_TICKS = 400;
    private static final int COMMAND_TICKS = 200;
    private static final int SETTLE_TICKS = 10;
    private static final int SLOW_SERVER_TICKS = 340;
    private static final int SKY_FADE_TICKS = 140;
    private static final int STAR_FLIGHT_TICKS = 45;
    private static final int FALLING_STARS = 6;
    private static final String ASTRAL_RESEARCH = "hellfirepvp.astralsorcery.common.research.ResearchHelper";
    private static final String ASTRAL_TIER = "hellfirepvp.astralsorcery.common.research.ResearchTier";
    private static final String ASTRAL_CONSTELLATIONS = "hellfirepvp.astralsorcery.common.lib.ConstellationsAS";
    private static final long DAY_TICKS = 24_000L;
    private static final long MIDNIGHT = 18_000L;
    private static final int LUNAR_ECLIPSE_PERIOD_DAYS = 68;
    private static final int ACTION_BAR_TICKS = 30;
    private static final float SKY_PITCH = -70f;
    private static final int LEGENDARY_SETUP_TICKS = 60;
    private static final int LEGENDARY_ACT_TICKS = 30;

    record Snapshot(int allocations, int available, int spent, int purchased, double maxHealth, long xp, long communityXp,
                            int graphRevision, boolean orbRequired) {
        static Snapshot take() {
            PlayerSkillState state = state();
            return new Snapshot(state.allocations().size(), state.availablePoints(), state.activeSpentPoints(), state.purchasedPoints(),
                    InWorldQa.maxHealth(), ClientSkillState.xpBalance(), ClientSkillState.worldRules().community().donated(),
                    ClientSkillState.graphRevision(), ClientSkillState.economy().orbRequired());
        }
    }

    private final QaScript script;
    private final String shotPrefix;
    private final String shotSuffix;
    private double healthAtJoin;

    InWorldQa(QaScript script) {
        this(script, SHOT_PREFIX, SHOT_SUFFIX);
    }

    InWorldQa(QaScript script, String shotPrefix, String shotSuffix) {
        this.script = script;
        this.shotPrefix = shotPrefix;
        this.shotSuffix = shotSuffix;
    }

    private void capture(String name) {
        script.capture(shotPrefix + name + shotSuffix);
    }

    private static Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    private static LocalPlayer player() {
        return minecraft().player;
    }

    private static PlayerSkillState state() {
        return ClientSkillState.state().orElseThrow();
    }

    private static SkillGraphSnapshot graph() {
        return ClientSkillState.graph().orElseThrow();
    }

    private static double maxHealth() {
        return player().getAttributeValue(Attributes.MAX_HEALTH);
    }

    static void command(String command) {
        player().connection.sendCommand(command);
    }

    static SkyEvent skyEvent() {
        return ClientSkillState.worldRules().skyEvent();
    }

    private static SkillTreeScreen screen() {
        if (!(minecraft().screen instanceof SkillTreeScreen)) {
            minecraft().setScreen(new SkillTreeScreen());
        }
        return (SkillTreeScreen) minecraft().screen;
    }

    static String situation() {
        if (player() == null || ClientSkillState.state().isEmpty()) {
            return "not in a world";
        }
        PlayerSkillState state = state();
        return "skills=" + state.allocations().size() + ", available=" + state.availablePoints() + ", purchased=" + state.purchasedPoints()
                + ", max health=" + maxHealth() + ", xp=" + ClientSkillState.xpBalance() + ", ready=" + ClientSkillState.ready()
                + ", request in flight=" + ClientSkillState.requestInFlight() + ", last answer=" + ClientSkillState.lastAnswer();
    }

    static boolean joined() {
        return player() != null && ClientSkillState.ready() && !ClientSkillState.isFixture();
    }

    private void show(String name, Runnable arrange) {
        script.step("show " + name, arrange, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture " + name, () -> capture(name));
    }

    void enterWorld() {
        enterWorld(WorldPresets.FLAT, WORLD_SEED);
    }

    void enterWorld(ResourceKey<WorldPreset> preset, long seed) {
        script.then("prepare the window", InWorldQa::prepareWindow);
        script.then("delete the previous QA world", InWorldQa::deleteWorld);
        script.then("set aside a tree saved by hand", QaSavedTree::setAside);
        script.whenFinished(QaSavedTree::restore);
        script.step("create the world", () -> createWorld(preset, seed), InWorldQa::joined, WORLD_LOAD_TICKS);
        script.then("check the fresh player", () -> {
            healthAtJoin = maxHealth();
            script.note("joined: " + graph().nodes().size() + " skills in the tree, max health " + healthAtJoin);
            script.expect("points of a fresh player", 0, state().availablePoints());
            script.expect("skills of a fresh player", 0, state().allocations().size());
            script.expect("a birth sign is assigned at the first login", state().sign().isPresent());
        });
    }

    static void prepareWindow() {
        Minecraft minecraft = minecraft();
        minecraft.getWindow().setWindowed(WINDOW_WIDTH, WINDOW_HEIGHT);
        minecraft.options.pauseOnLostFocus = false;
        resizeGui(2);
    }

    private static void resizeGui(int scale) {
        minecraft().options.guiScale().set(scale);
        minecraft().resizeDisplay();
    }

    private static void deleteWorld() {
        try (LevelStorageSource.LevelStorageAccess previous = minecraft().getLevelSource().createAccess(WORLD)) {
            previous.deleteLevel();
        } catch (IOException undeletable) {
            throw new UncheckedIOException(undeletable);
        }
    }

    private static void createWorld(ResourceKey<WorldPreset> preset, long seed) {
        ClientSkillState.reset();
        LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(),
                WorldDataConfiguration.DEFAULT);
        minecraft().createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(seed, preset != WorldPresets.FLAT, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(preset).value()
                        .createWorldDimensions(), new TitleScreen());
    }

    void addScenario() {
        QaCategory.SKY.includeInOwnFolder(script, this::addSkySteps);
        QaCategory.SKILLWORLD.includeInOwnFolder(script, () -> SkillWorldQa.addSteps(script));
        QaCategory.EDITOR.includeInOwnFolder(script, this::addEditorSteps);
        if (QaCategory.LEGENDARY.requestedByName()) {
            QaCategory.LEGENDARY.includeInOwnFolder(script, this::addLegendarySteps);
        }
        script.pause("let the screenshots reach the disk", 2 * SETTLE_TICKS);
    }

    private void addLegendarySteps() {
        script.then("close any screen", () -> {
            minecraft().setScreen(null);
            VisualQa.hideTutorial();
        });
        for (String path : LegendaryDemo.paths()) {
            String shot = "legendary_" + path.replace('/', '_');
            script.step("set up " + path, () -> command("legendaryqa setup " + path), () -> script.ticks() >= LEGENDARY_SETUP_TICKS,
                    2 * LEGENDARY_SETUP_TICKS);
            script.then("capture " + shot + " before", () -> capture(shot + "_1_before"));
            script.step("run " + path, () -> command("legendaryqa act " + path), () -> script.ticks() >= LEGENDARY_ACT_TICKS,
                    2 * LEGENDARY_ACT_TICKS);
            script.then("capture " + shot + " after", () -> capture(shot + "_2_after"));
        }
    }

    private void addCommunityViewingSteps() {
        script.step("open the community screen", () -> minecraft().setScreen(new CommunityScreen(null)), InWorldQa::serverSeesTheCommunityOpen,
                SERVER_ANSWER_TICKS);
        addDonationTargetSteps();
        script.step("close the community screen", () -> minecraft().setScreen(null), () -> !serverSeesTheCommunityOpen(), SERVER_ANSWER_TICKS);
    }

    private void addDonationTargetSteps() {
        AtomicReference<Payloads.WorldRules> rules = new AtomicReference<>();
        AtomicReference<String> chosen = new AtomicReference<>("");
        script.step("wait for a donation target", () -> { }, () -> !TreeScreenQa.selectedStar(community()).isEmpty(), SERVER_ANSWER_TICKS);
        script.then("switch the donation target", () -> {
            rules.set(ClientSkillState.worldRules());
            chosen.set(TreeScreenQa.selectedStar(community()));
            String other = rules.get().community().stars().stream().map(Payloads.StarProgress::id)
                    .filter(id -> !id.equals(chosen.get())).findFirst().orElseThrow();
            script.expect("choosing another star cancels donate all", TreeScreenQa.switchingStarDisarmsDonateAll(community(), other));
        });
        script.step("somebody else completes the star", () -> ClientSkillState.loadFixtureRules(completing(rules.get(), chosen.get())),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("the donation target stays", () -> {
            script.expect("a completed star stays selected", TreeScreenQa.selectedStar(community()).equals(chosen.get()));
            ClientSkillState.loadFixtureRules(rules.get());
        });
    }

    private static CommunityScreen community() {
        return (CommunityScreen) minecraft().screen;
    }

    private static Payloads.WorldRules completing(Payloads.WorldRules rules, String starId) {
        Payloads.Community community = rules.community();
        List<Payloads.StarProgress> stars = community.stars().stream().map(star -> star.id().equals(starId)
                ? new Payloads.StarProgress(starId, Integer.MAX_VALUE, CommunityProgress.StarStatus.LIT, star.patrons()) : star).toList();
        return new Payloads.WorldRules(rules.skyEvent(), rules.communityTiers(), new Payloads.Community(stars, community.ranking(),
                community.ownRank(), community.ownTotal(), community.anonymousXp(), community.patronCount()), rules.signs(), rules.star());
    }

    private static boolean serverSeesTheCommunityOpen() {
        return minecraft().getSingleplayerServer().getPlayerList().getPlayers().stream().anyMatch(TreeViewers::watchesCommunity);
    }

    private void addTreeScreenSteps() {
        script.step("hold a sword", () -> command("item replace entity @s weapon.mainhand with minecraft:netherite_sword"),
                () -> player().getAttributeValue(Attributes.ATTACK_DAMAGE) > 1, SERVER_ANSWER_TICKS);
        script.then("check the attack damage", () -> script.expect("the client knows the real attack damage",
                player().getAttributeValue(Attributes.ATTACK_DAMAGE) >= 8));
        script.step("open the tree after using the keyboard", () -> {
            minecraft().setLastInputType(InputType.KEYBOARD_TAB);
            minecraft().setScreen(new SkillTreeScreen());
        }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("check the search focus", () -> script.expect("the search does not take the keyboard",
                !TreeScreenQa.searchHasFocus((SkillTreeScreen) minecraft().screen)));
        show("stats_with_sword", () -> TreeScreenQa.showStats((SkillTreeScreen) minecraft().screen));
        script.then("put the sword away", () -> {
            minecraft().setScreen(null);
            command("item replace entity @s weapon.mainhand with minecraft:air");
        });
    }

    private void addEditorSteps() {
        addTreeScreenSteps();
        addCommunityViewingSteps();
        String[] notable = new String[1];
        script.then("forget the draft of an aborted run", EditorUsabilityQa::forgetLocalDraft);
        script.step("open start choice",() -> command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);
        show("editor_start_choice", () -> { });
        script.step("start from the current tree", EditorQa::chooseFromCurrent, EditorQa::isOpen, WORLD_LOAD_TICKS);
        script.then("pick a notable", () -> notable[0] = EditorQa.notable());
        show("editor_tour", () -> script.expect("the first-use tour shows", EditorQa.showTour()));
        script.then("close the tour", EditorQa::endTour);
        addEditorPanelSteps(notable);
        addEditorMapSteps(notable);
        addEditorReportSteps(notable);
        addSmallWindowSteps(notable);
        addDraftSteps(notable);
        addApplySteps(notable);
        addChangedOutsideSteps(notable);
        script.step("leave the editor and reset default tree", () -> {
            minecraft().setScreen(null);
            command(CelestialSkillTree.MODID + " editor");
            command(CelestialSkillTree.MODID + " tree reset confirm");
        }, () -> !GeneratedTree.defaultTreeExists() && !EditorQa.isOpen(), WORLD_LOAD_TICKS);
    }

    private void tryEdit(String name, Runnable edit) {
        show(name, edit);
        script.then("undo " + name, EditorQa::undoAll);
    }

    private void tryEdit(String name, String expected, BooleanSupplier edit) {
        tryEdit(name, () -> script.expect(expected, edit.getAsBoolean()));
    }

    private void addEditorPanelSteps(String[] notable) {
        show("editor_selected", () -> EditorQa.select(notable[0]));
        script.then("check the node panel", () -> {
            script.expect("node panel shows kind and class", EditorQa.nodePanelShowsKindAndClass());
            script.expect("copying a node id puts it on the clipboard", EditorQa.copyIdMatches(notable[0]));
        });
        show("editor_icon_picker", () -> {
            script.expect("the icon picker opens", EditorQa.openIconPicker(notable[0]));
            EditorQa.typeInPicker("pot");
        });
        script.then("close the icon picker", EditorQa::closeMenus);
        tryEdit("editor_create_effect_form", "creating a skill with an effect opens its form", EditorQa::createWithEffectOpensItsForm);
        tryEdit("editor_comma", "1,5 is read as one and a half", () -> EditorBugQa.aCommaIsADecimalPoint(notable[0]));
        script.then("require another skill", () -> EditorQa.requireAnotherSkill(notable[0]));
        tryEdit("editor_requirement_renamed", () -> {
            EditorQa.renameTheRequiredSkill(notable[0]);
            EditorQa.scrollThePanelToTheEnd();
        });
        show("editor_rename_then_describe", () -> EditorQa.renameThenClickTheDescription(notable[0]));
        script.then("type in the description", () -> script.expect("typing after a rename shows up in the description",
                EditorQa.typingReachesTheDescription(notable[0])));
        script.then("undo the rename", EditorQa::undoAll);
        show("editor_removed_effect", () -> script.expect("the effect has a remove button", EditorQa.removeTheOnlyEffectWithAClick()));
        script.then("press Enter after removing", () -> script.expect("Enter after removing an effect does nothing", EditorQa.enterIsHarmless()));
        script.then("undo the removed effect", EditorQa::undoAll);
        tryEdit("editor_group_form_after_arrow", "the group effect form survives an arrow key",
                () -> EditorBugQa.arrowKeepsTheGroupForm(notable[0]));
        script.then("write a long requirement list", () -> script.expect("a list of 40 required skills is not cut",
                EditorBugQa.aLongRequirementListIsKept(notable[0])));
        script.then("undo the long list", EditorQa::undoAll);
    }

    private void addEditorMapSteps(String[] notable) {
        boolean[] boxOk = new boolean[1];
        show("editor_box_select", () -> boxOk[0] = EditorQa.boxSelectsThree());
        script.then("check box selection and arrows", () -> {
            script.expect("box selection selects at least 3 nodes", boxOk[0]);
            EditorQa.select(notable[0]);
            script.expect("arrow key moves selection by 1", EditorQa.arrowsMoveSelection());
        });
        script.then("undo the arrow nudge", EditorQa::undoAll);
        script.then("Esc during a drag", () -> script.expect("Esc cancels the drag and keeps the editor open",
                EditorBugQa.escapeCancelsADrag(notable[0])));
        script.then("drag by the edge", () -> script.expect("a skill grabbed by its edge does not jump",
                EditorUsabilityQa.grabbingTheEdgeDoesNotJump(notable[0])));
        script.then("undo the drag by the edge", EditorQa::undoAll);
        tryEdit("editor_shapes_sizes", () -> EditorQa.applyShapesAndSizesPreview(notable[0]));
        script.then("draw a curve", () -> EditorQa.applyCurvePreview(notable[0]));
        script.pause("let the curve draw", SETTLE_TICKS);
        tryEdit("editor_curve_kept", "the curve stays after clicking away", EditorQa::curveSurvivesClickingAway);
        script.then("open the image picker", () -> script.expect("adding an image opens the icon picker", EditorQa.openImagePicker(notable[0])));
        script.pause("let the image picker draw", SETTLE_TICKS);
        show("editor_image", () -> script.expect("the picked icon becomes an image", EditorQa.pickTheFirstImage()));
        tryEdit("editor_image_locked", "a locked image does not move and can be unlocked", EditorUsabilityQa::aLockedImageIgnoresTheMouse);
        script.then("close the image menu", EditorQa::closeMenus);
        show("editor_group", () -> script.expect("several selected skills open the group panel", EditorUsabilityQa.severalSelectedShowTheGroup()));
        tryEdit("editor_choose_on_map", "a click on the map adds a requirement", () -> EditorUsabilityQa.aClickOnTheMapAddsARequirement(notable[0]));
        tryEdit("editor_typed_cost", "the cost can be typed", () -> EditorUsabilityQa.theCostCanBeTyped(notable[0]));
        String[] far = new String[1];
        show("editor_go_to_far_skill", () -> far[0] = EditorUsabilityQa.goToAFarSkill(notable[0]));
        script.pause("let the map arrive", 2 * SETTLE_TICKS);
        script.then("check the far skill", () -> script.expect("a search result moves the map to the skill", EditorUsabilityQa.isOnTheMap(far[0])));
        tryEdit("editor_link_problem", "a problem with a line selects the line", EditorUsabilityQa::aLinkProblemLeadsToTheLink);
        show("editor_more_menu",EditorUsabilityQa::openMoreMenu);
        script.then("close the More menu", EditorQa::closeMenus);
        show("editor_node_more_menu", () -> script.expect("the skill menu opens its More items", EditorUsabilityQa.openMoreOfASkill(notable[0])));
        script.then("close the skill menu", EditorQa::closeMenus);
        show("editor_effect_picker", () -> script.expect("the effect list opens", EditorUsabilityQa.openEffectPicker(notable[0])));
        show("editor_effect_picker_search", () -> EditorQa.typeInPicker("legend"));
        script.then("close the effect list", EditorQa::closeMenus);
        script.then("undo while linking", () -> script.expect("undo while linking leaves no broken path",
                EditorBugQa.undoWhileLinkingForgetsTheSkill(notable[0])));
        script.then("undo after linking", EditorQa::undoAll);
    }

    private void addEditorReportSteps(String[] notable) {
        show("editor_report_error", () -> EditorQa.breakTheFirstEffectAmount(EditorQa.conditionalNode().orElseThrow()));
        script.then("fix the local error", () -> {
            script.expect("an amount of 5000 is refused before Apply", EditorQa.reportHasErrors());
            script.expect("the report offers a fix for the amount", EditorQa.fixFromReport());
            script.expect("the fix clears the error", !EditorQa.reportHasErrors());
        });
        script.then("undo the broken amount", EditorQa::undoAll);
        show("editor_wrong_size", () -> EditorQa.writeAWrongSize(notable[0]));
        script.then("check the wrong size", () -> script.expect("the skill with a wrong size is still on the map and reported",
                EditorQa.currentGraph().contains(notable[0]) && EditorQa.reportHasErrors()));
        script.then("undo the wrong size", EditorQa::undoAll);
        show("editor_refused", () -> {
            EditorBugQa.refuse(notable[0]);
            script.expect("the refusal is written in plain words", EditorBugQa.reportSaysUnreachable());
        });
        script.then("edit after the refusal", () -> {
            EditorQa.rename(notable[0], DRAFT_NAME);
            script.expect("the old refusal leaves the report after an edit", !EditorBugQa.reportSaysUnreachable());
        });
        script.then("undo the edit after the refusal", EditorQa::undoAll);
    }

    private void addSmallWindowSteps(String[] notable) {
        show("editor_rename_hidden_panel", () -> script.expect("a double click opens the hidden panel to rename",
                EditorBugQa.doubleClickOpensTheHiddenPanel(notable[0])));
        script.then("use the largest interface", () -> {
            EditorQa.closeMenus();
            resizeGui(3);
        });
        show("editor_menu_small_window", () -> script.expect("every item of the menu fits in a small window",
                EditorBugQa.everyMenuItemFits(notable[0])));
        script.then("close the menu", EditorQa::closeMenus);
        show("editor_picker_small_window", () -> script.expect("the last option of a list is reachable in a small window",
                EditorBugQa.theLastOptionIsReachable()));
        script.then("close the list", EditorQa::closeMenus);
        show("editor_shortcuts_small_window", EditorUsabilityQa::openShortcuts);
        script.then("back to the normal interface", () -> {
            EditorUsabilityQa.closeShortcuts();
            resizeGui(2);
        });
        script.then("resize with a popup open", () -> script.expect("resizing closes the open menu and list",
                EditorBugQa.resizingClosesPopups(notable[0])));
    }

    private void addDraftSteps(String[] notable) {
        script.then("make a change to keep", () -> EditorQa.rename(notable[0], DRAFT_NAME));
        script.step("leave edit mode with changes", () -> command(CelestialSkillTree.MODID + " editor"),
                () -> !EditorQa.isEditing() && minecraft().screen == null, COMMAND_TICKS);
        script.step("ask for the editor again", () -> command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);
        script.step("open the draft", EditorQa::chooseFromCurrent, EditorQa::isOpen, WORLD_LOAD_TICKS);
        show("editor_draft_restored", () -> EditorQa.select(notable[0]));
        script.then("check the draft", () -> script.expect("the unapplied change is back", EditorQa.isNamed(notable[0], DRAFT_NAME)));
    }

    private void addApplySteps(String[] notable) {
        Vec2[] moved = new Vec2[1];
        show("editor_moved_preview", () -> moved[0] = EditorQa.dragInPreview(notable[0]));
        script.then("check the preview moved", () -> script.expect("the preview moves the node before Apply",
                EditorQa.previewShows(notable[0], moved[0])));
        int[] contents = new int[1];
        script.step("apply on a server that takes long", () -> contents[0] = EditorQa.sendToASilentServer(),
                () -> script.ticks() >= SLOW_SERVER_TICKS, 2 * SLOW_SERVER_TICKS);
        script.then("the slow server refuses", () -> {
            script.expect("the editor stays locked while a slow server applies", EditorQa.staysLockedAt(contents[0], notable[0]));
            script.expect("the edits are still there after the answer", EditorQa.refusalKeepsTheEdits(contents[0]));
        });
        script.step("apply the moved notable", EditorQa::apply,
                () -> EditorQa.treeShows(notable[0], moved[0]) && EditorQa.clean(), WORLD_LOAD_TICKS);
        script.then("check the editor is unlocked", () -> {
            script.expect("the editor unlocks after the reload", !EditorQa.isWaitingForTheServer());
            script.expect("the skill stays selected after Apply", EditorUsabilityQa.isSelected(notable[0]));
        });
        show("editor_after_apply", () -> EditorQa.select(notable[0]));
    }

    private void addChangedOutsideSteps(String[] notable) {
        script.step("the tree changes outside the editor", () -> EditorBugQa.moveOutsideTheEditor(notable[0]),
                EditorBugQa::treeChangedOutside, WORLD_LOAD_TICKS);
        script.step("apply over a changed tree", () -> {
            EditorQa.rename(notable[0], APPLIED_OVER_NAME);
            EditorQa.apply();
        }, EditorBugQa::offersToApplyOver, WORLD_LOAD_TICKS);
        show("editor_apply_over", () -> script.expect("the edits are still there", EditorQa.isNamed(notable[0], APPLIED_OVER_NAME)));
        script.step("confirm applying over it", EditorBugQa::applyOver, EditorQa::clean, WORLD_LOAD_TICKS);
        script.then("check what was applied", () -> script.expect("the edits were applied over the changed tree",
                EditorQa.isNamed(notable[0], APPLIED_OVER_NAME)));
        script.then("show the sectors", EditorBugQa::showTheSectors);
        script.pause("let the sectors draw", SETTLE_TICKS);
        show("editor_sectors_reloaded", () -> EditorBugQa.reloadWithARenamedSector(RELOADED_SECTOR));
        script.then("check the sector list", () -> script.expect("the sector list follows a reload", EditorBugQa.sectorListShows(RELOADED_SECTOR)));
    }

    void addSkySteps() {
        script.step("eclipse at noon", () -> {
            minecraft().setScreen(null);
            player().setXRot(SKY_PITCH);
            command("time set noon");
            command("weather clear");
            command("celestialskilltree world eclipse");
        }, () -> skyEvent() == SkyEvent.ECLIPSE && script.ticks() >= SKY_FADE_TICKS, 2 * SKY_FADE_TICKS);
        script.then("capture eclipse_sky", () -> capture("eclipse_sky"));
        script.step("go to the Nether during the eclipse", () -> command("execute in minecraft:the_nether run tp @s 0 128 0"),
                () -> minecraft().level.dimension() == Level.NETHER && minecraft().screen == null && script.ticks() >= SETTLE_TICKS, WORLD_LOAD_TICKS);
        script.then("the Nether has no eclipse", () -> script.expect("the eclipse never tints another dimension", !SkyTint.active()));
        script.step("come back to the eclipse", () -> command("execute in minecraft:overworld run tp @s 0 -60 0"),
                () -> minecraft().level.dimension() == Level.OVERWORLD && minecraft().screen == null && SkyTint.active(), WORLD_LOAD_TICKS);
        script.step("star shower at midnight", () -> {
            command("celestialskilltree world stop");
            command("time set midnight");
            command("celestialskilltree world shower");
        }, () -> skyEvent() == SkyEvent.STAR_SHOWER && script.ticks() >= SKY_FADE_TICKS, 2 * SKY_FADE_TICKS);
        script.step("call falling stars", () -> {
            for (int star = 0; star < FALLING_STARS; star++) {
                command("celestialskilltree world star @s");
            }
        }, () -> script.ticks() >= STAR_FLIGHT_TICKS, 2 * STAR_FLIGHT_TICKS);
        script.then("capture falling_stars", () -> capture("falling_stars"));
        script.step("stop the star shower", () -> command("celestialskilltree world stop"), () -> skyEvent() == SkyEvent.NONE, COMMAND_TICKS);
    }

    void addAstralSteps() {
        script.step("reach Luminance in Astral Sorcery", () -> {
            minecraft().setScreen(null);
            minecraft().options.hideGui = false;
            command("gamerule sendCommandFeedback false");
            command("time set noon");
            command("tp @s ~ ~ ~ 180 0");
            minecraft().gui.getChat().clearMessages(false);
            onServerPlayer(player -> {
                Reflection.callStatic(ASTRAL_RESEARCH, "wipeProgress", player);
                Reflection.callStatic(ASTRAL_RESEARCH, "setResearchProgress", player, Reflection.staticField(ASTRAL_TIER, "LUMINANCE"));
            });
        }, () -> script.ticks() >= ACTION_BAR_TICKS, 2 * ACTION_BAR_TICKS);
        script.then("capture astral_tier_reward", () -> capture("astral_tier_reward"));
        script.step("memorize Armara", () -> onServerPlayer(player -> Reflection.callStatic(ASTRAL_RESEARCH, "memorizeConstellation", player,
                ((Supplier<?>) Reflection.staticField(ASTRAL_CONSTELLATIONS, "ARMARA")).get())),
                () -> script.ticks() >= ACTION_BAR_TICKS, 2 * ACTION_BAR_TICKS);
        script.then("capture astral_constellation_reward", () -> capture("astral_constellation_reward"));
        script.step("midnight of Astral Sorcery's lunar eclipse", () -> {
            minecraft().options.hideGui = true;
            player().setXRot(SKY_PITCH);
            command("weather clear");
            long lunarEclipseDay = (minecraft().level.getDayTime() / DAY_TICKS / LUNAR_ECLIPSE_PERIOD_DAYS + 1) * LUNAR_ECLIPSE_PERIOD_DAYS;
            command("time set " + (lunarEclipseDay * DAY_TICKS + MIDNIGHT));
        }, () -> skyEvent() == SkyEvent.STAR_SHOWER && script.ticks() >= SKY_FADE_TICKS, 2 * SKY_FADE_TICKS);
        script.step("call falling stars", () -> {
            for (int star = 0; star < FALLING_STARS; star++) {
                command("celestialskilltree world star @s");
            }
        }, () -> script.ticks() >= STAR_FLIGHT_TICKS, 2 * STAR_FLIGHT_TICKS);
        script.then("capture astral_lunar_shower", () -> capture("astral_lunar_shower"));
    }

    static void onServerPlayer(Consumer<ServerPlayer> action) {
        MinecraftServer server = minecraft().getSingleplayerServer();
        UUID id = player().getUUID();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    void addShowcaseSteps() {
        String small = ",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[0.6f,0.6f,0.6f]}}";
        script.step("lay out the blocks and items", () -> {
            command("time set noon");
            command("weather clear");
            command("tp @s ~ ~ ~ 180 12");
            command("setblock ~-2 ~ ~-3 celestialskilltree:stellar_condenser");
            command("setblock ~ ~ ~-3 celestialskilltree:community_basin");
            command("setblock ~2 ~ ~-3 celestialskilltree:telescope[facing=north]");
            command("summon minecraft:item_display ~-1 ~2.3 ~-3 {item:{id:\"celestialskilltree:living_fragment\",count:1},billboard:\"center\"" + small);
            command("summon minecraft:item_display ~1 ~2.3 ~-3 {item:{id:\"celestialskilltree:stellar_ammo\",count:1},billboard:\"center\"" + small);
        }, () -> script.ticks() >= SKY_FADE_TICKS, 2 * SKY_FADE_TICKS);
        script.then("capture showcase", () -> capture("showcase"));
        script.step("look at the telescope from the side", () -> command("tp @s ~4.5 ~0.5 ~-3 90 15"),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture showcase_side", () -> capture("showcase_side"));
        script.step("look into the community basin", () -> command("tp @s 0.5 -58.2 -1 180 60"),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture showcase_basin", () -> capture("showcase_basin"));
    }
}
