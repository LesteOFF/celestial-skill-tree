package dev.lesteoff.celestialskilltree.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.EditorQa;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeRegion;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.compat.tetra.TetraCompat;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.SkillSign;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodTag;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.client.ForgeHooksClient;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

final class InWorldQa {
    private static final String WORLD = "celestialskilltree_qa";
    private static final long WORLD_SEED = 20261006L;
    private static final String SHOT_PREFIX = "celestialskilltree_qa_ingame_";
    private static final String SHOT_SUFFIX = "_1280x720.png";
    private static final String GUARDIAN = "celestialskilltree:guardian";
    private static final String HUB = GUARDIAN + "/hub";
    private static final String COLONIST = "celestialskilltree:colonist";
    private static final String COLONIST_HUB = COLONIST + "/hub";
    private static final String QUALITY_FOOD = "quality_food";
    private static final double TETRA_BONUS = 0.21;
    private static final List<String> TETRA_BONUSES = List.of("mining_speed", "tool_preservation", "light_weapon_damage",
            "heavy_weapon_damage", "projectile_damage", "crossbow_damage");
    private static final Map<String, TetraItem> TETRA_ITEMS = Map.of(
            "pickaxe", new TetraItem("modular_double{\"double/head_left\":\"double/basic_pickaxe_left\","
                    + "\"double/basic_pickaxe_left_material\":\"basic_pickaxe/iron\",\"double/head_right\":\"double/butt_right\","
                    + "\"double/butt_right_material\":\"butt/iron\",\"double/handle\":\"double/basic_handle\","
                    + "\"double/basic_handle_material\":\"basic_handle/stick\"}", List.of("mining_speed", "tool_preservation")),
            "heavy_blade", new TetraItem("modular_sword{\"sword/blade\":\"sword/heavy_blade\","
                    + "\"sword/heavy_blade_material\":\"heavy_blade/iron\",\"sword/hilt\":\"sword/basic_hilt\","
                    + "\"sword/basic_hilt_material\":\"basic_hilt/stick\"}", List.of("heavy_weapon_damage")),
            "bow", new TetraItem("modular_bow", List.of("projectile_damage")),
            "crossbow", new TetraItem("modular_crossbow", List.of("projectile_damage", "crossbow_damage")));
    private static final String BREAD_SEASONINGS = "[{id:\"smoked\",effect:\"minecraft:resistance\",duration_ticks:400,amplifier:0},"
            + "{id:\"spicy\",effect:\"minecraft:strength\",duration_ticks:400,amplifier:1}]";
    private static final int MASTERWORK = 3;
    private static final String SPICY = COLONIST + "/spicy";
    private static final String SLOW_SIMMER = COLONIST + "/slow_simmer";
    private static final String PRESERVES = COLONIST + "/preserves";
    private static final String SEASONING_DURATION_NAME = "attribute.name.celestialskilltree.seasoning_duration";
    private static final double STRONGER_DURATION_BONUS = 0.7;
    private static final int STRONGER_SPICY_TICKS = 680;
    private static final int RANK_UP_POINTS = 20;
    private static final List<String> STEW_INGREDIENTS = List.of("minecraft:bowl", "minecraft:brown_mushroom", "minecraft:red_mushroom",
            "minecraft:dandelion");
    private static final int CRAFTING_RESULT_SLOT = 0;
    private static final int FIRST_CRAFTING_SLOT = 1;
    private static final int FIRST_INVENTORY_SLOT = 9;
    private static final double COLONIST_SECTOR_ZOOM = 1.0;
    private static final double FULL_TREE_MARGIN = 0.92;
    private static final double COLONIST_TOOLTIP_ZOOM = 1.2;
    private static final int SLOT_CENTER = 8;
    private static final String GATEKEEPER = GUARDIAN + "/gatekeeper";
    private static final String GATEKEEPER_THEME = "data/celestialskilltree/skill_themes/guardian/plating.json";
    private static final String RECONCILE_PACK = "qa_reconcile";
    private static final String PACK_META = "{\"pack\":{\"pack_format\":48,\"description\":\"QA: Gatekeeper leaves the catalog\"}}";
    private static final String ROOT_NEEDS_RESET = "rejected: ROOT_NEEDS_RESET";
    private static final String ACCEPTED = "ok";
    private static final int WINDOW_WIDTH = 1280;
    private static final int WINDOW_HEIGHT = 720;
    private static final int WORLD_LOAD_TICKS = 2400;
    private static final int SERVER_ANSWER_TICKS = 400;
    private static final int COMMAND_TICKS = 200;
    private static final int SMALLER_TREE = 110;
    private static final int NEAR_THE_ASKED_SIZE = 20;
    private static final int FEWER_RINGS = 5;
    private static final String HIDDEN_SECTOR = "celestialskilltree:hidden";
    private static final int RELOAD_TICKS = 1200;
    private static final int SETTLE_TICKS = 10;
    private static final int SPARK_TICKS = 3;
    private static final int PAUSE_SAVE_TICKS = 60;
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
    private static final int FIRST_PURCHASE = 6;
    private static final int BULK_PURCHASE = 3;
    private static final int GREEDY_PURCHASE = 120;
    private static final int BURST_REQUESTS = 14;
    private static final int REPLAYED_REQUESTS = 2;
    private static final int GRANTED_POINTS = 10;
    private static final int MOST_EXPENSIVE_SKILL = 10;
    private static final int BULK_XP = 2000;
    private static final int DONATION = 120;
    private static final List<String> LIT_COMMUNITY = List.of("celestialskilltree:kindling 2000", "celestialskilltree:hearth 6000",
            "celestialskilltree:forge 8000");
    private static final String CLOSED_RIVAL = "celestialskilltree:hunt";
    private static final float SKY_PITCH = -70f;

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
    private final List<String> answers = new ArrayList<>();
    private Snapshot before;
    private List<String> route = List.of();
    private String target = "";
    private double healthAtJoin;
    private int expectedCost;
    private int expectedBought;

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

    private static boolean healthIs(double expected) {
        return Math.abs(maxHealth() - expected) < 1e-4;
    }

    private static void command(String command) {
        player().connection.sendCommand(command);
    }

    private static int orbs() {
        return player().getInventory().countItem(ModItems.ORB_OF_RECONFIGURATION.get());
    }

    private static boolean inDimension(ResourceKey<Level> dimension) {
        return minecraft().level != null && minecraft().level.dimension() == dimension;
    }

