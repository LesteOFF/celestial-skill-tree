package dev.lesteoff.celestialskilltree.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.classes.ClassIds;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.classes.ClassRules;
import dev.lesteoff.celestialskilltree.client.screen.AscensionScreen;
import dev.lesteoff.celestialskilltree.client.screen.ClassScreen;
import dev.lesteoff.celestialskilltree.client.screen.CommunityScreen;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.network.ClassPayloads;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.SoulScreen;
import dev.lesteoff.celestialskilltree.client.summon.AriseQaChecks;
import dev.lesteoff.celestialskilltree.client.summon.AriseScene;
import dev.lesteoff.celestialskilltree.client.summon.BossCorpses;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import dev.lesteoff.celestialskilltree.client.summon.SummonReveal;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import dev.lesteoff.celestialskilltree.effects.summon.AriseStaging;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.effects.summon.AllyAbilities;
import dev.lesteoff.celestialskilltree.effects.summon.AnimationAbilities;
import dev.lesteoff.celestialskilltree.effects.summon.AllyOrders;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSyncs;
import dev.lesteoff.celestialskilltree.entity.SoulSigil;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.AllyMode;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.effects.summon.Extraction;
import dev.lesteoff.celestialskilltree.effects.summon.SoulRequests;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import java.util.stream.StreamSupport;
import dev.lesteoff.celestialskilltree.client.screen.TreeRegion;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillSign;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class InWorldQa {
    private static final String WORLD = "celestialskilltree_qa";
    private static final long WORLD_SEED = 20261006L;
    private static final String SHOT_PREFIX = "celestialskilltree_qa_ingame_";
    private static final String SHOT_SUFFIX = "_1280x720.png";
    private static final String GUARDIAN = "celestialskilltree:guardian";
    private static final String HUB = GUARDIAN + "/hub";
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
    private static final String SKELETON = "minecraft:skeleton";
    private static final String ZOMBIE = "minecraft:zombie";
    private static final int SUMMON_CAP = 3;
    private static final int CLASS_UNLOCK_ESSENCE = 10;
    private static final int CLASS_QA_POINTS = 5;
    private static final int RECOLOR = 0xC23A8A;
    private static final double ALLY_SEARCH_RADIUS = 16;
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);
    private static final Vec3 SKELETON_SPOT = STAGE.add(-1.5, 0, 4);
    private static final Vec3 ZOMBIE_SPOT = STAGE.add(1.5, 0, 4);
    private static final int STAGE_PITCH = 12;
    private static final float FACING_THE_CAMERA = 180f;
    private static final int DEATH_FALL_TICKS = 8;
    private static final int STAGE_SETTLE_TICKS = 3;
    private static final int STREAM_SHOT_TICKS = 4;
    private static final int FORM_SHOT_TICKS = 9;
    private static final int POP_SHOT_TICKS = 7;
    private static final String SOUL_MOB = System.getProperty("celestialskilltree.qa.mob", "cataclysm:ignis");
    private static final int SOUL_MOB_CAP = 12;
    private static final Vec3 SOUL_MOB_FAR = STAGE.add(0, 0, 8);
    private static final Vec3 SOUL_MOB_NEAR = STAGE.add(0, 0, 5);
    private static final int SOUL_MOB_PITCH = 0;
    private static final int SOUL_MOB_FORM_TICKS = 40;
    private static final String WITHER = "minecraft:wither";
    private static final Vec3 WITHER_SPOT = STAGE.add(0, 0, 9);
    private static final String WARDEN = "minecraft:warden";
    private static final String LOW_BOSS = "minecraft:spider";
    private static final String HIGH_BOSS = "minecraft:ghast";
    private static final Vec3 ARISE_NEAR_START = WITHER_SPOT.add(0, 0, -1.6);
    private static final BlockPos ARISE_BANK = BlockPos.containing(WITHER_SPOT.add(1, 0, -1));
    private static final int ARISE_BANK_PREVIEW_TICKS = 44;
    private static final int ARISE_RETRY_PREVIEW_TICKS = 14;
    private static final int CORPSE_SHOW_TICKS = 60;
    private static final int ARISE_START_TICKS = 40;
    private static final int ARISE_HOLD_TICKS = 30;
    private static final int ARISE_TICKS = AriseCinematics.SUCCESS_END_TICK + AriseCinematics.RESIST_TICKS
            + AriseCinematics.MAX_WALK_DELAY + 2 * ARISE_HOLD_TICKS;
    private static final int ALLY_INTRO_TICKS = 120;
    private static final int SPENT_RAISES = 16;
    private static final String DUMMY = "dummmmmmy:target_dummy";
    private static final String SHADOW_VS_BOSS = "shadow_vs_boss";
    private static final Vec3 DUMMY_SPOT = STAGE.add(0, 0, 6);
    private static final Vec3 ATTACKER_SPOT = STAGE.add(2.5, 0, 8);
    private static final int FIGHT_TICKS = 200;
    private static final int BOSS_FIGHT_TICKS = 300;
    private static final int RETARGET_TICKS = 10;
    private static final String SECOND_BOSS = "minecraft:warden";
    private static final Vec3 SECOND_BOSS_SPOT = STAGE.add(-2.5, 0, 8);
    private static final int ABILITY_CHARGE_TICKS = 15;
    private static final int ABILITY_BLAST_TICKS = 19;
    private static final int ABILITY_RECHARGE_TICKS = 50;
    private final DamageLedger ledger = new DamageLedger();
    private Supplier<PlayerSkin> originalAriseSkin;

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

    static void command(String command) {
        player().connection.sendCommand(command);
    }

    private static int orbs() {
        return player().getInventory().countItem(ModItems.ORB_OF_RECONFIGURATION.get());
    }

    private static boolean inDimension(ResourceKey<Level> dimension) {
        return minecraft().level != null && minecraft().level.dimension() == dimension;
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
        PlayerSkillState simulated = state().copy();
        List<String> nodes = new ArrayList<>();
        if (simulated.startingRoot().isEmpty()) {
            AllocationService.confirm(graph(), simulated, List.of(HUB));
            nodes.add(HUB);
        }
        return PathFinder.route(graph(), simulated, List.of(), targetId).filter(PathFinder.Route::valid).map(found -> {
            nodes.addAll(found.newNodes());
            return nodes;
        });
    }

    private static List<String> routeTo(String targetId) {
        return validRouteTo(targetId).orElseThrow(() -> new IllegalStateException("no valid route to " + targetId));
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
        QaCategory.ECONOMY.include(this::addEconomySteps);
        QaCategory.PROGRESSION.include(this::addProgressionSteps);
        QaCategory.SIGN.include(this::addBirthSignSteps);
        QaCategory.ECLIPSE.include(this::addEclipseSteps);
        QaCategory.COMMUNITY.include(this::addCommunitySteps);
        QaCategory.TABS.include(this::addTabSteps);
        QaCategory.SKY.include(this::addSkySteps);
        QaCategory.SHOWCASE.include(this::addShowcaseSteps);
        QaCategory.CLASSES.include(this::addClassSteps);
        QaCategory.SUMMONER.include(this::addSummonerSteps);
        QaCategory.SOULMOB.include(this::addSoulMobSteps);
        QaCategory.SOULFIGHT.include(this::addSoulFightSteps);
        QaCategory.ARISE.include(this::addAriseSteps);
        QaCategory.ARISE_FEATURES.includeWhenRequested(this::addAriseFeatureSteps);
        script.pause("let the screenshots reach the disk", 2 * SETTLE_TICKS);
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
                PacketDistributor.sendToServer(new Payloads.BuyPoint(id, revision, 1));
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
            minecraft().disconnect(new GenericMessageScreen(Component.literal("Saving world")));
        }, () -> minecraft().level == null && minecraft().getSingleplayerServer() == null, RELOAD_TICKS);
        script.step("open the world again", () -> {
            ClientSkillState.reset();
            minecraft().createWorldOpenFlows().openWorld(WORLD, () -> script.note("the world could not be opened again"));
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

    void addClassSteps() {
        script.step("stand at the stage without any class", () -> {
            prepareStage(STAGE_PITCH);
            onServerPlayer(player -> {
                player.setData(ModAttachments.CLASSES, new ClassProgress());
                ModAttachments.souls(player).learn(SKELETON);
                ModAttachments.souls(player).select(SKELETON);
                SoulSyncs.send(player);
                EffectEngine.refresh(player);
                ClassRequests.sendSync(player);
            });
        }, () -> ClientClassState.progress().unlocked().isEmpty() && minecraft().levelRenderer.hasRenderedAllSections()
                && script.ticks() >= SETTLE_TICKS, WORLD_LOAD_TICKS);
        script.then("nothing of the summoner shows before the class", () ->
                script.expect("the summoner HUD and keys stay hidden without the class", !ClientSetup.isSummoner(player())));
        script.then("capture classes_hud_locked", () -> capture("classes_hud_locked"));
        show("classes_ascension_locked", () -> minecraft().setScreen(new AscensionScreen(null)));
        script.step("earn the essence of the first milestone", () -> onServerPlayer(player -> {
            ModAttachments.classes(player).markMilestone(ServerConfig.milestones().getFirst().key());
            ModAttachments.classes(player).addEssence(CLASS_UNLOCK_ESSENCE);
            ClassRequests.sendSync(player);
        }), () -> ClientClassState.progress().essence() >= CLASS_UNLOCK_ESSENCE, SERVER_ANSWER_TICKS);
        show("classes_ascension_affordable", () -> minecraft().setScreen(new AscensionScreen(null)));
        script.step("unlock the summoner from the ascension screen",
                () -> PacketDistributor.sendToServer(new ClassPayloads.UnlockClass(ClassIds.SUMMONER)),
                () -> ClientClassState.progress().isActive(ClassIds.SUMMONER) && ClientSetup.isSummoner(player()), SERVER_ANSWER_TICKS);
        script.then("the summoner shows once the class is bought", () ->
                script.expect("the summoner is active after the purchase", ClientSetup.isSummoner(player())));
        show("classes_ascension_unlocked", () -> minecraft().setScreen(new AscensionScreen(null)));
        show("classes_tree", () -> minecraft().setScreen(new ClassScreen(null)));
        script.step("earn class points", () -> onServerPlayer(player -> {
            ModAttachments.classes(player).addPoints(ClassIds.SUMMONER, CLASS_QA_POINTS);
            ClassRequests.sendSync(player);
        }), () -> ClientClassState.progress().points(ClassIds.SUMMONER) >= CLASS_QA_POINTS, SERVER_ANSWER_TICKS);
        script.step("learn the first class skill next to the root", () -> ClientClassState.activeTree().ifPresent(tree ->
                        tree.graph().nodes().keySet().stream().filter(id -> ClassRules.canBuy(ClientClassState.progress(), tree, id)).limit(1)
                                .forEach(id -> PacketDistributor.sendToServer(new ClassPayloads.BuyClassNode(tree.id(), id)))),
                () -> !ClientClassState.progress().nodes(ClassIds.SUMMONER).isEmpty(), SERVER_ANSWER_TICKS);
        show("classes_tree_bought", () -> minecraft().setScreen(new ClassScreen(null)));
        script.then("leave the class screen", () -> minecraft().setScreen(null));
        stageShot("classes_hud_unlocked");
    }

    void addSummonerSteps() {
        script.step("stand at the stage and learn the skeleton soul", () -> {
            prepareStage(STAGE_PITCH);
            onServerPlayer(player -> {
                player.setData(ModAttachments.CLASSES, new ClassProgress(0, List.of(), List.of(ClassIds.SUMMONER),
                        List.of(ClassIds.SUMMONER), Map.of(), Map.of(), Map.of()));
                ClassRequests.sendSync(player);
                player.getAttribute(ModAttributes.SUMMON_CAP).setBaseValue(SUMMON_CAP);
                SoulBook book = ModAttachments.souls(player);
                book.learn(SKELETON);
                book.select(SKELETON);
                SoulSyncs.send(player);
            });
        }, () -> selected(SKELETON) && minecraft().levelRenderer.hasRenderedAllSections() && script.ticks() >= SETTLE_TICKS, WORLD_LOAD_TICKS);
        stageShot("summoner_empty");
        script.step("summon the skeleton ally seen from behind", () -> {
            minecraft().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServerPlayer(Allies::summon);
        }, () -> clientMob(Skeleton.class).isPresent(), SERVER_ANSWER_TICKS);
        timedShot("summoner_reveal_stream", STREAM_SHOT_TICKS);
        script.then("verify the summoning animation", () -> checkSoulAnimation("summon"));
        timedShot("summoner_reveal_form", FORM_SHOT_TICKS);
        timedShot("summoner_reveal_pop", POP_SHOT_TICKS);
        script.step("return to first person", () -> minecraft().options.setCameraType(CameraType.FIRST_PERSON),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.then("check the skeleton ally", () -> {
            Mob ally = clientMob(Skeleton.class).orElseThrow();
            script.expect("the skeleton ally holds a bow", ally.getMainHandItem().is(Items.BOW));
            script.expect("the client knows the skeleton's hologram tint", ClientSouls.allyColor(ally.getId()).isPresent());
        });
        stageShot("summoner_ally");
        script.step("bring a zombie to the stage", () -> onServerPlayer(player -> {
            Zombie zombie = EntityType.ZOMBIE.create(player.serverLevel());
            zombie.setNoAi(true);
            place(zombie, ZOMBIE_SPOT);
            player.serverLevel().addFreshEntity(zombie);
        }), () -> clientMob(Zombie.class).isPresent() && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        stageShot("summoner_target");
        script.step("kill the zombie", () -> onServerPlayer(player -> player.serverLevel()
                        .getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS))
                        .forEach(zombie -> zombie.hurt(player.damageSources().playerAttack(player), Float.MAX_VALUE))),
                () -> ClientSouls.prompt().attemptsLeft() > 0 && script.ticks() >= DEATH_FALL_TICKS, SERVER_ANSWER_TICKS);
        stageShot("summoner_raise_prompt");
        script.step("raise the zombie soul seen from behind", () -> {
            minecraft().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServerPlayer(player -> raiseWithChance(player, 1));
        }, () -> ClientSouls.book().flatMap(book -> book.soul(ZOMBIE)).isPresent(), SERVER_ANSWER_TICKS);
        timedShot("summoner_convert_darken", STREAM_SHOT_TICKS);
        script.then("verify the conversion animation", () -> checkSoulAnimation("raise"));
        timedShot("summoner_convert_dissolve", FORM_SHOT_TICKS);
        timedShot("summoner_convert_stream", POP_SHOT_TICKS);
        script.step("return to first person after the conversion", () -> minecraft().options.setCameraType(CameraType.FIRST_PERSON),
                () -> script.ticks() >= SETTLE_TICKS, 2 * SETTLE_TICKS);
        script.step("summon the raised zombie", () -> onServerPlayer(player -> {
            SoulRequests.select(player, ZOMBIE);
            Allies.summon(player).ifPresent(ally -> place(ally, ZOMBIE_SPOT));
        }), () -> clientMob(Zombie.class).filter(zombie -> ClientSouls.allyColor(zombie.getId()).isPresent()).isPresent()
                && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        stageShot("summoner_raised_ally");
        show("summoner_menu", () -> minecraft().setScreen(new SoulScreen()));
        script.step("recolor the selected soul", () -> PacketDistributor.sendToServer(new SoulPayloads.SetSoulColor(RECOLOR)),
                () -> ClientSouls.book().filter(book -> book.color() == RECOLOR).isPresent(), SERVER_ANSWER_TICKS);
        show("summoner_menu_recolored", () -> minecraft().setScreen(new SoulScreen()));
        script.then("dismiss the allies", () -> {
            minecraft().setScreen(null);
            onServerPlayer(Allies::dismissAll);
        });
    }

    void addSoulFightSteps() {
        script.step("prepare the arena", () -> {
            prepareStage(SOUL_MOB_PITCH);
            command("gamemode creative");
            ledger.listen();
            onServerPlayer(player -> {
                player.getAttribute(ModAttributes.SUMMON_CAP).setBaseValue(SOUL_MOB_CAP);
                SoulBook book = ModAttachments.souls(player);
                book.learn(ZOMBIE);
                book.learn(SOUL_MOB);
                book.learn(SECOND_BOSS);
                book.mode(AllyMode.GUARD);
                SoulSyncs.send(player);
            });
        }, () -> minecraft().levelRenderer.hasRenderedAllSections() && ClientSouls.book().flatMap(book -> book.soul(SOUL_MOB)).isPresent()
                && script.ticks() >= SETTLE_TICKS, WORLD_LOAD_TICKS);
        script.step("place the target dummy", () -> onServerPlayer(player -> spawn(player, DUMMY, DUMMY_SPOT)),
                () -> clientEntity(DUMMY).isPresent(), SERVER_ANSWER_TICKS);
        soulWheelSteps();
        wildFight("wild_zombie", ZOMBIE, FIGHT_TICKS);
        allyFight("ally_zombie", ZOMBIE, FIGHT_TICKS);
        wildFight("wild_boss", SOUL_MOB, BOSS_FIGHT_TICKS);
        allyFight("ally_boss", SOUL_MOB, BOSS_FIGHT_TICKS);
        shadowAgainstBoss();
        script.then("report the damage", () -> {
            ledger.stop();
            ledger.report().forEach(script::note);
            String dummy = "wild " + DUMMY;
            script.expect("the wild zombie damaged the dummy", ledger.total("wild_zombie", "wild " + ZOMBIE, dummy) > 0);
            script.expect("the zombie shadow damaged the dummy", ledger.total("ally_zombie", "ally " + ZOMBIE, dummy) > 0);
            script.expect("the wild boss damaged the dummy", ledger.total("wild_boss", "wild " + SOUL_MOB, dummy) > 0);
            script.expect("the boss shadow damaged the dummy", ledger.total("ally_boss", "ally " + SOUL_MOB, dummy) > 0);
            script.expect("the zombie shadow damaged the wild boss", ledger.total(SHADOW_VS_BOSS, "ally " + ZOMBIE, "wild " + SOUL_MOB) > 0);
            script.expect("the wild boss damaged the zombie shadow", ledger.total(SHADOW_VS_BOSS, "wild " + SOUL_MOB, "ally " + ZOMBIE) > 0);
            command("gamemode survival");
        });
    }

    private void wildFight(String phase, String species, int ticks) {
        script.step("start " + phase, () -> {
            ledger.phase(phase);
            onServerPlayer(player -> spawn(player, species, ATTACKER_SPOT).ifPresent(mob -> ledger.fact(phase + " attacker: " + stats(mob))));
        }, () -> clientEntity(species).isPresent(), SERVER_ANSWER_TICKS);
        fight(phase, ticks, () -> aim(species, entity -> SoulSpecies.key(entity.getType()).equals(DUMMY)));
        script.then("clear " + phase, () -> onServerPlayer(player -> discardWild(player, species)));
    }

    private void allyFight(String phase, String species, int ticks) {
        script.step("summon " + phase, () -> {
            ledger.phase(phase);
            onServerPlayer(player -> summonAt(player, species, ATTACKER_SPOT, phase));
        }, () -> clientAlly(species).isPresent(), SERVER_ANSWER_TICKS);
        script.pause("let " + phase + " finish forming", SOUL_MOB_FORM_TICKS);
        restoreDummy();
        script.then("order " + phase + " to attack the dummy", () -> onServerPlayer(player -> order(player, DUMMY, phase)));
        fight(phase, ticks, () -> { });
        if (species.equals(SOUL_MOB)) {
            specialCommand(phase);
            secondBoss(phase);
        }
        script.then("dismiss " + phase, () -> onServerPlayer(Allies::dismissAll));
    }

    private void secondBoss(String phase) {
        script.step("summon a second boss ally beside " + phase, () -> onServerPlayer(player -> summonAt(player, SECOND_BOSS, SECOND_BOSS_SPOT, phase)),
                () -> clientAlly(SECOND_BOSS).isPresent(), SERVER_ANSWER_TICKS);
        script.pause("let the second boss finish forming", SOUL_MOB_FORM_TICKS);
        script.then("capture soulfight_" + phase + "_two_abilities", () -> capture("soulfight_" + phase + "_two_abilities"));
    }

    private void soulWheelSteps() {
        String[] before = new String[1];
        script.step("hold the summon key", () -> {
            before[0] = ClientSouls.book().flatMap(SoulBook::selected).orElse("");
            KeyMapping.set(ClientSetup.SUMMON_KEY.getKey(), true);
        }, () -> SoulWheel.held(), SERVER_ANSWER_TICKS);
        script.then("capture soulwheel_held", () -> capture("soulwheel_held"));
        script.step("scroll the wheel while holding", () -> SoulWheel.scroll(new InputEvent.MouseScrollingEvent(0, -1, false, false, false, 0, 0)),
                () -> ClientSouls.book().flatMap(SoulBook::selected).filter(selected -> !selected.equals(before[0])).isPresent(), SERVER_ANSWER_TICKS);
        script.then("capture soulwheel_scrolled", () -> capture("soulwheel_scrolled"));
        script.step("release after scrolling", () -> KeyMapping.set(ClientSetup.SUMMON_KEY.getKey(), false),
                () -> script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        script.then("check scrolling did not summon", () -> {
            script.expect("the wheel changed the chosen soul", ClientSouls.book().flatMap(SoulBook::selected).filter(selected -> !selected.equals(before[0])).isPresent());
            script.expect("releasing after scrolling summons nothing", ClientSouls.usedSlots() == 0);
            KeyMapping.set(ClientSetup.SUMMON_KEY.getKey(), true);
        });
        script.then("let go of a quick tap", () -> KeyMapping.set(ClientSetup.SUMMON_KEY.getKey(), false));
        script.step("wait for the tapped summon", () -> { }, () -> ClientSouls.usedSlots() > 0, SERVER_ANSWER_TICKS);
        script.then("dismiss the tapped ally", () -> onServerPlayer(Allies::dismissAll));
        script.pause("let the dismissal settle", SETTLE_TICKS);
    }

    private void restoreDummy() {
        script.step("put the dummy back if a fight broke it", () -> onServerPlayer(player -> {
            if (player.serverLevel().getEntities(player, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS),
                    entity -> entity.isAlive() && SoulSpecies.key(entity.getType()).equals(DUMMY)).isEmpty()) {
                spawn(player, DUMMY, DUMMY_SPOT);
            }
        }), () -> clientEntity(DUMMY).isPresent() && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
    }

    private void specialCommand(String phase) {
        restoreDummy();
        script.then("press the special command at the dummy", () -> onServerPlayer(player -> {
            lookAt(player, DUMMY);
            AllyAbilities.command(player);
            ledger.fact(phase + " special command: focus " + AllyOrders.focusOf(player).map(DamageLedger::describe).orElse("none")
                    + ", eye " + player.getEyePosition() + ", look " + player.getViewVector(1) + ", block hit "
                    + player.pick(16, 1, false).getLocation());
        }));
        timedShot("soulfight_" + phase + "_ability_charge", ABILITY_CHARGE_TICKS);
        timedShot("soulfight_" + phase + "_ability_blast", ABILITY_BLAST_TICKS);
        timedShot("soulfight_" + phase + "_ability_recharge", ABILITY_RECHARGE_TICKS);
    }

    private void shadowAgainstBoss() {
        script.step("bring a wild boss against the zombie shadow", () -> {
            ledger.phase(SHADOW_VS_BOSS);
            onServerPlayer(player -> {
                discardWild(player, DUMMY);
                spawn(player, SOUL_MOB, DUMMY_SPOT).ifPresent(boss -> ledger.fact(SHADOW_VS_BOSS + " boss: " + stats(boss)));
                summonAt(player, ZOMBIE, ATTACKER_SPOT, SHADOW_VS_BOSS);
            });
        }, () -> clientAlly(ZOMBIE).isPresent() && clientEntity(SOUL_MOB).isPresent(), SERVER_ANSWER_TICKS);
        script.pause("let the zombie shadow finish forming", SOUL_MOB_FORM_TICKS);
        script.then("order the zombie shadow to attack the boss", () -> onServerPlayer(player -> order(player, SOUL_MOB, SHADOW_VS_BOSS)));
        fight(SHADOW_VS_BOSS, BOSS_FIGHT_TICKS, () -> aim(SOUL_MOB, Allies::isAlly));
        script.then("clear the boss fight", () -> onServerPlayer(player -> {
            Allies.dismissAll(player);
            discardWild(player, SOUL_MOB);
        }));
    }

    private void fight(String phase, int ticks, Runnable keepAiming) {
        script.step("let " + phase + " fight", () -> { }, () -> keepFighting(keepAiming, ticks / 2), ticks + SETTLE_TICKS);
        script.then("capture soulfight_" + phase, () -> capture("soulfight_" + phase));
        script.step("let " + phase + " finish", () -> { }, () -> keepFighting(keepAiming, ticks / 2), ticks + SETTLE_TICKS);
    }

    private boolean keepFighting(Runnable keepAiming, int ticks) {
        if (script.ticks() % RETARGET_TICKS == 0) {
            keepAiming.run();
        }
        return script.ticks() >= ticks;
    }

    private void summonAt(ServerPlayer player, String species, Vec3 spot, String phase) {
        SoulRequests.select(player, species);
        Allies.summon(player).ifPresent(ally -> {
            place(ally, spot);
            ledger.fact(phase + " shadow: " + stats(ally));
        });
    }

    private void order(ServerPlayer player, String targetSpecies, String phase) {
        lookAt(player, targetSpecies);
        AllyOrders.order(player);
        ledger.fact(phase + " focus: " + AllyOrders.focusOf(player).map(DamageLedger::describe).orElse("none, the order changed the mode"));
    }

    private static void lookAt(ServerPlayer player, String targetSpecies) {
        player.serverLevel().getEntities(player, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS),
                        entity -> !Allies.isAlly(entity) && SoulSpecies.key(entity.getType()).equals(targetSpecies))
                .stream().findFirst().ifPresent(target -> {
                    Vec3 center = target.getBoundingBox().getCenter();
                    double dx = center.x - player.getX();
                    double dz = center.z - player.getZ();
                    double dy = center.y - player.getEyeY();
                    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                    player.setYRot(yaw);
                    player.setXRot(pitch);
                    player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
                });
    }

    private static void aim(String attacker, Predicate<Entity> victim) {
        onServerPlayer(player -> {
            List<Entity> near = player.serverLevel().getEntities(player, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS));
            near.stream().filter(entity -> entity instanceof LivingEntity living && living.isAlive() && victim.test(entity))
                    .map(LivingEntity.class::cast).findFirst()
                    .ifPresent(target -> near.stream().filter(entity -> entity instanceof Mob && !Allies.isAlly(entity)
                                    && SoulSpecies.key(entity.getType()).equals(attacker))
                            .map(Mob.class::cast).forEach(mob -> mob.setTarget(target)));
        });
    }

    private static Optional<LivingEntity> spawn(ServerPlayer player, String species, Vec3 spot) {
        return SoulSpecies.type(species).map(type -> type.create(player.serverLevel())).filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast).map(entity -> {
                    entity.moveTo(spot.x, spot.y, spot.z, FACING_THE_CAMERA, 0);
                    player.serverLevel().addFreshEntity(entity);
                    return entity;
                });
    }

    private static void killNear(ServerPlayer player, String species) {
        player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS),
                mob -> SoulSpecies.key(mob.getType()).equals(species)).forEach(mob -> {
                    mob.setHealth(1);
                    mob.hurt(player.damageSources().playerAttack(player), Float.MAX_VALUE);
                    if (mob.isAlive()) {
                        mob.setHealth(0);
                        mob.die(player.damageSources().playerAttack(player));
                    }
                });
    }

    private static void raiseWithChance(ServerPlayer player, double chance) {
        Consumer<SkillEvents.SoulExtracting> fixed = event -> event.setChance(chance);
        NeoForge.EVENT_BUS.addListener(fixed);
        try {
            Extraction.raise(player);
        } finally {
            NeoForge.EVENT_BUS.unregister(fixed);
        }
    }

    private static void discardWild(ServerPlayer player, String species) {
        player.serverLevel().getEntities(player, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS),
                entity -> !Allies.isAlly(entity) && SoulSpecies.key(entity.getType()).equals(species)).forEach(Entity::discard);
    }

    private static String stats(LivingEntity entity) {
        AttributeInstance attack = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        return String.format(Locale.ROOT, "%s health %.1f/%.1f attack %s", DamageLedger.describe(entity), entity.getHealth(),
                entity.getMaxHealth(), attack == null ? "none" : String.format(Locale.ROOT, "%.2f", attack.getValue()));
    }

    private static Optional<Entity> clientEntity(String species) {
        return StreamSupport.stream(minecraft().level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity.isAlive() && SoulSpecies.key(entity.getType()).equals(species)).findFirst();
    }

    private static Optional<Entity> clientAlly(String species) {
        return StreamSupport.stream(minecraft().level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity.isAlive() && SoulSpecies.key(entity.getType()).equals(species)
                        && ClientSouls.allyColor(entity.getId()).isPresent()).findFirst();
    }

    void addSoulMobSteps() {
        script.step("stand at the stage for " + SOUL_MOB, () -> {
            prepareStage(SOUL_MOB_PITCH);
            onServerPlayer(player -> player.getAttribute(ModAttributes.SUMMON_CAP).setBaseValue(SOUL_MOB_CAP));
        }, () -> minecraft().levelRenderer.hasRenderedAllSections() && script.ticks() >= SETTLE_TICKS, WORLD_LOAD_TICKS);
        script.then("check " + SOUL_MOB + " exists", () -> script.expect(SOUL_MOB + " is a registered entity",
                SoulSpecies.type(SOUL_MOB).isPresent()));
        script.step("bring " + SOUL_MOB + " to the stage", () -> onServerPlayer(player -> SoulSpecies.type(SOUL_MOB)
                .map(type -> type.create(player.serverLevel())).filter(Mob.class::isInstance).map(Mob.class::cast).ifPresent(mob -> {
                    mob.setNoAi(true);
                    place(mob, SOUL_MOB_FAR);
                    player.serverLevel().addFreshEntity(mob);
                })), () -> clientSoulMob().isPresent() && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        script.then("check " + SOUL_MOB + " counts as a boss", () -> script.expect(SOUL_MOB + " is a boss soul",
                SoulSpecies.type(SOUL_MOB).filter(SoulSpecies::isBoss).isPresent()));
        script.then("capture soulmob_target", () -> capture("soulmob_target"));
        script.step("kill " + SOUL_MOB, () -> onServerPlayer(player -> killNear(player, SOUL_MOB)),
                () -> ClientSouls.prompt().attemptsLeft() > 0 && script.ticks() >= DEATH_FALL_TICKS, SERVER_ANSWER_TICKS);
        script.then("capture soulmob_raise_prompt", () -> capture("soulmob_raise_prompt"));
        script.step("raise the " + SOUL_MOB + " soul", () -> onServerPlayer(player -> raiseWithChance(player, 1)),
                () -> ClientSouls.book().flatMap(book -> book.soul(SOUL_MOB)).isPresent(), SERVER_ANSWER_TICKS);
        timedShot("soulmob_convert", FORM_SHOT_TICKS);
        script.pause("let the conversion end", SOUL_MOB_FORM_TICKS);
        script.step("summon the raised " + SOUL_MOB, () -> onServerPlayer(player -> {
            SoulRequests.select(player, SOUL_MOB);
            player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(ALLY_SEARCH_RADIUS)).forEach(Entity::discard);
            Allies.summon(player).ifPresent(ally -> {
                place(ally, SOUL_MOB_FAR);
                ally.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            });
        }), () -> clientSoulMob().filter(mob -> ClientSouls.allyColor(mob.getId()).isPresent()).isPresent(), SERVER_ANSWER_TICKS);
        timedShot("soulmob_reveal", FORM_SHOT_TICKS);
        script.pause("let the ally finish forming", SOUL_MOB_FORM_TICKS);
        soulMobShot("soulmob_ally", SOUL_MOB_FAR);
        soulMobShot("soulmob_ally_close", SOUL_MOB_NEAR);
        SoulPayloads.AbilityBar[] readyAbilities = new SoulPayloads.AbilityBar[1];
        script.then("show the ability recharging", () -> {
            readyAbilities[0] = new SoulPayloads.AbilityBar(ClientSouls.abilities());
            ClientSouls.onAbilities(new SoulPayloads.AbilityBar(ClientSouls.abilities().stream().map(ability -> new SoulPayloads.AbilityState(
                    ability.species(), ability.name(), ability.icon(), ClientSouls.gameTime() + ability.cooldownTicks() / 2,
                    ability.cooldownTicks(), ability.held())).toList()));
        });
        script.then("capture soulmob_ability_cooldown", () -> capture("soulmob_ability_cooldown"));
        script.then("restore the ability", () -> ClientSouls.onAbilities(readyAbilities[0]));
        ServerBossEvent[] strayBar = new ServerBossEvent[1];
        script.step("show a stray boss bar named like the ally", () -> onServerPlayer(player -> SoulSpecies.type(SOUL_MOB).ifPresent(type -> {
            strayBar[0] = new ServerBossEvent(type.getDescription(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
            strayBar[0].addPlayer(player);
        })), () -> script.ticks() >= STAGE_SETTLE_TICKS, 2 * STAGE_SETTLE_TICKS);
        script.then("capture soulmob_stray_bar", () -> capture("soulmob_stray_bar"));
        script.then("remove the stray boss bar", () -> onServerPlayer(player -> strayBar[0].removeAllPlayers()));
        script.step("show an unrelated boss bar", () -> onServerPlayer(player -> {
            strayBar[0] = new ServerBossEvent(Component.literal("Unrelated boss"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
            strayBar[0].addPlayer(player);
        }), () -> script.ticks() >= STAGE_SETTLE_TICKS, 2 * STAGE_SETTLE_TICKS);
        script.then("capture soulmob_unrelated_bar", () -> capture("soulmob_unrelated_bar"));
        script.then("remove the unrelated boss bar", () -> onServerPlayer(player -> strayBar[0].removeAllPlayers()));
        show("soulmob_menu", () -> minecraft().setScreen(new SoulScreen()));
        script.step("pick the second special attack", () -> SoulSpecies.type(SOUL_MOB).map(type -> type.create(minecraft().level))
                        .map(model -> AnimationAbilities.attacks(model.getClass())).filter(attacks -> attacks.size() > 1)
                        .ifPresent(attacks -> PacketDistributor.sendToServer(new SoulPayloads.ChooseAttack(SOUL_MOB, attacks.get(1)))),
                () -> script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        show("soulmob_menu_attack", () -> minecraft().setScreen(new SoulScreen()));
        script.then("dismiss the " + SOUL_MOB + " ally", () -> {
            minecraft().setScreen(null);
            onServerPlayer(Allies::dismissAll);
        });
    }

    void addAriseSteps() {
        script.step("stand at the stage as a summoner without the wither soul", () -> {
            prepareStage(SOUL_MOB_PITCH);
            minecraft().options.setCameraType(CameraType.FIRST_PERSON);
            minecraft().getTutorial().setStep(TutorialSteps.NONE);
            onServerPlayer(player -> player.getAttribute(ModAttributes.SUMMON_CAP).setBaseValue(SUMMON_CAP));
        }, () -> ClientSetup.isSummoner(player()) && minecraft().levelRenderer.hasRenderedAllSections() && script.ticks() >= SETTLE_TICKS,
                WORLD_LOAD_TICKS);
        script.then("check the wither gets the cinematic", () -> script.expect("the wither is in #celestialskilltree:arise_cinematic",
                EntityType.WITHER.is(ModTags.ARISE_CINEMATIC)));
        script.then("check touch sound validation and automatic staging for bosses without data map entries",
                () -> AriseQaChecks.verifyAll(script::expect));
        double[] failDistance = {0};
        ariseTake("arise_falha", 0);
        script.then("record failure pushback distance",
                () -> failDistance[0] = player().position().subtract(WITHER_SPOT).horizontalDistance());
        script.step("spend the attempts left on the failed wither", () -> onServerPlayer(player -> {
            for (int raise = 0; raise < SPENT_RAISES && Extraction.openWindows(player) > 0; raise++) {
                raiseWithChance(player, 0);
            }
        }), () -> ClientSouls.prompt().attemptsLeft() == 0 && script.ticks() >= CORPSE_SHOW_TICKS, SERVER_ANSWER_TICKS);
        script.then("the failure keeps the wither soul unknown", () -> script.expect("no wither soul after the failure",
                ClientSouls.book().flatMap(book -> book.soul(WITHER)).isEmpty()));
        ariseBossTakeWithAudio("arise_sucesso", WITHER, 1, STAGE, SOUL_MOB_PITCH, ModSounds.ARISE_TOUCH.getId(), null);
        script.then("the success extracts the wither soul", () -> {
            double successDistance = player().position().subtract(WITHER_SPOT).horizontalDistance();
            script.expect("the wither soul is known after the success",
                    ClientSouls.book().flatMap(book -> book.soul(WITHER)).isPresent());
            script.expect("failure pushback ends further from the wither than success (" + failDistance[0] + " vs " + successDistance + ")",
                    failDistance[0] > successDistance + 0.35);
        });
        script.then("check the warden gets the cinematic", () -> script.expect("the warden is in #celestialskilltree:arise_cinematic",
                EntityType.WARDEN.is(ModTags.ARISE_CINEMATIC)));
        ariseBossTakeWithAudio("arise_warden", WARDEN, 1, STAGE, SOUL_MOB_PITCH, ModSounds.ARISE_TOUCH_WARDEN.getId(),
                ModSounds.ARISE_RESIST.getId());
        script.then("the success extracts the warden soul", () -> script.expect("the warden soul is known after the success",
                ClientSouls.book().flatMap(book -> book.soul(WARDEN)).isPresent()));
        resetWitherSoul();
        script.then("place the fixed observer beside the ritual", InWorldQa::ariseObserver);
        ariseTake("arise_terceira_pessoa", 1);
        script.then("restore the player's camera", () -> {
            double distance = player().position().subtract(WITHER_SPOT).horizontalDistance();
            script.expect("the final step reaches the wither in the observer take (distance " + distance + ")",
                    distance > EntityType.WITHER.getWidth() / 2 && distance < 1.0);
            script.expect("the observer camera is still fixed beside the ritual", minecraft().getCameraEntity() instanceof Marker);
            restoreAriseCamera();
        });
        resetWitherSoul();
        script.step("switch the QA player to the left arm", () -> onServerPlayer(player -> player.setMainArm(HumanoidArm.LEFT)),
                () -> player().getMainArm() == HumanoidArm.LEFT, SERVER_ANSWER_TICKS);
        ariseTake("arise_canhoto", 1);
        ariseVariantTakes();
        script.then("restore the configured main arm", () -> {
            HumanoidArm configured = minecraft().options.mainHand().get();
            onServerPlayer(player -> player.setMainArm(configured));
        });
        ariseAllyIntroTake();
        ariseStagingPreviewTake("arise_joelho", LOW_BOSS, true);
        ariseStagingPreviewTake("arise_alto", HIGH_BOSS, false);
        resetWitherSoul();
        beginAriseForCancellation("dimension change");
        script.step("change dimension during Arise", () -> command("execute in minecraft:the_nether run tp @s 0 90 0"),
                () -> inDimension(Level.NETHER) && !AriseScene.active() && ClientSouls.prompt().attemptsLeft() == 0, WORLD_LOAD_TICKS);
        script.step("return to the Arise stage", () -> command("execute in minecraft:overworld run tp @s "
                        + STAGE.x + " " + STAGE.y + " " + STAGE.z),
                () -> inDimension(Level.OVERWORLD) && script.ticks() >= SETTLE_TICKS, WORLD_LOAD_TICKS);
        script.then("check the canceled dimension change did not extract the wither",
                () -> script.expect("no wither soul and sound restored after changing dimension during Arise",
                        !AriseScene.active() && ClientSouls.book().flatMap(book -> book.soul(WITHER)).isEmpty()
                                && AriseScene.soundScale(SoundSource.AMBIENT) == 1f
                                && AriseScene.soundScale(SoundSource.MUSIC) == 1f));
        beginAriseForCancellation("death");
        script.step("kill the summoner during Arise", () -> onServerPlayer(ServerPlayer::kill),
                () -> !AriseScene.active() && player().isDeadOrDying(), ARISE_START_TICKS);
        script.then("check the canceled death did not extract the wither",
                () -> script.expect("no wither soul and sound restored after dying during Arise",
                        ClientSouls.book().flatMap(book -> book.soul(WITHER)).isEmpty()
                                && AriseScene.soundScale(SoundSource.AMBIENT) == 1f
                                && AriseScene.soundScale(SoundSource.MUSIC) == 1f));
    }

    private void ariseVariantTakes() {
        resetWitherSoul();
        script.then("use the slim vanilla skin", () -> useAriseSkin(PlayerSkin.Model.SLIM));
        ariseTake("arise_fino_perto", 1, ARISE_NEAR_START, -30);
        resetWitherSoul();
        script.then("observe the left-handed slim actor", () -> ariseObserver(4.2, -2.6));
        ariseTake("arise_fino_lateral", 1, WITHER_SPOT.add(0, 0, -2.16), -30);
        script.then("restore first person", InWorldQa::restoreAriseCamera);

        resetWitherSoul();
        script.then("use the classic vanilla skin", () -> useAriseSkin(PlayerSkin.Model.WIDE));
        script.step("switch to the right arm for the classic skin", () -> onServerPlayer(player -> player.setMainArm(HumanoidArm.RIGHT)),
                () -> player().getMainArm() == HumanoidArm.RIGHT, SERVER_ANSWER_TICKS);
        ariseTake("arise_classico", 1, STAGE, 27);
        resetWitherSoul();
        ariseWindowTake();
        script.then("restore the original skin", () -> setAriseSkin(originalAriseSkin));
    }

    private void ariseWindowTake() {
        String name = "arise_janela";
        int[] attempts = {0};
        int[] rememberedDeaths = {0};
        script.step("raise the ground beside one extraction flame", () -> onServerPlayer(player -> {
            rememberedDeaths[0] = ServerConfig.REMEMBERED_DEATHS.get();
            ServerConfig.REMEMBERED_DEATHS.set(1);
            player.serverLevel().setBlockAndUpdate(ARISE_BANK, Blocks.SMOOTH_STONE.defaultBlockState());
            player.serverLevel().setBlockAndUpdate(ARISE_BANK.south(), Blocks.SMOOTH_STONE.defaultBlockState());
        }), () -> minecraft().level.getBlockState(ARISE_BANK).is(Blocks.SMOOTH_STONE), SERVER_ANSWER_TICKS);
        script.then("observe the extraction window on uneven ground", () -> ariseObserver(-3.7, -3.9));
        bringAriseWither(name);
        startAriseRecording(name);
        openAriseWindow(name, ARISE_BANK_PREVIEW_TICKS);
        script.then("remember the initial extraction attempts", () -> attempts[0] = ClientSouls.prompt().attemptsLeft());
        startArise(name, 0);
        script.then("fill the extraction queue while the wither window is paused", () -> onServerPlayer(player -> {
            spawn(player, ZOMBIE, STAGE.add(0, 0, -5)).ifPresent(zombie -> killNear(player, ZOMBIE));
        }));
        finishArise(name);
        script.then("check that the first failure reopens the window", () -> {
            var window = ClientSouls.prompt();
            script.expect("the first failure preserves its remaining attempts", attempts[0] - 1, window.attemptsLeft());
            script.expect("the reopened window still has time", window.expiresAt() > ClientSouls.gameTime());
        });
        script.pause("show the flames reopening after the first failure", ARISE_RETRY_PREVIEW_TICKS);
        script.then("use the quick retry in the same window", () -> onServerPlayer(player -> raiseWithChance(player, 0)));
        script.pause("show the short retry", ARISE_RETRY_PREVIEW_TICKS);
        script.then("check that the retry consumed one attempt without starting another scene", () -> {
            var window = ClientSouls.prompt();
            script.expect("the short retry uses one attempt", attempts[0] - 2, window.attemptsLeft());
            script.expect("the short retry does not replay Arise", !AriseScene.active());
            script.expect("the flames have time to reopen after the short retry",
                    window.expiresAt() - ClientSouls.gameTime() >= ARISE_RETRY_PREVIEW_TICKS);
        });
        script.pause("hold the reopened window after the short retry", ARISE_HOLD_TICKS);
        stopAriseRecording(name);
        script.then("clear the uneven stage and restore the camera", () -> {
            restoreAriseCamera();
            onServerPlayer(player -> {
                ServerConfig.REMEMBERED_DEATHS.set(rememberedDeaths[0]);
                player.serverLevel().removeBlock(ARISE_BANK, false);
                player.serverLevel().removeBlock(ARISE_BANK.south(), false);
            });
        });
    }

    private void useAriseSkin(PlayerSkin.Model model) {
        PlayerInfo info = minecraft().getConnection().getPlayerInfo(player().getUUID());
        if (originalAriseSkin == null) {
            originalAriseSkin = ObfuscationReflectionHelper.getPrivateValue(PlayerInfo.class, info, "skinLookup");
        }
        PlayerSkin skin = DefaultPlayerSkin.get(new UUID(0, model == PlayerSkin.Model.SLIM ? 0 : 9));
        setAriseSkin(() -> skin);
        script.expect("the take uses the " + model + " vanilla renderer", model, player().getSkin().model());
    }

    private static void setAriseSkin(Supplier<PlayerSkin> skin) {
        PlayerInfo info = minecraft().getConnection().getPlayerInfo(player().getUUID());
        ObfuscationReflectionHelper.setPrivateValue(PlayerInfo.class, info, skin, "skinLookup");
    }

    private void beginAriseForCancellation(String reason) {
        bringAriseWither(reason);
        openAriseWindow(reason);
        startArise(reason, 1);
    }

    private void resetWitherSoul() {
        script.step("reset the wither soul for the next take", () -> onServerPlayer(player -> {
            player.setData(ModAttachments.SOULS, new SoulBook());
            SoulSyncs.send(player);
        }), () -> ClientSouls.book().flatMap(book -> book.soul(WITHER)).isEmpty(), SERVER_ANSWER_TICKS);
    }

    private static void ariseObserver() {
        Vec3 observer = AriseStaging.of(WITHER).qaObserver();
        ariseObserver(observer.x, observer.z);
    }

    private static void ariseObserver(double side, double back) {
        ariseObserver(side, back, AriseStaging.of(WITHER).qaObserver().y, 1.35, -2.1);
    }

    private static void ariseObserver(double side, double back, double eyeY, double targetY, double targetZ) {
        Vec3 eye = WITHER_SPOT.add(side, eyeY, back);
        Vec3 target = WITHER_SPOT.add(0, targetY, targetZ);
        Marker camera = new Marker(EntityType.MARKER, minecraft().level);
        camera.moveTo(eye.x, eye.y - camera.getEyeHeight(), eye.z,
                AriseCinematics.yawToward(eye, target), AriseCinematics.pitchToward(eye, target));
        camera.setOldPosAndRot();
        minecraft().options.hideGui = true;
        minecraft().setCameraEntity(camera);
    }

    private static void restoreAriseCamera() {
        minecraft().setCameraEntity(player());
        minecraft().options.hideGui = false;
    }

    private void ariseTake(String name, double chance) {
        ariseTake(name, chance, STAGE, SOUL_MOB_PITCH);
    }

    private void ariseTake(String name, double chance, Vec3 start, float yaw) {
        ariseBossTake(name, WITHER, chance, start, yaw);
    }

    private void ariseBossTake(String name, String boss, double chance, Vec3 start, float yaw) {
        bringAriseBoss(name, boss, start, yaw);
        startAriseRecording(name);
        openAriseWindow(name, boss, CORPSE_SHOW_TICKS);
        startArise(name, chance);
        finishArise(name);
        script.pause("hold the last frame of " + name, ARISE_HOLD_TICKS);
        stopAriseRecording(name);
    }

    void addAriseFeatureSteps() {
        script.step("prepare stage for Arise new feature videos", () -> {
            prepareStage(SOUL_MOB_PITCH);
            minecraft().options.setCameraType(CameraType.FIRST_PERSON);
            minecraft().getTutorial().setStep(TutorialSteps.NONE);
            onServerPlayer(player -> player.getAttribute(ModAttributes.SUMMON_CAP).setBaseValue(SUMMON_CAP));
        }, () -> ClientSetup.isSummoner(player()) && minecraft().levelRenderer.hasRenderedAllSections() && script.ticks() >= SETTLE_TICKS,
                WORLD_LOAD_TICKS);

        resetWitherSoul();
        ariseTake("feature_28_empurrao_1p", 0);
        clearWitherWindow();
        resetWitherSoul();
        script.then("place observer for feature_28_empurrao_3p", InWorldQa::ariseObserver);
        ariseTake("feature_28_empurrao_3p", 0);
        script.then("restore camera after feature_28_empurrao_3p", InWorldQa::restoreAriseCamera);
        clearWitherWindow();

        ariseAllyIntroTake("feature_32_entrada_aliado");

        ariseStagingPreviewTake("feature_33_joelho_1p", LOW_BOSS, false);
        ariseStagingPreviewTake("feature_33_joelho_3p", LOW_BOSS, true);
        ariseStagingPreviewTake("feature_34_braco_alto_1p", HIGH_BOSS, false);
        ariseStagingPreviewTake("feature_34_braco_alto_3p", HIGH_BOSS, true);

        resetWitherSoul();
        script.then("place close observer for feature_36_feixe_observador", () -> ariseObserver(3.9, -2.1));
        ariseTake("feature_36_feixe_observador", 1);
        script.then("restore camera after feature_36_feixe_observador", InWorldQa::restoreAriseCamera);

        resetWitherSoul();
        ariseBossTakeWithAudio("feature_42_warden_resiste_1p", WARDEN, 1, STAGE, SOUL_MOB_PITCH,
                ModSounds.ARISE_TOUCH_WARDEN.getId(), ModSounds.ARISE_RESIST.getId());
        resetWitherSoul();
        script.then("place observer for feature_42_warden_resiste_3p", () -> {
            Vec3 obs = AriseStaging.of(WARDEN).qaObserver();
            ariseObserver(obs.x, obs.z, obs.y, 1.55, -1.6);
        });
        ariseBossTake("feature_42_warden_resiste_3p", WARDEN, 1, STAGE, SOUL_MOB_PITCH);
        script.then("restore camera after feature_42_warden_resiste_3p", InWorldQa::restoreAriseCamera);
    }

    private void clearWitherWindow() {
        script.step("clear remaining attempts on the failed wither", () -> onServerPlayer(player -> {
            for (int raise = 0; raise < SPENT_RAISES && Extraction.openWindows(player) > 0; raise++) {
                raiseWithChance(player, 0);
            }
        }), () -> ClientSouls.prompt().attemptsLeft() == 0 && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
    }

    private void ariseAllyIntroTake() {
        ariseAllyIntroTake("arise_entrada_aliado");
    }

    private void ariseAllyIntroTake(String name) {
        boolean[] introSeen = {false};
        boolean[] secondIntro = {false};
        script.step("prepare fresh wither soul for first-summon intro " + name, () -> {
            minecraft().options.setCameraType(CameraType.FIRST_PERSON);
            onServerPlayer(player -> {
                player.serverLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, player.getServer());
                player.connection.teleport(STAGE.x, STAGE.y, STAGE.z, 0, SOUL_MOB_PITCH);
                SoulBook book = new SoulBook();
                book.learn(WITHER);
                book.select(WITHER);
                player.setData(ModAttachments.SOULS, book);
                SoulSyncs.send(player);
            });
        }, () -> selected(WITHER) && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        startAriseRecording(name);
        script.pause("frame stage before first summon", SETTLE_TICKS);
        script.then("summon the wither for the first time", () -> onServerPlayer(Allies::summon));
        script.waitFor("the first-summon ally intro runs and finishes", () -> {
            if (SummonReveal.introActive()) {
                introSeen[0] = true;
            }
            return introSeen[0] && !SummonReveal.introActive() && script.ticks() >= SETTLE_TICKS;
        }, ALLY_INTRO_TICKS);
        script.pause("hold the summoned wither after the intro", SETTLE_TICKS);
        stopAriseRecording(name);
        script.then("verify the first summon played the intro", () -> script.expect("first boss summon plays the first-person intro", introSeen[0]));
        script.step("dismiss the wither and summon it a second time", () -> onServerPlayer(player -> {
            Allies.dismissAll(player);
            Allies.summon(player);
        }), () -> {
            if (SummonReveal.introActive()) {
                secondIntro[0] = true;
            }
            return script.ticks() >= SETTLE_TICKS * 2;
        }, ALLY_INTRO_TICKS);
        script.then("verify the second summon does not replay the intro and clean up", () -> {
            script.expect("second boss summon does not replay the first-person intro", !secondIntro[0] && !SummonReveal.introActive());
            onServerPlayer(Allies::dismissAll);
        });
    }

    private void ariseStagingPreviewTake(String name, String species, boolean observer) {
        AriseStaging staging = AriseStaging.of(species);
        double width = SoulSpecies.type(species).map(type -> (double) type.getWidth()).orElse(1.0);
        float height = SoulSpecies.type(species).map(EntityType::getHeight).orElse(2.0f);
        Vec3 start = WITHER_SPOT.add(0, 0, -(width / 2 + staging.readyMargin() + 1.5));
        Vec3 ready = WITHER_SPOT.add(0, 0, -(width / 2 + staging.readyMargin()));
        Vec3 end = WITHER_SPOT.add(0, 0, -(width / 2 + staging.contactMargin()));
        int delay = AriseCinematics.walkDelay(start.subtract(staging.kneel() ? end : ready).horizontalDistance());
        boolean[] arrived = {false};
        script.step("position player for " + name, () -> {
            minecraft().options.setCameraType(CameraType.FIRST_PERSON);
            onServerPlayer(player -> player.connection.teleport(start.x, start.y, start.z, 0, SOUL_MOB_PITCH));
        }, () -> player().position().subtract(start).horizontalDistance() < 0.2 && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
        if (observer) {
            script.then("place observer for " + name, () -> {
                if (staging.kneel()) {
                    ariseObserver(3.1, -1.5, 1.15, 0.80, -1.1);
                } else {
                    ariseObserver(6.2, -2.8, Math.max(1.9, height * 0.52), Math.max(1.5, height * 0.45), -2.4);
                }
            });
        }
        startAriseRecording(name);
        script.then("start staged preview for " + name, () -> {
            long now = ClientSouls.gameTime();
            var window = new SoulPayloads.ExtractionPrompt(now + 400, 3, 3);
            BossCorpses.accept(new SoulPayloads.BossCorpse(species, WITHER_SPOT, 180f, window, now, 400));
            AriseScene.start(new SoulPayloads.AriseCinematic(player().getId(), species, WITHER_SPOT, ready, end,
                    SoulBook.DEFAULT_COLOR, true, delay));
        });
        script.waitFor("the cinematic of " + name + " ends", () -> {
            if (!arrived[0] && script.ticks() >= AriseCinematics.SUCCESS_EXIT_TICK + delay) {
                arrived[0] = true;
                onServerPlayer(player -> player.connection.teleport(end.x, end.y, end.z,
                        AriseCinematics.yawToward(end, WITHER_SPOT), 0));
            }
            return !AriseScene.active() && script.ticks() >= ARISE_HOLD_TICKS;
        }, ARISE_TICKS);
        script.pause("hold last frame of " + name, ARISE_HOLD_TICKS);
        stopAriseRecording(name);
        script.then("clean up staged preview for " + name, () -> {
            BossCorpses.accept(SoulPayloads.BossCorpse.gone(WITHER_SPOT));
            if (observer) {
                restoreAriseCamera();
            }
        });
    }

    private void ariseBossTakeWithAudio(String name, String boss, double chance, Vec3 start, float yaw, ResourceLocation expectedSound,
                                        ResourceLocation expectedResistSound) {
        long[] startedAt = {-1};
        long[] touchTick = {-1};
        long[] resistTick = {-1};
        float[] minAmbient = {1};
        float[] minMusic = {1};
        float[] minPlayers = {1};
        SoundEventListener listener = (sound, events, range) -> {
            if (startedAt[0] < 0) {
                return;
            }
            if (expectedSound.equals(sound.getLocation()) && touchTick[0] < 0) {
                touchTick[0] = ClientSouls.gameTime() - startedAt[0];
            }
            if (expectedResistSound != null && expectedResistSound.equals(sound.getLocation()) && resistTick[0] < 0) {
                resistTick[0] = ClientSouls.gameTime() - startedAt[0];
            }
        };
        bringAriseBoss(name, boss, start, yaw);
        startAriseRecording(name);
        openAriseWindow(name, boss, CORPSE_SHOW_TICKS);
        script.then("listen for touch sound of " + name, () -> minecraft().getSoundManager().addListener(listener));
        startArise(name, chance);
        script.then("record start tick of " + name, () -> startedAt[0] = ClientSouls.gameTime());
        script.waitFor("the cinematic of " + name + " ends", () -> {
            minAmbient[0] = Math.min(minAmbient[0], AriseScene.soundScale(SoundSource.AMBIENT));
            minMusic[0] = Math.min(minMusic[0], AriseScene.soundScale(SoundSource.MUSIC));
            minPlayers[0] = Math.min(minPlayers[0], AriseScene.soundScale(SoundSource.PLAYERS));
            return !AriseScene.active() && script.ticks() >= ARISE_HOLD_TICKS;
        }, ARISE_TICKS);
        script.then("verify touch sound and pre-contact hush for " + name, () -> {
            minecraft().getSoundManager().removeListener(listener);
            script.expect("touch sound " + expectedSound + " played near contact in " + name + " (tick " + touchTick[0] + ")",
                    touchTick[0] >= 85 && touchTick[0] <= 190);
            if (expectedResistSound != null) {
                script.expect("resist sound " + expectedResistSound + " played after contact in " + name + " (tick " + resistTick[0] + ")",
                        resistTick[0] > touchTick[0] && resistTick[0] <= touchTick[0] + 45);
            }
            script.expect("ambient and music hushed before contact in " + name + " (ambient=" + minAmbient[0] + ", music=" + minMusic[0] + ")",
                    minAmbient[0] < 0.35f && minMusic[0] < 0.35f && minPlayers[0] == 1f);
            script.expect("ambient and music volume restored after " + name,
                    AriseScene.soundScale(SoundSource.AMBIENT) == 1f && AriseScene.soundScale(SoundSource.MUSIC) == 1f);
        });
        script.pause("hold the last frame of " + name, ARISE_HOLD_TICKS);
        stopAriseRecording(name);
    }

    private void startAriseRecording(String name) {
        script.then("start recording " + name, () -> QaVideo.start(name));
    }

    private void stopAriseRecording(String name) {
        script.then("stop recording " + name, () -> script.expect("the video " + name + " was written", QaVideo.stop()));
    }

    private void finishArise(String name) {
        script.waitFor("the cinematic of " + name + " ends", () -> !AriseScene.active() && script.ticks() >= ARISE_HOLD_TICKS, ARISE_TICKS);
    }

    private void bringAriseWither(String name) {
        bringAriseWither(name, STAGE, SOUL_MOB_PITCH);
    }

    private void bringAriseWither(String name, Vec3 start, float yaw) {
        bringAriseBoss(name, WITHER, start, yaw);
    }

    private void bringAriseBoss(String name, String boss, Vec3 start, float yaw) {
        script.step("bring " + boss + " to the stage for " + name, () -> onServerPlayer(player -> {
                    player.connection.teleport(start.x, start.y, start.z, yaw, SOUL_MOB_PITCH);
                    spawn(player, boss, WITHER_SPOT).filter(Mob.class::isInstance).map(Mob.class::cast)
                            .ifPresent(mob -> mob.setNoAi(true));
                }),
                () -> clientEntity(boss).isPresent() && script.ticks() >= SETTLE_TICKS, SERVER_ANSWER_TICKS);
    }

    private void openAriseWindow(String name) {
        openAriseWindow(name, CORPSE_SHOW_TICKS);
    }

    private void openAriseWindow(String name, int previewTicks) {
        openAriseWindow(name, WITHER, previewTicks);
    }

    private void openAriseWindow(String name, String boss, int previewTicks) {
        script.step("kill " + boss + " for " + name, () -> onServerPlayer(player -> killNear(player, boss)),
                () -> ClientSouls.prompt().attemptsLeft() > 0 && script.ticks() >= previewTicks, SERVER_ANSWER_TICKS);
    }

    private void startArise(String name, double chance) {
        script.step("raise the wither for " + name, () -> onServerPlayer(player -> raiseWithChance(player, chance)),
                AriseScene::active, ARISE_START_TICKS);
    }

    private void prepareStage(int pitch) {
        minecraft().setScreen(null);
        minecraft().options.hideGui = false;
        command("difficulty easy");
        command("time set noon");
        command("weather clear");
        command("gamerule doMobSpawning false");
        command("gamerule sendCommandFeedback false");
        command("gamerule announceAdvancements false");
        command("tp @s " + STAGE.x + " " + STAGE.y + " " + STAGE.z + " 0 " + pitch);
        onServerPlayer(player -> {
            player.setData(ModAttachments.CLASSES, new ClassProgress(0, List.of(), List.of(ClassRequests.SUMMONER),
                    List.of(ClassRequests.SUMMONER), Map.of(), Map.of(), Map.of()));
            ClassRequests.sendSync(player);
        });
    }

    private void soulMobShot(String name, Vec3 spot) {
        script.step("hold the " + SOUL_MOB + " ally for " + name, () -> onServerPlayer(player -> {
            minecraft().execute(() -> minecraft().gui.getChat().clearMessages(false));
            player.connection.teleport(STAGE.x, STAGE.y, STAGE.z, 0, SOUL_MOB_PITCH);
            holdAllies(player, spot);
        }), () -> {
            onServerPlayer(player -> holdAllies(player, spot));
            return script.ticks() >= STAGE_SETTLE_TICKS;
        }, 2 * STAGE_SETTLE_TICKS);
        script.then("capture " + name, () -> capture(name));
    }

    private static void holdAllies(ServerPlayer player, Vec3 spot) {
        Allies.of(player).forEach(ally -> {
            place(ally, spot);
            ally.setTarget(null);
            ally.getNavigation().stop();
        });
    }

    private static Optional<Mob> clientSoulMob() {
        return StreamSupport.stream(minecraft().level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity instanceof Mob && entity.isAlive() && SoulSpecies.key(entity.getType()).equals(SOUL_MOB))
                .map(Mob.class::cast).findFirst();
    }

    private void checkSoulAnimation(String gesture) {
        script.expect(gesture + " spawned a live soul sigil on the client",
                StreamSupport.stream(minecraft().level.entitiesForRendering().spliterator(), false)
                        .anyMatch(entity -> entity instanceof SoulSigil sigil && sigil.isAlive()
                                && sigil.tickCount < SoulSigil.LIFETIME_TICKS));
        if (ModList.get().isLoaded("playeranimator")) {
            Object stack = Reflection.callStatic("dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess",
                    "getPlayerAnimLayer", player());
            script.expect("playerAnimator is playing " + gesture,
                    Boolean.TRUE.equals(Reflection.call(stack, "isActive")));
        }
    }

    private void timedShot(String name, int afterTicks) {
        script.pause("let " + name + " play", afterTicks);
        script.then("capture " + name, () -> capture(name));
    }

    private void stageShot(String name) {
        script.step("put the allies back on the stage for " + name, () -> onServerPlayer(player -> {
            minecraft().execute(() -> minecraft().gui.getChat().clearMessages(false));
            player.connection.teleport(STAGE.x, STAGE.y, STAGE.z, 0, STAGE_PITCH);
            Allies.of(player).forEach(ally -> {
                place(ally, ally instanceof Skeleton ? SKELETON_SPOT : ZOMBIE_SPOT);
                ally.getNavigation().stop();
            });
        }), () -> script.ticks() >= STAGE_SETTLE_TICKS, 2 * STAGE_SETTLE_TICKS);
        script.then("capture " + name, () -> capture(name));
    }

    private static boolean selected(String species) {
        return ClientSouls.book().flatMap(SoulBook::selected).filter(species::equals).isPresent();
    }

    private static void place(Mob mob, Vec3 spot) {
        mob.moveTo(spot.x, spot.y, spot.z, FACING_THE_CAMERA, 0);
        mob.setYHeadRot(FACING_THE_CAMERA);
        mob.setYBodyRot(FACING_THE_CAMERA);
    }

    private static <T extends Mob> Optional<T> clientMob(Class<T> type) {
        return StreamSupport.stream(minecraft().level.entitiesForRendering().spliterator(), false)
                .filter(type::isInstance).map(type::cast).filter(LivingEntity::isAlive)
                .filter(mob -> mob.distanceTo(player()) < ALLY_SEARCH_RADIUS).findFirst();
    }
}
