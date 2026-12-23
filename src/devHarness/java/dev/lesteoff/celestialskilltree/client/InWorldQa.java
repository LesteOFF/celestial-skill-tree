package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.EditorQa;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.qa.LegendaryDemo;
import dev.lesteoff.celestialskilltree.server.TreeViewers;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class InWorldQa {
    static final String WORLD = "celestialskilltree_qa";
    private static final long WORLD_SEED = 20261006L;
    private static final String SHOT_PREFIX = "celestialskilltree_qa_ingame_";
    private static final String SHOT_SUFFIX = "_1280x720.png";
    private static final String GUARDIAN = "celestialskilltree:guardian";
    private static final String HUB = GUARDIAN + "/hub";
    private static final String COLONIST = "celestialskilltree:colonist";
    private static final String COLONIST_HUB = COLONIST + "/hub";
    private static final int WINDOW_WIDTH = 1280;
    private static final int WINDOW_HEIGHT = 720;
    private static final String DRAFT_NAME = "Kept change";
    private static final int WORLD_LOAD_TICKS = 2400;
    private static final int CLIPBOARD_TICKS = 10;
    private static final int SERVER_ANSWER_TICKS = 400;
    private static final int COMMAND_TICKS = 200;
    private static final int SETTLE_TICKS = 10;
    private static final int SLOW_SERVER_TICKS = 340;
    private static final int RETRY_TICKS = 40;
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
    private static final int MOST_EXPENSIVE_SKILL = 10;
    private static final float SKY_PITCH = -70f;
    private static final int LEGENDARY_SETUP_TICKS = 60;
    private static final int LEGENDARY_ACT_TICKS = 30;

    private record TetraItem(String item, List<String> bonuses) {
    }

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
    private List<String> route = List.of();
    private String target = "";
    private double healthAtJoin;
    private int expectedCost;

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

    private static Optional<List<String>> validRouteTo(String targetId) {
        return validRouteTo(HUB, targetId);
    }

    private static Optional<List<String>> validRouteTo(String startingHub, String targetId) {
        PlayerSkillState simulated = state().copy();
        List<String> nodes = new ArrayList<>();
        if (simulated.startingRoot().isEmpty()) {
            AllocationService.confirm(graph(), simulated, List.of(startingHub));
            nodes.add(startingHub);
        }
        return PathFinder.route(graph(), simulated, List.of(), targetId).filter(PathFinder.Route::valid).map(found -> {
            nodes.addAll(found.newNodes());
            return nodes;
        });
    }

    private static List<String> routeTo(String targetId) {
        return routeTo(HUB, targetId);
    }

    private static List<String> routeTo(String startingHub, String targetId) {
        return validRouteTo(startingHub, targetId).orElseThrow(() -> new IllegalStateException("no valid route to " + targetId
                + ": " + PathFinder.route(graph(), state(), List.of(), targetId)));
    }

    private static int costOf(List<String> nodes) {
        PlayerSkillState wealthy = state().copy();
        LedgerService.grant(wealthy, nodes.size() * MOST_EXPENSIVE_SKILL, Integer.MAX_VALUE, true);
        return AllocationService.confirm(graph(), wealthy, nodes).totalCost();
    }

    private void confirm(List<String> nodes) {
        TreeScreenQa.setup(screen(), nodes, false, false);
        TreeScreenQa.confirm(screen());
    }

    private boolean learnedRoute() {
        if (route.stream().allMatch(state()::isAllocated)) {
            return true;
        }
        if (!ClientSkillState.requestInFlight() && script.ticks() % RETRY_TICKS == 0) {
            confirm(route);
        }
        return false;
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
                        .createWorldDimensions());
    }

    void addScenario() {
        QaCategory.SKY.includeInOwnFolder(script, this::addSkySteps);
        QaCategory.EDITOR.includeInOwnFolder(script, this::addEditorSteps);
        QaCategory.LEGENDARY.includeInOwnFolder(script, this::addLegendarySteps);
        QaCategory.BRIDGES.includeInOwnFolder(script, () -> BridgeQa.addInWorldSteps(script));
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
        script.then("check the community messages", () -> script.expect("the server knows when the community screen opens and closes", true));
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
        useLanguage("pt_br");
        script.step("open the tree in Portuguese", () -> minecraft().setScreen(new SkillTreeScreen()),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        show("tree_sectors_pt_br", () -> TreeScreenQa.openClassList((SkillTreeScreen) minecraft().screen));
        script.then("close the tree", () -> minecraft().setScreen(null));
        useLanguage("en_us");
    }

    private void useLanguage(String language) {
        AtomicReference<CompletableFuture<Void>> reload = new AtomicReference<>();
        script.step("switch to " + language, () -> {
            minecraft().getLanguageManager().setSelected(language);
            minecraft().options.languageCode = language;
            reload.set(minecraft().reloadResourcePacks());
        }, () -> reload.get().isDone() && minecraft().getOverlay() == null, WORLD_LOAD_TICKS);
    }

    private void addEditorSteps() {
        addTreeScreenSteps();
        addCommunityViewingSteps();
        String[] notable = new String[1];
        Vec2[] moved = new Vec2[1];
        AtomicReference<Optional<String>> conditional = new AtomicReference<>(Optional.empty());
        script.step("open start choice", () -> command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);
        show("editor_start_choice", () -> { });
        script.step("cancel the start choice", EditorQa::cancelStartChoice, () -> script.ticks() >= RETRY_TICKS, 2 * RETRY_TICKS);
        script.then("check the start choice stays closed", () -> script.expect("cancelling closes the start choice", minecraft().screen == null));
        script.step("open start choice again", () -> command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);
        script.step("start from the current tree", EditorQa::chooseFromCurrent, EditorQa::isOpen, WORLD_LOAD_TICKS);
        script.then("pick a notable", () -> notable[0] = EditorQa.notable());
        show("editor_tour", () -> script.expect("the first-use tour shows", EditorQa.showTour()));
        show("editor_tour_2", EditorQa::nextTourStop);
        show("editor_tour_3", EditorQa::nextTourStop);
        script.then("close the tour", EditorQa::endTour);
        show("editor_open", () -> EditorQa.lookAt(notable[0]));
        show("editor_selected", () -> EditorQa.select(notable[0]));
        show("editor_player_preview", () -> script.expect("the player tooltip preview button exists", EditorQa.hoverPlayerPreview(notable[0])));
        script.then("move the cursor back to the map", EditorQa::parkCursor);
        show("editor_icon_picker", () -> script.expect("the icon picker opens", EditorQa.openIconPicker(notable[0])));
        show("editor_icon_search", () -> EditorQa.typeInPicker("pot"));
        script.then("close the icon picker", EditorQa::closeMenus);
        show("editor_rules", () -> script.expect("the rule menu opens", EditorQa.openRuleMenu()));
        script.then("close the rule menu", EditorQa::closeMenus);
        show("editor_add_effect", () -> script.expect("the add effect menu opens", EditorQa.openAddEffectMenu()));
        script.then("close the add effect menu", EditorQa::closeMenus);
        script.then("check node panel shows kind and class",
                () -> script.expect("node panel shows kind and class", EditorQa.nodePanelShowsKindAndClass()));
        script.then("copy node id", () -> EditorQa.copyId(notable[0]));
        script.pause("let other programs read the clipboard", CLIPBOARD_TICKS);
        script.then("check copying node id",
                () -> script.expect("copying a node id puts it on the clipboard", EditorQa.isOnTheClipboard(notable[0])));
        script.step("open shortcuts", EditorQa::openShortcuts, EditorQa::isShortcutsOpen, COMMAND_TICKS);
        show("editor_shortcuts", () -> { });
        script.step("close shortcuts", EditorQa::closeShortcuts, EditorQa::isOpen, COMMAND_TICKS);
        script.then("find a node with a condition", () -> {
            conditional.set(EditorQa.conditionalNode());
            script.expect("the tree has a node with a condition", conditional.get().isPresent());
        });
        show("editor_condition", () -> conditional.get().ifPresent(EditorQa::select));
        show("editor_menu", EditorQa::openMenuAtCenter);
        script.then("close the menu", EditorQa::closeMenus);
        show("editor_class_menu", EditorQa::openFirstClassMenu);
        script.then("close the class menu", EditorQa::closeMenus);
        show("editor_create_effect_form", () -> script.expect("creating a skill with an effect opens its form",
                EditorQa.createWithEffectOpensItsForm()));
        script.then("undo the created skill", EditorQa::undoAll);
        show("editor_attribute_picker", () -> {
            script.expect("the attribute picker opens", EditorQa.openAttributePicker());
            EditorQa.typeInPicker("cook");
        });
        script.then("close the attribute picker", EditorQa::closeMenus);
        script.then("undo the attribute skill", EditorQa::undoAll);
        show("editor_inline_name", () -> {
            EditorQa.select(notable[0]);
            EditorQa.startInlineNameEdit();
            script.expect("inline name edit is active", EditorQa.isEditingName());
        });
        script.then("cancel inline name edit", () -> {
            EditorQa.closeMenus();
            script.expect("inline name edit closed on Esc", !EditorQa.isEditingName());
        });
        show("editor_report_error", () -> EditorQa.breakTheFirstEffectAmount(conditional.get().orElseThrow()));
        script.then("check the local error", () -> script.expect("an amount of 5000 is refused before Apply", EditorQa.reportHasErrors()));
        show("editor_report_fix", () -> script.expect("the report offers a fix for the amount", EditorQa.fixFromReport()));
        script.then("check the fix", () -> script.expect("the fix clears the error", !EditorQa.reportHasErrors()));
        script.then("undo the broken amount", EditorQa::undoAll);
        show("editor_shapes_sizes", () -> EditorQa.applyShapesAndSizesPreview(notable[0]));
        script.then("undo shapes and sizes", EditorQa::undoAll);
        show("editor_curve", () -> EditorQa.applyCurvePreview(notable[0]));
        script.then("drag a curve handle and click away", () -> script.expect("the curve stays after clicking away", EditorQa.curveSurvivesClickingAway()));
        show("editor_curve_kept", () -> { });
        script.then("undo curve", EditorQa::undoAll);
        show("editor_hidden_link", () -> EditorQa.applyHiddenLinkPreview(notable[0]));
        script.then("undo hidden link", EditorQa::undoAll);
        show("editor_image_picker", () -> script.expect("adding an image opens the icon picker", EditorQa.openImagePicker(notable[0])));
        script.then("pick the image", () -> script.expect("the picked icon becomes an image", EditorQa.pickTheFirstImage()));
        script.then("undo the picked image", EditorQa::undoAll);
        script.then("require another skill", () -> EditorQa.requireAnotherSkill(notable[0]));
        show("editor_requirement", EditorQa::scrollThePanelToTheEnd);
        show("editor_requirement_renamed", () -> EditorQa.renameTheRequiredSkill(notable[0]));
        script.then("undo the requirement", EditorQa::undoAll);
        show("editor_images", () -> EditorQa.applyImagesPreview(notable[0]));
        script.then("check images preview", () -> script.expect("images preview shows image and text", EditorQa.imagesPreviewPresent()));
        script.then("undo images preview", EditorQa::undoAll);
        boolean[] boxOk = new boolean[1];
        show("editor_box_select", () -> boxOk[0] = EditorQa.boxSelectsThree());
        script.then("check box selection", () -> script.expect("box selection selects at least 3 nodes", boxOk[0]));
        script.then("check arrow nudge", () -> {
            EditorQa.select(notable[0]);
            script.expect("arrow key moves selection by 1", EditorQa.arrowsMoveSelection());
        });
        script.then("undo the arrow nudge", EditorQa::undoAll);
        show("editor_rename_then_describe", () -> EditorQa.renameThenClickTheDescription(notable[0]));
        script.then("type in the description", () -> script.expect("typing after a rename shows up in the description",
                EditorQa.typingReachesTheDescription(notable[0])));
        script.then("undo the rename", EditorQa::undoAll);
        show("editor_removed_effect", () -> script.expect("the effect has a remove button", EditorQa.removeTheOnlyEffectWithAClick()));
        script.then("press Enter after removing", () -> script.expect("Enter after removing an effect does nothing", EditorQa.enterIsHarmless()));
        script.then("undo the removed effect", EditorQa::undoAll);
        show("editor_wrong_size", () -> EditorQa.writeAWrongSize(notable[0]));
        script.then("check the wrong size", () -> script.expect("the skill with a wrong size is still on the map and reported",
                EditorQa.currentGraph().contains(notable[0]) && EditorQa.reportHasErrors()));
        script.then("undo the wrong size", EditorQa::undoAll);
        script.then("make a change to keep", () -> EditorQa.rename(notable[0], DRAFT_NAME));
        script.step("leave edit mode with changes", () -> command(CelestialSkillTree.MODID + " editor"),
                () -> !EditorQa.isEditing() && minecraft().screen == null, COMMAND_TICKS);
        script.step("ask for the editor again", () -> command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);
        script.step("open the draft", EditorQa::chooseFromCurrent, EditorQa::isOpen, WORLD_LOAD_TICKS);
        show("editor_draft_restored", () -> EditorQa.select(notable[0]));
        script.then("check the draft", () -> script.expect("the unapplied change is back", EditorQa.isNamed(notable[0], DRAFT_NAME)));
        show("editor_moved_preview", () -> moved[0] = EditorQa.dragInPreview(notable[0]));
        script.then("check the preview moved", () -> script.expect("the preview moves the node before Apply",
                EditorQa.previewShows(notable[0], moved[0])));
        int[] contents = new int[1];
        script.step("apply on a server that takes long", () -> contents[0] = EditorQa.sendToASilentServer(),
                () -> script.ticks() >= SLOW_SERVER_TICKS, 2 * SLOW_SERVER_TICKS);
        script.then("check the lock", () -> script.expect("the editor stays locked while a slow server applies",
                EditorQa.staysLockedAt(contents[0], notable[0])));
        script.then("the slow server refuses", () -> script.expect("the edits are still there after the answer",
                EditorQa.refusalKeepsTheEdits(contents[0])));
        script.step("apply the moved notable", EditorQa::apply,
                () -> EditorQa.treeShows(notable[0], moved[0]) && EditorQa.clean(), WORLD_LOAD_TICKS);
        script.then("check the editor is unlocked", () -> script.expect("the editor unlocks after the reload", !EditorQa.isWaitingForTheServer()));
        show("editor_after_apply", () -> EditorQa.select(notable[0]));
        script.then("check the moved notable", () -> script.expect("the notable stays where it was dropped after the reload",
                EditorQa.treeShows(notable[0], moved[0])));
        script.step("leave the editor and reset default tree", () -> {
            minecraft().setScreen(null);
            command(CelestialSkillTree.MODID + " editor");
            command(CelestialSkillTree.MODID + " tree reset confirm");
        }, () -> !GeneratedTree.defaultTreeExists() && !EditorQa.isOpen(), WORLD_LOAD_TICKS);
    }

    private void addColonistLearnSteps(String target) {
        addColonistLearnSteps(target, () -> target);
    }

    private void addColonistLearnSteps(String label, Supplier<String> target) {
        script.step("receive the points to reach " + label, () -> {
            route = routeTo(COLONIST_HUB, target.get());
            expectedCost = costOf(route);
            command("celestialskilltree player @s points add " + Math.max(0, expectedCost - state().availablePoints()));
        }, () -> state().availablePoints() >= expectedCost, COMMAND_TICKS);
        script.step("learn " + label, () -> confirm(route), this::learnedRoute, SERVER_ANSWER_TICKS);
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

    private static void onServerPlayer(Consumer<ServerPlayer> action) {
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