    private static SkyEvent skyEvent() {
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

    private void remember() {
        before = Snapshot.take();
    }

    private void expectUnchanged(String when) {
        PlayerSkillState state = state();
        script.expect("skills learned " + when, before.allocations(), state.allocations().size());
        script.expect("points available " + when, before.available(), state.availablePoints());
        script.expect("points purchased " + when, before.purchased(), state.purchasedPoints());
        script.expectNear("max health " + when, before.maxHealth(), maxHealth());
        script.expect("ledger holds " + when, state.ledgerHolds());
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

    private static String cheapestGuardianNotable() {
        Map<String, Integer> costs = new TreeMap<>();
        graph().nodes().values().stream().filter(node -> node.type() == NodeType.NOTABLE && node.sector().equals(GUARDIAN))
                .forEach(notable -> validRouteTo(notable.id()).ifPresent(found -> costs.put(notable.id(), costOf(found))));
        return costs.entrySet().stream().min(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElseThrow(() -> new IllegalStateException("no guardian notable can be reached"));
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
        QaCategory.ECONOMY.include(this::addEconomySteps);
        QaCategory.PROGRESSION.include(this::addProgressionSteps);
        QaCategory.SIGN.include(this::addBirthSignSteps);
        QaCategory.ECLIPSE.include(this::addEclipseSteps);
        QaCategory.COMMUNITY.include(this::addCommunitySteps);
        QaCategory.TABS.include(this::addTabSteps);
        QaCategory.SKY.include(this::addSkySteps);
        QaCategory.SHOWCASE.include(this::addShowcaseSteps);
        QaCategory.COLONIST.include(this::addColonistSteps);
        QaCategory.TETRA.include(this::addTetraSteps);
        QaCategory.LAYOUT.include(this::addLayoutSteps);
        QaCategory.EDITOR.include(this::addEditorSteps);
        script.pause("let the screenshots reach the disk", 2 * SETTLE_TICKS);
    }

    private void addEditorSteps() {
        String[] notable = new String[1];
        Vec2[] moved = new Vec2[1];
        AtomicReference<Optional<String>> conditional = new AtomicReference<>(Optional.empty());
        script.step("open start choice", () -> command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen, WORLD_LOAD_TICKS);
        show("editor_start_choice", () -> { });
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
        script.then("check copying node id",
                () -> script.expect("copying a node id puts it on the clipboard", EditorQa.copyIdMatches(notable[0])));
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
        script.then("undo curve", EditorQa::undoAll);
        show("editor_hidden_link", () -> EditorQa.applyHiddenLinkPreview(notable[0]));
        script.then("undo hidden link", EditorQa::undoAll);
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
        show("editor_moved_preview", () -> moved[0] = EditorQa.dragInPreview(notable[0]));
        script.then("check the preview moved", () -> script.expect("the preview moves the node before Apply",
                EditorQa.previewShows(notable[0], moved[0])));
        script.step("apply the moved notable", EditorQa::apply,
                () -> EditorQa.treeShows(notable[0], moved[0]) && EditorQa.clean(), WORLD_LOAD_TICKS);
        show("editor_after_apply", () -> EditorQa.select(notable[0]));
        script.then("check the moved notable", () -> script.expect("the notable stays where it was dropped after the reload",
                EditorQa.treeShows(notable[0], moved[0])));
        script.step("leave the editor and reset default tree", () -> {
            minecraft().setScreen(null);
            command(CelestialSkillTree.MODID + " editor");
            command(CelestialSkillTree.MODID + " tree reset confirm");
        }, () -> !GeneratedTree.defaultTreeExists() && !EditorQa.isOpen(), WORLD_LOAD_TICKS);
    }

    private void addColonistSteps() {
        script.then("check the colonist sector", () -> script.expect("the tree has a colonist sector",
                graph().nodes().values().stream().anyMatch(node -> node.sector().equals(COLONIST))));
        show("colonist_full_tree", () -> {
            TreeScreenQa.setup(screen(), List.of(), false, false);
            TreeScreenQa.show(screen(), fullTreeView());
            TreeScreenQa.hoverNothing(screen());
        });
        show("colonist_sector", () -> {
            TreeScreenQa.setup(screen(), List.of(), false, false);
            TreeScreenQa.show(screen(), colonistSectorView());
            TreeScreenQa.hoverNothing(screen());
        });
        show("colonist_seasoning_tooltip", () -> hoverColonistSkill("/spicy"));
        show("colonist_strong_seasoning_tooltip", () -> hoverColonistSkill("/slow_simmer"));
        show("colonist_trigger_tooltip", () -> hoverColonistSkill("/quickening"));
        List.of(SPICY, SLOW_SIMMER, PRESERVES, COLONIST + (qualityFood() ? "/lucky_cook" : "/steady_hand")).forEach(this::addColonistLearnSteps);
        show("colonist_build", () -> {
            TreeScreenQa.setup(screen(), List.of(), true, false);
            TreeScreenQa.zoom(screen(), 1.0, COLONIST_HUB);
        });
        script.then("check the cooking skill", () -> script.expect(qualityFood() ? "luck after Lucky Cook" : "cooking quality after Steady Hand",
                qualityFood() ? player().getAttributeValue(Attributes.LUCK) > 0.4 : player().getAttributeValue(ModAttributes.COOKING_QUALITY.get()) > 0.1));
        script.step("receive bread of every quality", () -> {
            minecraft().setScreen(null);
            for (int quality = 1; quality <= MASTERWORK; quality++) {
                command("give @s minecraft:bread" + cookedNbt(quality));
            }
        }, () -> cookedBread(MASTERWORK).isPresent() && cookedBread(1).isPresent(), COMMAND_TICKS);
        show("colonist_food_tooltip", () -> hoverCookedBread(2));
        script.then("check the bread tooltip", () -> {
            ItemStack bread = cookedBread(2).orElseThrow();
            List<Component> lines = bread.getTooltipLines(player(), TooltipFlag.NORMAL);
            script.note("bread tooltip text: " + lines.stream().map(Component::getString).toList());
            script.expect("the drawn food tooltip is part of the tooltip", ForgeHooksClient.gatherTooltipComponents(bread, lines,
                    bread.getTooltipImage(), 0, screenWidth(), screenHeight(), minecraft().font).stream()
                    .anyMatch(component -> component.getClass().getSimpleName().equals("ClientCookedFoodTooltip")));
            script.expect("the old star text line is gone", lines.stream().noneMatch(line -> line.getString().contains("★")));
        });
        show("colonist_food_details", () -> {
            ClientConfig.DETAILED_TOOLTIPS.set(true);
            hoverCookedBread(2);
        });
        script.then("go back to compact food tooltips", () -> ClientConfig.DETAILED_TOOLTIPS.set(false));
        show("colonist_food_masterwork", () -> hoverCookedBread(MASTERWORK));
        if (qualityFood()) {
            addQualityFoodBreadSteps();
        }
        script.then("check the masterwork name", () -> {
            String name = cookedBread(MASTERWORK).orElseThrow().getTooltipLines(player(),
                    TooltipFlag.NORMAL).get(0).getString();
            script.note("masterwork name: " + name);
            boolean masterworkName = name.contains(I18n.get("gui.celestialskilltree.food.tier.masterwork"));
            script.expect(qualityFood() ? "with Quality Food the dish keeps its plain name" : "a three-star dish carries the masterwork name",
                    masterworkName != qualityFood());
        });
        addStrongerSeasoningSteps();
    }

    private void addLayoutSteps() {
        showFullTree("layout_full_tree");
        show("layout_colonist", () -> {
            TreeScreenQa.setup(screen(), List.of(), false, false);
            TreeScreenQa.show(screen(), colonistSectorView());
            TreeScreenQa.hoverNothing(screen());
        });
        show("layout_gate_tooltip", () -> hoverColonistSkill(colonistFirstGate().substring(COLONIST.length())));
        show("layout_major_tooltip", () -> hoverColonistSkill(colonistMajorPath()));
        addColonistLearnSteps("the colonist's first gate", InWorldQa::colonistFirstGate);
        show("layout_gate_learned", () -> {
            TreeScreenQa.setup(screen(), List.of(), true, false);
            TreeScreenQa.zoom(screen(), 1.0, colonistFirstGate());
        });
        addSmallerTreeSteps();
    }

    private void showFullTree(String name) {
        show(name, () -> {
            TreeScreenQa.setup(screen(), List.of(), false, false);
            TreeScreenQa.show(screen(), fullTreeView());
            TreeScreenQa.hoverNothing(screen());
        });
    }

    private void addSmallerTreeSteps() {
        script.step("make the tree smaller", () -> command("celestialskilltree tree size " + SMALLER_TREE),
                () -> largestSector() <= SMALLER_TREE, COMMAND_TICKS);
        script.then("check the smaller tree", () -> script.expect("the largest sector stays near " + SMALLER_TREE + ": " + largestSector(),
                largestSector() >= SMALLER_TREE - NEAR_THE_ASKED_SIZE));
        showFullTree("layout_size_" + SMALLER_TREE);
        script.then("give it fewer orbits too", () -> command("celestialskilltree tree rings " + FEWER_RINGS));
        script.pause("let the tree with fewer orbits arrive", COMMAND_TICKS / 2);
        showFullTree("layout_size_" + SMALLER_TREE + "_rings_" + FEWER_RINGS);
        script.then("go back to the full tree", () -> {
            command("celestialskilltree tree size reset");
            command("celestialskilltree tree rings reset");
        });
        script.step("wait for the full tree", () -> { }, () -> largestSector() > SMALLER_TREE, COMMAND_TICKS);
        script.then("check the full tree is back", () -> script.note("full tree largest sector: " + largestSector()));
    }

    private static long largestSector() {
        return graph().nodes().values().stream().filter(node -> node.type() != NodeType.PORTAL)
                .collect(Collectors.groupingBy(SkillNodeDefinition::sector, Collectors.counting()))
                .entrySet().stream().filter(entry -> !entry.getKey().equals(HIDDEN_SECTOR)).mapToLong(Map.Entry::getValue).max().orElse(0);
    }

    private static String colonistFirstGate() {
        return graph().nodes().values().stream().filter(node -> node.sector().equals(COLONIST) && node.traits().amplifiesNeighbours())
                .min(Comparator.comparingDouble(node -> Math.hypot(node.position().x(), node.position().y()))).orElseThrow().id();
    }

    private static String colonistMajorPath() {
        return graph().nodes().values().stream().filter(node -> node.sector().equals(COLONIST) && node.type() == NodeType.MAJOR)
                .map(SkillNodeDefinition::id).sorted().findFirst().orElseThrow().substring(COLONIST.length());
    }

    private void addStrongerSeasoningSteps() {
        addRankUpSteps(SPICY, 2);
        addRankUpSteps(SLOW_SIMMER, 3);
        show("colonist_spicy_rank_two", () -> hoverColonistSkill("/spicy"));
        show("colonist_slow_simmer_rank_three", () -> hoverColonistSkill("/slow_simmer"));
        show("colonist_seasoning_duration_stats", () -> {
            TreeScreenQa.setup(screen(), List.of(), true, false);
            TreeScreenQa.zoom(screen(), 1.0, COLONIST_HUB);
        });
        script.then("check the seasoning duration in the stats panel", () -> {
            List<String> stats = TreeScreenQa.statsText(screen());
            script.note("stats: " + stats.stream().filter(line -> line.contains(I18n.get(SEASONING_DURATION_NAME))).toList());
            script.expect("the stats panel lists the seasoning duration", stats.stream().anyMatch(line -> line.contains(I18n.get(SEASONING_DURATION_NAME))));
            script.expectNear("seasoning duration from Slow Simmer 3 and Preserves", STRONGER_DURATION_BONUS,
                    player().getAttributeValue(ModAttributes.SEASONING_DURATION.get()));
        });
        script.step("prepare a real dish", () -> {
            minecraft().setScreen(null);
            command("attribute @s celestialskilltree:cooking_quality base set 1");
            command("attribute @s celestialskilltree:seasoning_slots base set 3");
            STEW_INGREDIENTS.forEach(ingredient -> command("give @s " + ingredient));
        }, () -> STEW_INGREDIENTS.stream().allMatch(ingredient -> menuSlotHolding(ingredient) >= 0), COMMAND_TICKS);
        script.step("cook the stew in the crafting grid", () -> {
            for (int ingredient = 0; ingredient < STEW_INGREDIENTS.size(); ingredient++) {
                click(menuSlotHolding(STEW_INGREDIENTS.get(ingredient)), ClickType.PICKUP);
                click(FIRST_CRAFTING_SLOT + ingredient, ClickType.PICKUP);
            }
            click(CRAFTING_RESULT_SLOT, ClickType.QUICK_MOVE);
        }, () -> cookedStew().isPresent(), COMMAND_TICKS);
        script.then("check the cooked stew", () -> {
            CookedFood.Seasoning spicy = CookedFoodTag.read(cookedStew().orElseThrow()).orElseThrow().seasonings().stream()
                    .filter(seasoning -> seasoning.id().equals("spicy")).findFirst().orElseThrow();
            script.note("stew seasonings: " + CookedFoodTag.read(cookedStew().orElseThrow()));
            script.expect("Spicy at rank 2 cooks Strength II", 1, spicy.amplifier());
            script.expect("Slow Simmer and Preserves stretch Strength II from 20s to 34s", STRONGER_SPICY_TICKS, spicy.durationTicks());
        });
        show("colonist_stew_tooltip", () -> {
            ClientConfig.DETAILED_TOOLTIPS.set(true);
            hoverSlot(stack -> stack.is(Items.SUSPICIOUS_STEW));
        });
        script.step("eat the stew", () -> {
            ClientConfig.DETAILED_TOOLTIPS.set(false);
            minecraft().setScreen(null);
            player().getInventory().selected = player().getInventory().findSlotMatchingItem(cookedStew().orElseThrow());
            minecraft().options.keyUse.setDown(true);
        }, () -> player().hasEffect(MobEffects.DAMAGE_BOOST), SERVER_ANSWER_TICKS);
        script.then("check the strength from the stew", () -> {
            minecraft().options.keyUse.setDown(false);
            MobEffectInstance strength = player().getEffect(MobEffects.DAMAGE_BOOST);
            script.note("strength after eating: " + strength);
            script.expect("the stew gives Strength II", 1, strength.getAmplifier());
            script.expect("the stew's Strength lasts past 34s", strength.getDuration() > STRONGER_SPICY_TICKS - SERVER_ANSWER_TICKS);
        });
        show("colonist_stew_eaten", () -> minecraft().setScreen(new InventoryScreen(player())));
    }

    private void addRankUpSteps(String target, int rank) {
        script.step("receive the points to rank up " + target, () -> command("celestialskilltree player @s points add " + RANK_UP_POINTS),
                () -> state().availablePoints() >= RANK_UP_POINTS, COMMAND_TICKS);
        script.step("rank " + target + " up to " + rank, () -> confirm(List.of(target)), () -> {
            if (state().rank(target) >= rank) {
                return true;
            }
            if (!ClientSkillState.requestInFlight() && script.ticks() % RETRY_TICKS == 0) {
                confirm(List.of(target));
            }
            return false;
        }, SERVER_ANSWER_TICKS);
    }

    private static void click(int slot, ClickType type) {
        minecraft().gameMode.handleInventoryMouseClick(player().inventoryMenu.containerId, slot, 0, type, player());
    }

    private static int menuSlotHolding(String item) {
        List<Slot> slots = player().inventoryMenu.slots;
        for (int slot = FIRST_INVENTORY_SLOT; slot < slots.size(); slot++) {
            if (BuiltInRegistries.ITEM.getKey(slots.get(slot).getItem().getItem()).toString().equals(item)) {
                return slot;
            }
        }
        return -1;
    }

    private static Optional<ItemStack> cookedStew() {
        return player().getInventory().items.stream().filter(stack -> stack.is(Items.SUSPICIOUS_STEW) && CookedFoodTag.read(stack).isPresent())
                .findFirst();
    }

    private void addQualityFoodBreadSteps() {
        script.step("receive gold Quality Food bread with seasonings", () -> {
            minecraft().setScreen(null);
            command("give @s minecraft:bread{quality_food:{type:\"quality_food:gold\",level:2},\"" + CookedFoodTag.KEY + "\":{quality:0,seasonings:"
                    + BREAD_SEASONINGS + "}}");
        }, () -> cookedBread(0).isPresent(), COMMAND_TICKS);
        show("colonist_food_quality_food", () -> hoverCookedBread(0));
        script.then("check the Quality Food bread", () -> {
            ItemStack bread = cookedBread(0).orElseThrow();
            List<Component> lines = bread.getTooltipLines(player(), TooltipFlag.NORMAL);
            script.note("Quality Food bread tooltip text: " + lines.stream().map(Component::getString).toList());
            ItemStack plainGold = bread.copy();
            plainGold.removeTagKey(CookedFoodTag.KEY);
            List<Component> plainLines = plainGold.getTooltipLines(player(), TooltipFlag.NORMAL);
            script.note("same bread without seasonings: " + plainLines.stream().map(Component::getString).toList());
            script.expect("seasonings hide no Quality Food text line", lines.size() >= plainLines.size());
            List<String> plainParts = ForgeHooksClient.gatherTooltipComponents(plainGold, plainLines, plainGold.getTooltipImage(), 0, screenWidth(),
                    screenHeight(), minecraft().font).stream().map(component -> component.getClass().getSimpleName()).toList();
            List<String> seasonedParts = ForgeHooksClient.gatherTooltipComponents(bread, lines, bread.getTooltipImage(), 0, screenWidth(),
                    screenHeight(), minecraft().font).stream().map(component -> component.getClass().getSimpleName()).toList();
            script.note("tooltip parts without seasonings: " + plainParts + " / with seasonings: " + seasonedParts);
            script.expect("seasonings hide no Quality Food tooltip part", seasonedParts.size() == plainParts.size() + 1);
            script.expect("the drawn seasoning tooltip is still there", ForgeHooksClient.gatherTooltipComponents(bread, lines, bread.getTooltipImage(), 0,
                    screenWidth(), screenHeight(), minecraft().font).stream()
                    .anyMatch(component -> component.getClass().getSimpleName().equals("ClientCookedFoodTooltip")));
        });
    }

    private void addTetraSteps() {
        if (!ModList.get().isLoaded(TetraCompat.MOD_ID)) {
            return;
        }
        script.then("raise the bonuses shown on tools and weapons", () -> TETRA_BONUSES.forEach(
                name -> command("attribute @s celestialskilltree:" + name + " base set " + TETRA_BONUS)));
        TETRA_ITEMS.forEach((name, expected) -> addTetraTooltipSteps(name, expected.item(), expected.bonuses()));
    }

    private void addTetraTooltipSteps(String name, String item, List<String> bonuses) {
        script.step("receive the Tetra " + name, () -> {
            minecraft().setScreen(null);
            command("clear @s");
            command("give @s tetra:" + item);
        }, () -> player().getInventory().items.stream().anyMatch(stack -> isTetraItem(stack, item)), COMMAND_TICKS);
        show("tetra_" + name, () -> hoverSlot(stack -> isTetraItem(stack, item)));
        script.then("check the Tetra " + name + " tooltip", () -> {
            ItemStack held = player().getInventory().items.stream().filter(stack -> isTetraItem(stack, item)).findFirst().orElseThrow();
            List<String> lines = held.getTooltipLines(player(), TooltipFlag.NORMAL).stream().map(Component::getString).toList();
            script.note(name + " tooltip text: " + lines);
            for (String bonus : TETRA_BONUSES) {
                String title = I18n.get("attribute.name.celestialskilltree." + bonus);
                script.expect(name + " shows " + bonus, bonuses.contains(bonus),
                        lines.stream().anyMatch(line -> line.startsWith("Skill tree") && line.endsWith(title)));
            }
        });
    }

    private static boolean isTetraItem(ItemStack stack, String item) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("tetra:" + item.split("\\{")[0]);
    }

    private static boolean qualityFood() {
        return ModList.get().isLoaded(QUALITY_FOOD);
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

    private static TreeScreenQa.View fullTreeView() {
        List<SkillNodeDefinition> visible = graph().nodes().values().stream().filter(node -> node.traits().hiddenUntil().isEmpty()).toList();
        double minX = visible.stream().mapToDouble(node -> node.position().x()).min().orElseThrow();
        double maxX = visible.stream().mapToDouble(node -> node.position().x()).max().orElseThrow();
        double minY = visible.stream().mapToDouble(node -> node.position().y()).min().orElseThrow();
        double maxY = visible.stream().mapToDouble(node -> node.position().y()).max().orElseThrow();
        double zoom = FULL_TREE_MARGIN * Math.min(screen().width / (maxX - minX), screen().height / (maxY - minY));
        return new TreeScreenQa.View(zoom, (minX + maxX) / 2, (minY + maxY) / 2);
    }

    private static TreeScreenQa.View colonistSectorView() {
        List<SkillNodeDefinition> nodes = graph().nodes().values().stream().filter(node -> node.sector().equals(COLONIST)).toList();
        double x = nodes.stream().mapToDouble(node -> node.position().x()).average().orElseThrow();
        double y = nodes.stream().mapToDouble(node -> node.position().y()).average().orElseThrow();
        return new TreeScreenQa.View(COLONIST_SECTOR_ZOOM, x, y);
    }

    private static void hoverColonistSkill(String path) {
        TreeScreenQa.setup(screen(), List.of(), false, false);
        TreeScreenQa.zoom(screen(), COLONIST_TOOLTIP_ZOOM, COLONIST_HUB);
        TreeScreenQa.hover(screen(), COLONIST + path);
    }

    private static Optional<ItemStack> cookedBread(int quality) {
        return player().getInventory().items.stream().filter(stack -> hasCookedQuality(stack, quality)).findFirst();
    }

    private static boolean hasCookedQuality(ItemStack stack, int quality) {
        return CookedFoodTag.read(stack).filter(cooked -> cooked.quality() == quality).isPresent();
    }

    private static String cookedNbt(int quality) {
        return "{\"" + CookedFoodTag.KEY + "\":{quality:" + quality + ",seasonings:" + BREAD_SEASONINGS + "}}";
    }

    private static int screenWidth() {
        return minecraft().getWindow().getGuiScaledWidth();
    }

    private static int screenHeight() {
        return minecraft().getWindow().getGuiScaledHeight();
    }

    private static void hoverCookedBread(int quality) {
        hoverSlot(stack -> hasCookedQuality(stack, quality));
    }

    private static void hoverSlot(Predicate<ItemStack> wanted) {
        InventoryScreen inventory = new InventoryScreen(player());
        minecraft().setScreen(inventory);
        Slot slot = inventory.getMenu().slots.stream().filter(candidate -> wanted.test(candidate.getItem())).findFirst().orElseThrow();
        double scale = minecraft().getWindow().getGuiScale();
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, minecraft().mouseHandler,
                (inventory.getGuiLeft() + slot.x + SLOT_CENTER) * scale, "xpos");
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, minecraft().mouseHandler,
                (inventory.getGuiTop() + slot.y + SLOT_CENTER) * scale, "ypos");
    }

    private void addEconomySteps() {
        script.step("grant 30 levels", () -> command("xp add @s 30 levels"), () -> player().experienceLevel >= 30, COMMAND_TICKS);
        addPurchaseSteps();
        addRequestBurstSteps();
        addBulkPurchaseSteps();
    }

    private void addProgressionSteps() {
        addAllocationSteps();
        addDeathSteps();
        addDimensionSteps();
        addWorldRestartSteps();
        addReconcileSteps();
        addResetSteps();
        addRefundSteps();
        addPendingStatsSteps();
    }

    private void addPurchaseSteps() {
        script.step("buy " + FIRST_PURCHASE + " points one at a time", this::remember, () -> {
            if (state().purchasedPoints() >= before.purchased() + FIRST_PURCHASE) {
                return true;
            }
            if (!ClientSkillState.requestInFlight()) {
                TreeScreenQa.buy(screen());
            }
            return false;
        }, 600);
        script.then("check the purchases", () -> {
            long cost = ClientSkillState.curve().totalCost(before.purchased(), FIRST_PURCHASE);
            script.expect("points purchased", before.purchased() + FIRST_PURCHASE, state().purchasedPoints());
            script.expect("points available", before.available() + FIRST_PURCHASE, state().availablePoints());
            script.expect("XP left after paying " + cost, before.xp() - cost, ClientSkillState.xpBalance());
            script.expect("price of the next point", ClientSkillState.curve().cost(state().purchasedPoints()),
                    ClientSkillState.economy().nextPointCost());
        });
    }

    private void addAllocationSteps() {
        script.step("receive the points the route still needs", () -> {
            route = routeTo(GATEKEEPER);
            expectedCost = costOf(route);
            command("celestialskilltree player @s points add " + Math.max(0, expectedCost - state().availablePoints()));
        }, () -> state().availablePoints() >= expectedCost, COMMAND_TICKS);
        script.step("select the route without confirming", () -> {
            remember();
            TreeScreenQa.setup(screen(), route, false, false);
        }, () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("cancel the selection", () -> {
            script.note("selection before cancelling: " + TreeScreenQa.pending(screen()));
            TreeScreenQa.setup(screen(), List.of(), false, false);
            expectUnchanged("after cancelling a selection");
        });
        script.step("confirm the route to Gatekeeper", () -> {
            remember();
            confirm(route);
            script.note("confirm sent for " + route);
        }, () -> state().isAllocated(GATEKEEPER) && maxHealth() > before.maxHealth(), SERVER_ANSWER_TICKS);
        script.pause("let the confirm sparks travel", SPARK_TICKS);
        script.then("capture confirm_sparks", () -> capture("confirm_sparks"));
        script.then("check the build", () -> {
            script.note("max health " + before.maxHealth() + " -> " + maxHealth());
            script.expect("skills learned", before.allocations() + route.size(), state().allocations().size());
            script.expect("points available after paying " + expectedCost, before.available() - expectedCost, state().availablePoints());
            script.expect("the hub is the starting root", HUB, state().startingRoot().orElse(""));
            script.expect("ledger holds after confirming", state().ledgerHolds());
        });
        show("stats_panel", () -> {
            TreeScreenQa.setup(screen(), List.of(), true, false);
            TreeScreenQa.zoom(screen(), 1.0, "guardian/hub");
        });
    }

    private void addDeathSteps() {
        script.step("die", () -> {
            remember();
            minecraft().setScreen(null);
            command("kill @s");
        }, () -> player().isDeadOrDying(), COMMAND_TICKS);
        script.step("respawn", () -> player().respawn(), () -> player().isAlive() && player().getHealth() > 0, SERVER_ANSWER_TICKS);
        script.waitFor("effects return after the respawn", () -> healthIs(before.maxHealth()), COMMAND_TICKS);
        script.then("check the build after death", () -> expectUnchanged("after death and respawn"));
    }

    private void addDimensionSteps() {
        script.step("travel to the Nether", () -> {
            remember();
            command("execute in minecraft:the_nether run tp @s 0 120 0");
        }, () -> inDimension(Level.NETHER) && healthIs(before.maxHealth()), SERVER_ANSWER_TICKS);
        script.then("check the build in the Nether", () -> expectUnchanged("in the Nether"));
        script.step("return to the Overworld", () -> command("execute in minecraft:overworld run tp @s 0 -59 0"),
                () -> inDimension(Level.OVERWORLD) && healthIs(before.maxHealth()), SERVER_ANSWER_TICKS);
    }

    private void addRequestBurstSteps() {
        script.step("grant XP for the request burst", () -> command("xp add @s 1000 points"),
                () -> ClientSkillState.xpBalance() >= ClientSkillState.economy().nextPointCost(), COMMAND_TICKS);
        script.step("send " + BURST_REQUESTS + " buy requests in one tick", () -> {
            minecraft().setScreen(null);
            remember();
            answers.clear();
            ClientSkillState.setListeners(result -> answers.add(result.ok() ? ACCEPTED : result.messageKey()), () -> { });
            long revision = state().stateRevision();
            UUID replayed = UUID.randomUUID();
            for (int request = 0; request < BURST_REQUESTS; request++) {
                UUID id = request < REPLAYED_REQUESTS ? replayed : UUID.randomUUID();
                NetworkSetup.sendToServer(new Payloads.BuyPoint(id, revision, 1));
            }
        }, () -> answers.size() >= BURST_REQUESTS, SERVER_ANSWER_TICKS);
        script.then("check the burst", () -> {
            ClientSkillState.clearListeners();
            Map<String, Integer> counts = new TreeMap<>();
            answers.forEach(answer -> counts.merge(answer, 1, Integer::sum));
            script.note("answers to the burst: " + counts);
            script.expect("requests accepted out of " + BURST_REQUESTS, 1, counts.getOrDefault(ACCEPTED, 0).intValue());
            script.expect("points purchased by the burst", before.purchased() + 1, state().purchasedPoints());
            script.expect("ledger holds after the burst", state().ledgerHolds());
        });
    }

    private void addWorldRestartSteps() {
        script.step("pause like the vanilla menu does before quitting", () -> {
            minecraft().setScreen(null);
            minecraft().pauseGame(false);
        }, () -> minecraft().isPaused() && script.ticks() >= PAUSE_SAVE_TICKS, 4 * PAUSE_SAVE_TICKS);
        script.step("save and quit the world", () -> {
            remember();
            minecraft().level.disconnect();
            minecraft().clearLevel(new GenericDirtMessageScreen(Component.literal("Saving world")));
        }, () -> minecraft().level == null && minecraft().getSingleplayerServer() == null, RELOAD_TICKS);
        script.step("open the world again", () -> {
            ClientSkillState.reset();
            minecraft().createWorldOpenFlows().loadLevel(new TitleScreen(), WORLD);
        }, () -> joined() && healthIs(before.maxHealth()), WORLD_LOAD_TICKS);
        script.then("check the build after the restart", () -> expectUnchanged("after saving, quitting and reopening the world"));
    }

    private void addReconcileSteps() {
        script.step("remove Gatekeeper from the catalog and reload", () -> {
            remember();
            expectedCost = state().allocations().get(GATEKEEPER).paidCost();
            writeCatalogWithoutGatekeeper();
            command("reload");
        }, () -> ClientSkillState.ready() && ClientSkillState.graphRevision() > before.graphRevision()
                && !state().isAllocated(GATEKEEPER) && maxHealth() < before.maxHealth(), RELOAD_TICKS);
        script.then("check the reconciliation", () -> {
            PlayerSkillState state = state();
            script.note("after the reload: skills " + before.allocations() + " -> " + state.allocations().size() + ", available "
                    + before.available() + " -> " + state.availablePoints() + ", max health " + before.maxHealth() + " -> " + maxHealth());
            script.expect("Gatekeeper left the tree", !graph().contains(GATEKEEPER));
            script.expect("its recorded price of " + expectedCost + " came back", state.availablePoints() >= before.available() + expectedCost);
            script.expect("no point was created or lost", before.available() + before.spent(),
                    state.availablePoints() + state.activeSpentPoints());
            script.expect("points purchased after the reload", before.purchased(), state.purchasedPoints());
            script.expect("ledger holds after the reload", state.ledgerHolds());
        });
    }

    private static void writeCatalogWithoutGatekeeper() {
        Path pack = minecraft().getSingleplayerServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve(RECONCILE_PACK);
        Path theme = pack.resolve(GATEKEEPER_THEME);
        try (InputStream bundled = InWorldQa.class.getResourceAsStream("/" + GATEKEEPER_THEME)) {
            if (bundled == null) {
                throw new IllegalStateException("the mod no longer ships " + GATEKEEPER_THEME);
            }
            JsonObject json = JsonParser.parseString(new String(bundled.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            json.getAsJsonArray("notables").asList().removeIf(notable -> GATEKEEPER.endsWith("/" + notable.getAsJsonObject().get("id").getAsString()));
            Files.createDirectories(theme.getParent());
            Files.writeString(pack.resolve("pack.mcmeta"), PACK_META);
            Files.writeString(theme, json.toString());
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }

    private void addResetSteps() {
        script.step("receive an Orb of Reconfiguration", () -> command("give @s celestialskilltree:orb_of_reconfiguration 1"),
                () -> orbs() == 1, COMMAND_TICKS);
        script.step("reset the build with the orb", () -> {
            remember();
            screen().openResetPanel();
            TreeScreenQa.reset(screen());
        }, () -> state().allocations().isEmpty(), SERVER_ANSWER_TICKS);
        script.waitFor("the orb is consumed and the effects leave", () -> orbs() == 0 && healthIs(healthAtJoin), COMMAND_TICKS);
        script.then("check the reset", () -> {
            PlayerSkillState state = state();
            script.expect("points available after the reset", before.available() + before.spent(), state.availablePoints());
            script.expect("points purchased after the reset", before.purchased(), state.purchasedPoints());
            script.expect("the price curve does not restart", ClientSkillState.curve().cost(before.purchased()),
                    ClientSkillState.economy().nextPointCost());
            script.expect("a new starting hub may be chosen", state.startingRoot().isEmpty());
            script.expect("ledger holds after the reset", state.ledgerHolds());
        });
    }

    private void addRefundSteps() {
        script.step("receive points from an operator", () -> {
            remember();
            command("celestialskilltree player @s points add " + GRANTED_POINTS);
        }, () -> state().availablePoints() == before.available() + GRANTED_POINTS, COMMAND_TICKS);
        script.step("learn the cheapest guardian notable", () -> {
            remember();
            route = routeTo(cheapestGuardianNotable());
            expectedCost = costOf(route);
            confirm(route);
            script.note("confirm sent for " + route);
        }, this::learnedRoute, SERVER_ANSWER_TICKS);
        script.then("check the new build", () -> script.expect("points available after paying " + expectedCost,
                before.available() - expectedCost, state().availablePoints()));
        script.step("refund the newest skill", () -> {
            remember();
            List<Allocation> learned = state().orderedAllocations();
            target = learned.get(learned.size() - 1).nodeId();
            expectedCost = state().allocations().get(target).paidCost();
            script.note("refund preview for " + target + ": " + TreeScreenQa.refundPreview(target));
            TreeScreenQa.refund(screen(), target);
            TreeScreenQa.confirmRefund(screen());
        }, () -> !state().isAllocated(target), SERVER_ANSWER_TICKS);
        script.then("check the single refund", () -> {
            PlayerSkillState state = state();
            script.expect("skills learned after one refund", before.allocations() - 1, state.allocations().size());
            script.expect("points available after refunding " + expectedCost, before.available() + expectedCost, state.availablePoints());
            script.expect("points purchased after one refund", before.purchased(), state.purchasedPoints());
            script.expect("its bonus is gone", maxHealth() <= before.maxHealth());
            script.expect("ledger holds after one refund", state.ledgerHolds());
        });
        script.step("refund the skill next to the hub", () -> {
            remember();
            target = state().orderedAllocations().get(1).nodeId();
            script.note("refund preview for " + target + ": " + TreeScreenQa.refundPreview(target));
            TreeScreenQa.refund(screen(), target);
            TreeScreenQa.confirmRefund(screen());
        }, () -> state().allocations().size() == 1, SERVER_ANSWER_TICKS);
        script.then("check the chained refund", () -> {
            PlayerSkillState state = state();
            script.expect("points available after the whole branch came back", before.available() + before.spent(), state.availablePoints());
            script.expect("only the free hub is left", HUB, state.startingRoot().orElse(""));
            script.expect("the starting hub cannot be refunded alone", ROOT_NEEDS_RESET, TreeScreenQa.refundPreview(HUB));
            script.expect("ledger holds after the chained refund", state.ledgerHolds());
        });
    }

    private void addBulkPurchaseSteps() {
        script.step("empty the experience levels", () -> command("xp set @s 0 levels"), () -> player().experienceLevel == 0, COMMAND_TICKS);
        script.step("empty the experience bar", () -> command("xp set @s 0 points"), () -> ClientSkillState.xpBalance() == 0, COMMAND_TICKS);
        script.step("receive " + BULK_XP + " XP", () -> command("xp add @s " + BULK_XP + " points"),
                () -> ClientSkillState.xpBalance() == BULK_XP, COMMAND_TICKS);
        script.step("buy " + BULK_PURCHASE + " points in one request", () -> {
            remember();
            TreeScreenQa.buyMany(screen(), BULK_PURCHASE);
        }, () -> state().purchasedPoints() == before.purchased() + BULK_PURCHASE && !ClientSkillState.requestInFlight(), SERVER_ANSWER_TICKS);
        script.then("check the bulk purchase", () -> {
            long cost = ClientSkillState.curve().totalCost(before.purchased(), BULK_PURCHASE);
            script.expect("XP left after paying " + cost + " at once", before.xp() - cost, ClientSkillState.xpBalance());
            script.expect("ledger holds after the bulk purchase", state().ledgerHolds());
        });
        script.step("ask for " + GREEDY_PURCHASE + " points with too little XP", () -> {
            remember();
            expectedBought = ClientSkillState.curve().affordableCount(before.purchased(), before.xp(), GREEDY_PURCHASE);
            TreeScreenQa.buyMany(screen(), GREEDY_PURCHASE);
        }, () -> state().purchasedPoints() == before.purchased() + expectedBought && !ClientSkillState.requestInFlight(), SERVER_ANSWER_TICKS);
        script.then("check the partial purchase", () -> {
            long cost = ClientSkillState.curve().totalCost(before.purchased(), expectedBought);
            script.note("the balance of " + before.xp() + " XP affords " + expectedBought + " point(s)");
            script.expect("XP left after buying what the balance allows", before.xp() - cost, ClientSkillState.xpBalance());
            script.expect("the next point is out of reach", ClientSkillState.xpBalance() < ClientSkillState.economy().nextPointCost());
            script.expect("ledger holds after the partial purchase", state().ledgerHolds());
        });
    }

    private void addPendingStatsSteps() {
        show("stats_pending", () -> {
            TreeScreenQa.setup(screen(), routeTo(cheapestGuardianNotable()), false, false);
            TreeScreenQa.showStats(screen());
            TreeScreenQa.zoom(screen(), 0.6, "guardian/hub");
        });
        script.then("check the stats preview", () -> {
            List<String> previews = TreeScreenQa.statsText(screen()).stream().filter(line -> line.contains("→")).map(String::trim).toList();
            script.note("selection " + TreeScreenQa.pending(screen()) + " previews " + previews);
            script.expect("the stats panel previews the selected route", !previews.isEmpty());
            TreeScreenQa.setup(screen(), List.of(), false, false);
        });
    }

    private void addBirthSignSteps() {
        script.then("find the birth sign in the stats panel", () -> {
            String signName = state().sign().map(signId -> I18n.get(SkillSign.nameKey(signId))).orElse("no sign");
            script.expect("the stats panel names the birth sign " + signName,
                    TreeScreenQa.statsText(screen()).stream().anyMatch(line -> line.contains(signName)));
            script.expect("signs known to the client", !ClientSkillState.worldRules().signIds().isEmpty());
        });
        show("birth_chart", () -> TreeScreenQa.openSign(screen()));
    }

    private void addEclipseSteps() {
        script.step("start an eclipse", () -> {
            remember();
            command("celestialskilltree world eclipse");
        }, () -> skyEvent() == SkyEvent.ECLIPSE, COMMAND_TICKS);
        show("eclipse_reset", () -> {
            script.expect("no orb is asked for during an eclipse", !ClientSkillState.economy().orbRequired());
            TreeScreenQa.setup(screen(), List.of(), false, true);
        });
        script.step("stop the eclipse", () -> {
            TreeScreenQa.setup(screen(), List.of(), false, false);
            command("celestialskilltree world stop");
        }, () -> skyEvent() == SkyEvent.NONE, COMMAND_TICKS);
        script.then("check the orb rule", () -> script.expect("the orb rule returns after the eclipse", before.orbRequired(),
                ClientSkillState.economy().orbRequired()));
    }

    private void addCommunitySteps() {
        script.step("receive XP to donate", () -> command("xp add @s " + 2 * DONATION + " points"),
                () -> ClientSkillState.xpBalance() >= DONATION, COMMAND_TICKS);
        script.step("donate to the shared constellation", () -> {
            remember();
            TreeScreenQa.donate(TreeScreenQa.openCommunity(screen()), DONATION);
        }, () -> ClientSkillState.worldRules().community().donated() > before.communityXp() && !ClientSkillState.requestInFlight(),
                SERVER_ANSWER_TICKS);
        script.then("check the donation", () -> {
            long given = ClientSkillState.worldRules().community().donated() - before.communityXp();
            script.expect("XP left after donating", before.xp() - given, ClientSkillState.xpBalance());
            script.expect("community stars known to the client", !ClientSkillState.worldRules().communityTiers().isEmpty());
            script.expect("the donor is ranked among the patrons", ClientSkillState.worldRules().community().ownRank() > 0);
        });
        script.pause("let the community panel draw", SETTLE_TICKS);
        script.then("capture community", () -> capture("community"));
        script.step("light the trunk and the forge", () -> LIT_COMMUNITY.forEach(star -> command("celestialskilltree world community set " + star)),
                () -> ClientSkillState.worldRules().community().status(CLOSED_RIVAL) == CommunityProgress.StarStatus.EXCLUDED, COMMAND_TICKS);
        script.step("let the lit tiers draw without toasts", () -> minecraft().getToasts().clear(),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("capture community_lit", () -> capture("community_lit"));
        script.step("fold the community panels", TreeScreenQa::toggleCommunityPanels, TreeScreenQa::communityPanelsClosed, SETTLE_TICKS);
        script.pause("let the folded panels draw", SETTLE_TICKS);
        script.then("capture community_collapsed", () -> capture("community_collapsed"));
        script.step("unfold the community panels", TreeScreenQa::toggleCommunityPanels, TreeScreenQa::communityPanelsOpen, SETTLE_TICKS);
        script.step("show every patron", () -> TreeScreenQa.openPatrons(minecraft().screen),
                () -> TreeScreenQa.patronsOpen(minecraft().screen), SETTLE_TICKS);
        script.pause("let the patrons list draw", SETTLE_TICKS);
        script.then("capture community_patrons", () -> capture("community_patrons"));
        script.step("close the patrons list with Esc", () -> TreeScreenQa.pressEscape(minecraft().screen),
                () -> minecraft().screen instanceof CommunityScreen && !TreeScreenQa.patronsOpen(minecraft().screen), SETTLE_TICKS);
        script.step("move the community panels right", () -> {
            ClientConfig.COMMUNITY_PANEL_SIDE.set(ClientConfig.PanelSide.RIGHT);
            TreeScreenQa.openCommunity(screen());
        }, () -> minecraft().screen instanceof CommunityScreen, SETTLE_TICKS);
        script.pause("let the right panels draw", SETTLE_TICKS);
        script.then("capture community_right", () -> capture("community_right"));
        script.step("shrink the community to gui scale 3", () -> {
            ClientConfig.COMMUNITY_PANEL_SIDE.set(ClientConfig.PanelSide.LEFT);
            resizeGui(3);
            TreeScreenQa.openCommunity(screen());
        }, () -> minecraft().screen instanceof CommunityScreen, SETTLE_TICKS);
        script.pause("let the small community draw", SETTLE_TICKS);
        script.then("capture community_gui3", () -> {
            capture("community_gui3");
            resizeGui(2);
        });
    }

    private void addTabSteps() {
        script.step("open the community by its tab", () -> TreeScreenQa.pressTab(screen(), "COMMUNITY"),
                () -> minecraft().screen instanceof CommunityScreen, SETTLE_TICKS);
        script.pause("let the community tab open", SETTLE_TICKS);
        script.then("check the community tab", () -> {
            script.expect("the community tab is selected on its screen", TreeScreenQa.tabSelected(minecraft().screen, "COMMUNITY"));
            capture("tabs_community");
        });
        script.step("return to the skill tree by its tab", () -> TreeScreenQa.pressTab(minecraft().screen, "CHART"),
                () -> minecraft().screen instanceof SkillTreeScreen, SETTLE_TICKS);
        script.pause("let the tabs draw", SETTLE_TICKS);
        script.then("check the skill tree tab", () -> {
            script.expect("the skill tree tab is selected", TreeScreenQa.tabSelected(screen(), "CHART"));
            script.expect("the hidden sky tab is offered only with hidden constellations",
                    ClientSkillState.graph().flatMap(TreeRegion::hidden).isPresent(), TreeScreenQa.tabAvailable(screen(), "HIDDEN"));
            capture("tabs");
        });
        script.step("close the community with Esc", () -> TreeScreenQa.pressEscape(TreeScreenQa.openCommunity(screen())),
                () -> minecraft().screen == null, SETTLE_TICKS);
        script.step("press Esc on the community with a pending selection", () -> {
            TreeScreenQa.setup(screen(), routeTo(cheapestGuardianNotable()), false, false);
            TreeScreenQa.pressEscape(TreeScreenQa.openCommunity(screen()));
        }, () -> TreeScreenQa.asksToDiscard(minecraft().screen), SETTLE_TICKS);
        script.pause("let the discard question draw", SETTLE_TICKS);
        script.then("capture tabs_esc_pending", () -> capture("tabs_esc_pending"));
        script.then("drop the pending selection", () -> TreeScreenQa.setup(screen(), List.of(), false, false));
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
