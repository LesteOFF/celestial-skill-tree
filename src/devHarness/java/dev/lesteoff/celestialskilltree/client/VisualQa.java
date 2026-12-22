package dev.lesteoff.celestialskilltree.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.compat.astralsorcery.AstralSorceryCompat;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SignService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class VisualQa {
    private static final boolean ENABLED = Boolean.getBoolean("celestialskilltree.visualqa");
    private static final boolean GALLERY = Boolean.getBoolean("celestialskilltree.gallery");
    private static final boolean MEDIA = Boolean.getBoolean("celestialskilltree.media");
    private static final String REPORT_FILE = "celestialskilltree_qa_ingame.txt";
    private static final String GALLERY_REPORT_FILE = "celestialskilltree_gallery.txt";
    private static final String SHOT_PREFIX = "celestialskilltree_qa_";
    private static final String GALLERY_PREFIX = "gallery_";
    private static final String PNG = ".png";
    private static final int OPEN_TICKS = 4;
    private static final int FRAME_TICKS = 60;
    private static final double CLASS_LIST_MIN_ZOOM = 0.39;
    private static final int SYNC_TICKS = 400;
    private static final int FIXTURE_POINT_CAP = 10_000;
    private static final float FIXTURE_XP_PROGRESS = 0.4f;
    private static final Payloads.Economy FIXTURE_ECONOMY = new Payloads.Economy(100, 120, true, true, false, false);
    private static final Resolution HD = new Resolution(1280, 720, 2);
    private static final Resolution ULTRAWIDE = new Resolution(2560, 1080, 3);
    static final Resolution GALLERY_RESOLUTION = new Resolution(1920, 1080, 3);
    private static final Resolution BANNER_RESOLUTION = new Resolution(1920, 540, 3);
    private static final double BANNER_ZOOM_FACTOR = 2.1;
    private static final List<Resolution> OVERVIEWS = List.of(new Resolution(1000, 563, 2), new Resolution(1000, 563, 3),
            HD, new Resolution(1280, 720, 3), new Resolution(1920, 1080, 2), new Resolution(1920, 1080, 3));
    private static final List<Edge> SCREEN_EDGES = List.of(new Edge("left", 0.03, 0.5), new Edge("right", 0.97, 0.5),
            new Edge("top", 0.5, 0.16), new Edge("bottom", 0.5, 0.9));

    record Resolution(int width, int height, int guiScale) {
        String size() {
            return width + "x" + height;
        }
    }

    private record Edge(String name, double widthFraction, double heightFraction) {
    }

    private enum Look {
        NORMAL, REDUCED_MOTION, HIGH_CONTRAST, DETAILED
    }

    private enum Fixture {
        FRESH(0, 24),
        FOCUSED(60, 24, "guardian/hub", "guardian/bastion", "guardian/warden", "guardian/gatekeeper", "guardian/shield_drill"),
        HYBRID(110, 24, "duelist/hub", "duelist/swift_hands", "duelist/parry_and_return", "berserker/hub", "berserker/rising_rage",
                "berserker/battle_cry"),
        CONFLICT(40, 24, "duelist/hub", "duelist/swift_hands"),
        INSUFFICIENT(14, 3, "marksman/hub", "marksman/eagle_eye"),
        BLACK_HOLE(60, 24, "berserker/hub", BLACK_HOLE_SKILL);

        private final int points;
        private final int level;
        private final List<String> skills;

        Fixture(int points, int level, String... skills) {
            this.points = points;
            this.level = level;
            this.skills = List.of(skills);
        }

        PlayerSkillState build() {
            PlayerSkillState state = new PlayerSkillState();
            LedgerService.grant(state, points, FIXTURE_POINT_CAP, true);
            skills.forEach(skill -> learn(state, id(skill)));
            return state;
        }

        private static void learn(PlayerSkillState state, String skillId) {
            if (state.startingRoot().isEmpty()) {
                AllocationService.confirm(graph, state, List.of(skillId));
                return;
            }
            PathFinder.route(graph, state, List.of(), skillId).filter(PathFinder.Route::valid)
                    .ifPresent(route -> AllocationService.confirm(graph, state, route.newNodes()));
        }
    }

    private record Shot(String name, Resolution resolution, Fixture fixture, Look look, Consumer<SkillTreeScreen> frame) {
        Shot(String name, Fixture fixture, Consumer<SkillTreeScreen> frame) {
            this(name + "_" + HD.size(), HD, fixture, Look.NORMAL, frame);
        }

        static Shot gallery(String name, Fixture fixture, Consumer<SkillTreeScreen> frame) {
            return new Shot(name, GALLERY_RESOLUTION, fixture, Look.NORMAL, frame);
        }
    }

    private static final List<String> ASTRAL_NODES = List.of("arcanist/starborn", "guardian/armaras_bulwark", "marksman/radiant_sight",
            "arcanist/illuminated_draughts", "guardian/resonant_aegis", "marksman/guiding_star");
    private static final List<String> ASTRAL_THEMES = List.of("arcanist/starlight_lore", "guardian/starlit_plating", "marksman/bootes_hunt");
    private static final double ASTRAL_KEYSTONE_ZOOM = 1.1;
    private static final String BLACK_HOLE_SKILL = "berserker/eye_of_the_storm";
    private static final double BLACK_HOLE_ZOOM = 1.3;

    private static QaScript script;
    private static SkillGraphSnapshot graph;
    private static Optional<String> liveSign = Optional.empty();

    private VisualQa() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ENABLED && !GALLERY && !MEDIA && !ShortQa.ENABLED) {
            return;
        }
        if (script == null) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.getOverlay() != null || minecraft.screen == null) {
                return;
            }
            script = ShortQa.ENABLED ? ShortQa.plan() : MEDIA ? MediaQa.plan() : GALLERY ? galleryPlan() : plan();
        }
        script.tick();
    }

    private static QaScript plan() {
        QaScript qa = new QaScript("Visual QA", REPORT_FILE, InWorldQa::situation);
        QaCategory.checkRequested(qa);
        InWorldQa world = new InWorldQa(qa);
        world.enterWorld();
        QaCategory.TREE.includeInOwnFolder(qa, () -> {
            qa.then("check the fixture builds", () -> checkFixtures(qa));
            shots().forEach(shot -> addShot(qa, SHOT_PREFIX, shot));
            addClasslessTooltipShot(qa);
            addClassListShot(qa);
            addTreeSwapSteps(qa);
            addStartViewShot(qa);
            addScrolledStatsShot(qa);
            addPendingStatsShot(qa);
            qa.saveInto("legendary");
            LegendaryQa.addShots(qa);
            qa.step("return to the live build", VisualQa::leaveFixtures, InWorldQa::joined, SYNC_TICKS);
        });
        world.addScenario();
        return qa;
    }

    private static QaScript galleryPlan() {
        QaScript qa = new QaScript("Gallery", GALLERY_REPORT_FILE, InWorldQa::situation);
        QaCategory.checkRequested(qa);
        InWorldQa world = new InWorldQa(qa, GALLERY_PREFIX, PNG);
        qa.saveInto("gallery");
        world.enterWorld();
        QaCategory.TREE.include(() -> addGalleryTreeShots(qa));
        qa.step("return to the live build without the HUD", VisualQa::enterGalleryWorld, InWorldQa::joined, SYNC_TICKS);
        QaCategory.SKY.include(world::addSkySteps);
        QaCategory.SHOWCASE.include(world::addShowcaseSteps);
        if (AstralSorceryCompat.isLoaded()) {
            QaCategory.ASTRAL.include(world::addAstralSteps);
        }
        return qa;
    }

    private static void addGalleryTreeShots(QaScript qa) {
        qa.then("remember the birth sign", () -> liveSign = ClientSkillState.state().flatMap(PlayerSkillState::sign));
        qa.then("check the fixture builds", () -> checkFixtures(qa));
        if (AstralSorceryCompat.isLoaded()) {
            qa.then("find the Astral Sorcery minor skills", () -> ASTRAL_THEMES.forEach(theme -> qa.expect("the tree has minor skills of " + theme,
                    graph.nodes().keySet().stream().anyMatch(nodeId -> nodeId.startsWith(id(theme) + "_")))));
        }
        galleryShots().forEach(shot -> addShot(qa, GALLERY_PREFIX, shot));
    }

    private static void enterGalleryWorld() {
        leaveFixtures();
        resize(GALLERY_RESOLUTION);
        Minecraft.getInstance().options.hideGui = true;
    }

    private static void checkFixtures(QaScript qa) {
        graph = ClientSkillState.graph().orElseThrow();
        for (Fixture fixture : Fixture.values()) {
            PlayerSkillState state = fixture.build();
            fixture.skills.forEach(skill -> qa.expect("fixture " + fixture + " learns " + skill, state.isAllocated(id(skill))));
        }
    }

    private static void addShot(QaScript qa, String prefix, Shot shot) {
        openAndFrame(qa, shot);
        qa.then("capture " + shot.name(), () -> qa.capture(prefix + shot.name() + PNG));
    }

    private static void openAndFrame(QaScript qa, Shot shot) {
        qa.step("open " + shot.name(), () -> open(shot), () -> qa.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        qa.step("frame " + shot.name(), () -> shot.frame().accept(screen()), () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
    }

    private static void addClassListShot(QaScript qa) {
        Shot shot = new Shot("class_list", Fixture.HYBRID, screen -> {
            TreeScreenQa.fit(screen);
            TreeScreenQa.openClassList(screen);
        });
        qa.step("open class_list", () -> open(shot), () -> qa.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        qa.step("frame class_list", () -> shot.frame().accept(screen()), () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
        qa.step("pick a class in the list", () -> TreeScreenQa.pickSecondClass(screen()), () -> qa.ticks() >= FRAME_TICKS,
                2 * FRAME_TICKS);
        qa.then("the camera flies in to the picked class", () -> qa.expect("the camera zooms in on the picked class",
                TreeScreenQa.view(screen()).zoom() >= CLASS_LIST_MIN_ZOOM));
        qa.then("capture class_list", () -> qa.capture(SHOT_PREFIX + "class_list_" + HD.size() + PNG));
    }

    private static void addClasslessTooltipShot(QaScript qa) {
        String classId = id("classless_preview_class");
        String rootId = id("classless_preview_root");
        String freeId = id("classless_preview_free");
        qa.step("open tree_classless_tooltip", () -> openClasslessTooltip(classId, rootId, freeId),
                () -> qa.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        qa.step("frame tree_classless_tooltip", () -> {
            TreeScreenQa.zoom(screen(), 1.2, freeId);
            TreeScreenQa.hover(screen(), freeId);
        }, () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
        qa.then("capture tree_classless_tooltip", () -> qa.capture(SHOT_PREFIX + "tree_classless_tooltip_" + HD.size() + PNG));
        qa.then("restore normal graph after classless tooltip", () ->
                ClientSkillState.loadFixture(graph, Fixture.FRESH.build(), FIXTURE_ECONOMY, Fixture.FRESH.level, FIXTURE_XP_PROGRESS));
    }

    private static void addTreeSwapSteps(QaScript qa) {
        String hub = id("duelist/hub");
        openAndFrame(qa, new Shot("tree_swap", Fixture.FRESH, TreeScreenQa::hoverNothing));
        qa.step("ask about the dependents", () -> qa.expect("removing a skill others need asks first",
                TreeScreenQa.askToRemoveWithDependents(screen(), hub, graph.neighbours(hub).getFirst())), () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
        qa.step("the tree changes with the question open", () -> ClientSkillState.loadFixture(treeWithoutClasses(), new PlayerSkillState(),
                FIXTURE_ECONOMY, Fixture.FRESH.level, FIXTURE_XP_PROGRESS), () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
        qa.then("the question closes", () -> qa.expect("the question closes with the old tree", !TreeScreenQa.asksAboutDependents(screen())));
        qa.step("hover the empty class list", () -> TreeScreenQa.hoverFirstClass(screen()), () -> qa.ticks() >= FRAME_TICKS, 2 * FRAME_TICKS);
        qa.then("the empty class list is drawn", () -> qa.expect("the mouse rests on the empty list", TreeScreenQa.isHoveringClassList(screen())));
        qa.then("capture empty_class_list", () -> qa.capture(SHOT_PREFIX + "empty_class_list_" + HD.size() + PNG));
        qa.then("restore normal graph after the tree swap", () ->
                ClientSkillState.loadFixture(graph, Fixture.FRESH.build(), FIXTURE_ECONOMY, Fixture.FRESH.level, FIXTURE_XP_PROGRESS));
    }

    private static SkillGraphSnapshot treeWithoutClasses() {
        HandTree.HandNode root = new HandTree.HandNode(id("lonely_root"), "root", Optional.empty(), new Vec2(0.0, 0.0),
                "Origin", "Root node", "celestialskilltree:textures/skill_icons/armor.png", 1, 1,
                new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0,
                new JsonObject(), Optional.empty());
        HandTree tree = new HandTree(HandTree.VERSION, List.of(), List.of(root), List.of(), List.of(), Optional.empty());
        ValidationReport report = new ValidationReport();
        return HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report).orElseThrow(() -> new IllegalStateException(report.errors().toString()));
    }

    private static void openClasslessTooltip(String classId, String rootId, String freeId) {
        HandTree.HandClass previewClass = new HandTree.HandClass(classId, "Preview", 0xFF336699,
                "celestialskilltree:textures/skill_icons/armor.png");
        HandTree.HandNode rootNode = new HandTree.HandNode(rootId, "root", Optional.of(classId), new Vec2(0.0, 0.0),
                "Origin", "Root node", "celestialskilltree:textures/skill_icons/armor.png", 1, 1,
                new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0,
                new JsonObject(), Optional.empty());
        HandTree.HandNode freeNode = new HandTree.HandNode(freeId, "minor", Optional.empty(), new Vec2(72.0, 0.0),
                "Wandering Spark", "Unbound by any class", "celestialskilltree:textures/skill_icons/big_heart.png", 3, 1,
                new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0,
                new JsonObject(), Optional.empty());
        HandTree tree = new HandTree(HandTree.VERSION, List.of(previewClass), List.of(rootNode, freeNode),
                List.of(new HandTree.HandLink(rootId, freeId, "path", List.of(), false)), List.of(), Optional.empty());
        ValidationReport report = new ValidationReport();
        SkillGraphSnapshot classlessGraph = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report).orElseThrow();
        PlayerSkillState classlessState = new PlayerSkillState();
        LedgerService.grant(classlessState, 10, FIXTURE_POINT_CAP, true);
        AllocationService.confirm(classlessGraph, classlessState, List.of(rootId));

        resize(HD);
        ClientConfig.REDUCED_MOTION.set(false);
        ClientConfig.HIGH_CONTRAST.set(false);
        ClientConfig.DETAILED_TOOLTIPS.set(false);
        ClientSkillState.loadFixture(classlessGraph, classlessState, FIXTURE_ECONOMY, 24, FIXTURE_XP_PROGRESS);
        hideTutorial();
        Minecraft.getInstance().setScreen(new SkillTreeScreen());
    }

    private static void addStartViewShot(QaScript qa) {
        String classId = id("start_view_preview_class");
        String rootId = id("start_view_preview_root");
        String targetId = id("start_view_preview_target");
        qa.step("open tree_start_view", () -> openStartView(classId, rootId, targetId),
                () -> qa.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        qa.then("verify tree_start_view camera center", () -> {
            TreeScreenQa.View view = TreeScreenQa.view(screen());
            qa.expect("tree_start_view opens centered X on 180", Math.abs(view.x() - 180.0) < 2.0);
            qa.expect("tree_start_view opens centered Y on -90", Math.abs(view.y() + 90.0) < 2.0);
        });
        qa.then("capture tree_start_view", () -> qa.capture(SHOT_PREFIX + "tree_start_view_" + HD.size() + PNG));
        qa.then("restore normal graph after start_view", () ->
                ClientSkillState.loadFixture(graph, Fixture.FRESH.build(), FIXTURE_ECONOMY, Fixture.FRESH.level, FIXTURE_XP_PROGRESS));
    }

    private static void openStartView(String classId, String rootId, String targetId) {
        HandTree.HandClass previewClass = new HandTree.HandClass(classId, "Preview", 0xFF336699,
                "celestialskilltree:textures/skill_icons/armor.png");
        HandTree.HandNode rootNode = new HandTree.HandNode(rootId, "root", Optional.of(classId), new Vec2(0.0, 0.0),
                "Origin", "Root node", "celestialskilltree:textures/skill_icons/armor.png", 1, 1,
                new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0,
                new JsonObject(), Optional.empty());
        HandTree.HandNode targetNode = new HandTree.HandNode(targetId, "minor", Optional.of(classId), new Vec2(180.0, -90.0),
                "Distant Focus", "Opening focus", "celestialskilltree:textures/skill_icons/big_heart.png", 1, 1,
                new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0,
                new JsonObject(), Optional.empty());
        HandTree tree = new HandTree(HandTree.VERSION, List.of(previewClass), List.of(rootNode, targetNode),
                List.of(new HandTree.HandLink(rootId, targetId, "path", List.of(), false)), List.of(), Optional.of(targetId));
        ValidationReport report = new ValidationReport();
        SkillGraphSnapshot startViewGraph = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report).orElseThrow();
        PlayerSkillState startViewState = new PlayerSkillState();
        LedgerService.grant(startViewState, 10, FIXTURE_POINT_CAP, true);

        resize(HD);
        ClientConfig.REDUCED_MOTION.set(false);
        ClientConfig.HIGH_CONTRAST.set(false);
        ClientConfig.DETAILED_TOOLTIPS.set(false);
        ClientSkillState.loadFixture(startViewGraph, startViewState, FIXTURE_ECONOMY, 24, FIXTURE_XP_PROGRESS);
        hideTutorial();
        Minecraft.getInstance().setScreen(new SkillTreeScreen());
    }

    private static void addScrolledStatsShot(QaScript qa) {
        Shot shot = new Shot("stats_scrolled", Fixture.HYBRID, VisualQa::showStats);
        openAndFrame(qa, shot);
        qa.then("drag the stats scrollbar", () -> qa.expect("the stats sheet scrolls to its end by its scrollbar",
                TreeScreenQa.dragStatsScrollbarToEnd(screen())));
        qa.then("check the active effects", () -> {
            List<String> names = TreeScreenQa.statsEffectNames(screen());
            qa.expect("each active effect is listed once", names.stream().distinct().count(), names.size());
        });
        qa.pause("let the scrolled sheet draw", OPEN_TICKS);
        qa.then("capture " + shot.name(), () -> qa.capture(SHOT_PREFIX + shot.name() + PNG));
    }

    private static void addPendingStatsShot(QaScript qa) {
        Shot shot = new Shot("stats_pending", Fixture.HYBRID, screen -> {
            pendingRoute(screen);
            TreeScreenQa.showStats(screen);
        });
        openAndFrame(qa, shot);
        qa.then("check the points of the stats sheet", () -> {
            List<Integer> points = TreeScreenQa.statsPoints(screen());
            int total = points.get(0);
            int free = points.get(2);
            qa.expect("total points = spent + to spend + free", total, points.get(1) + free + points.get(3));
            qa.expect("free points match the points left under the tree", TreeScreenQa.pointsLeftAfterSelection(screen()), free);
        });
        qa.then("capture " + shot.name(), () -> qa.capture(SHOT_PREFIX + shot.name() + PNG));
        qa.then("hover a cut stat name", () -> qa.expect("a cut stat name can be hovered", TreeScreenQa.hoverCutStatName(screen())));
        qa.pause("let the full name draw", OPEN_TICKS);
        qa.then("capture stats_full_name", () -> qa.capture(SHOT_PREFIX + "stats_full_name" + PNG));
    }

    private static void showStats(SkillTreeScreen screen) {
        TreeScreenQa.fit(screen);
        TreeScreenQa.setup(screen, List.of(), true, false);
    }

    private static void open(Shot shot) {
        resize(shot.resolution());
        ClientConfig.REDUCED_MOTION.set(shot.look() == Look.REDUCED_MOTION);
        ClientConfig.HIGH_CONTRAST.set(shot.look() == Look.HIGH_CONTRAST);
        ClientConfig.DETAILED_TOOLTIPS.set(shot.look() == Look.DETAILED);
        ClientSkillState.loadFixture(graph, shot.fixture().build(), FIXTURE_ECONOMY, shot.fixture().level, FIXTURE_XP_PROGRESS);
        hideTutorial();
        Minecraft.getInstance().setScreen(new SkillTreeScreen());
    }

    static void hideTutorial() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getTutorial().setStep(TutorialSteps.NONE);
        minecraft.getToasts().clear();
    }

    static void resize(Resolution resolution) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getWindow().getWidth() != resolution.width() || minecraft.getWindow().getHeight() != resolution.height()) {
            minecraft.getWindow().setWindowed(resolution.width(), resolution.height());
        }
        minecraft.options.guiScale().set(resolution.guiScale());
        minecraft.resizeDisplay();
    }

    private static void leaveFixtures() {
        Minecraft.getInstance().setScreen(null);
        ClientConfig.REDUCED_MOTION.set(false);
        ClientConfig.HIGH_CONTRAST.set(false);
        ClientConfig.DETAILED_TOOLTIPS.set(false);
        resize(HD);
        ClientSkillState.reset();
        PacketDistributor.sendToServer(new Payloads.RequestSync(""));
    }

    private static SkillTreeScreen screen() {
        return (SkillTreeScreen) Minecraft.getInstance().screen;
    }

    private static String firstMinorOf(String theme) {
        String prefix = id(theme) + "_";
        return graph.nodes().keySet().stream().filter(nodeId -> nodeId.startsWith(prefix)).sorted().findFirst()
                .map(nodeId -> nodeId.substring(CelestialSkillTree.MODID.length() + 1)).orElse(theme);
    }

    private static String id(String path) {
        return CelestialSkillTree.MODID + ":" + path;
    }

    private static String inTree(String path) {
        script.expect("the tree has " + path, graph.contains(id(path)));
        return id(path);
    }

    private static void select(SkillTreeScreen screen, String targetPath) {
        PlayerSkillState state = ClientSkillState.state().orElseThrow();
        List<String> route = PathFinder.route(graph, state, List.of(), inTree(targetPath)).map(PathFinder.Route::newNodes).orElse(List.of());
        script.expect("a route to " + targetPath + " is selected", !route.isEmpty());
        TreeScreenQa.setup(screen, route, false, false);
    }

    private static void hover(SkillTreeScreen screen, double zoom, String path) {
        TreeScreenQa.zoom(screen, zoom, path);
        TreeScreenQa.hover(screen, inTree(path));
    }

    private static void hoverBoostedNeighbour(SkillTreeScreen screen) {
        PlayerSkillState state = ClientSkillState.state().orElseThrow();
        Optional<String> boosted = graph.neighbours(inTree(BLACK_HOLE_SKILL)).stream().filter(state::isAllocated).findFirst();
        script.expect("the black hole boosts a learned neighbour", boosted.isPresent());
        boosted.ifPresent(id -> {
            TreeScreenQa.zoom(screen, BLACK_HOLE_ZOOM, id);
            TreeScreenQa.hover(screen, id);
        });
    }

    private static List<Shot> shots() {
        List<Shot> shots = new ArrayList<>();
        OVERVIEWS.forEach(resolution -> shots.add(new Shot("overview_" + resolution.size() + "_gui" + resolution.guiScale(), resolution,
                Fixture.HYBRID, Look.NORMAL, TreeScreenQa::fit)));
        shots.add(new Shot("fresh_character", Fixture.FRESH, TreeScreenQa::fit));
        shots.add(new Shot("help_panel", Fixture.HYBRID, TreeScreenQa::showHelp));
        shots.add(new Shot("focused_guardian", Fixture.FOCUSED, screen -> TreeScreenQa.zoom(screen, 1.1, "guardian/hub")));
        shots.add(new Shot("hybrid_closeup", Fixture.HYBRID, VisualQa::hybridCloseup));
        shots.add(new Shot("pending_changes", Fixture.HYBRID, VisualQa::pendingRoute));
        shots.add(new Shot("route_preview_tooltip", Fixture.HYBRID, VisualQa::routePreviewTooltip));
        shots.add(new Shot("conflict_tooltip", Fixture.CONFLICT, VisualQa::conflictTooltip));
        shots.add(new Shot("insufficient_points", Fixture.INSUFFICIENT, screen -> {
            select(screen, "marksman/long_shot");
            hover(screen, 1.2, "marksman/nocking_point");
        }));
        shots.add(new Shot("stats_panel", Fixture.HYBRID, VisualQa::showStats));
        shots.add(new Shot("black_hole_tooltip", Fixture.BLACK_HOLE, VisualQa::blackHoleTooltip));
        shots.add(new Shot("boosted_tooltip", Fixture.BLACK_HOLE, VisualQa::hoverBoostedNeighbour));
        shots.add(new Shot("black_hole_available_tooltip", Fixture.HYBRID, screen -> hover(screen, BLACK_HOLE_ZOOM, BLACK_HOLE_SKILL)));
        shots.add(new Shot("portal_tooltip", Fixture.HYBRID, VisualQa::portalTooltip));
        shots.add(new Shot("reset_panel", Fixture.HYBRID, screen -> {
            TreeScreenQa.fit(screen);
            TreeScreenQa.setup(screen, List.of(), false, true);
        }));
        shots.add(new Shot("refund_panel", Fixture.FOCUSED, screen -> {
            String nextToHub = ClientSkillState.state().orElseThrow().orderedAllocations().get(1).nodeId();
            TreeScreenQa.zoom(screen, 1.1, nextToHub);
            TreeScreenQa.refund(screen, nextToHub);
        }));
        SCREEN_EDGES.forEach(edge -> shots.add(new Shot("tooltip_edge_" + edge.name(), Fixture.HYBRID, screen -> {
            TreeScreenQa.zoom(screen, 1.0, "duelist/en_garde");
            TreeScreenQa.hoverAt(screen, inTree("duelist/en_garde"), edge.widthFraction(), edge.heightFraction());
        })));
        shots.add(new Shot("reduced_motion_" + HD.size(), HD, Fixture.HYBRID, Look.REDUCED_MOTION, TreeScreenQa::fit));
        shots.add(new Shot("high_contrast_" + HD.size(), HD, Fixture.HYBRID, Look.HIGH_CONTRAST, TreeScreenQa::fit));
        shots.add(new Shot("ultrawide_" + ULTRAWIDE.size() + "_gui" + ULTRAWIDE.guiScale(), ULTRAWIDE, Fixture.HYBRID, Look.NORMAL,
                TreeScreenQa::fit));
        return shots;
    }

    private static List<Shot> galleryShots() {
        List<Shot> shots = new ArrayList<>(List.of(
                Shot.gallery("tree_overview", Fixture.HYBRID, TreeScreenQa::fit),
                Shot.gallery("tree_closeup", Fixture.HYBRID, VisualQa::hybridCloseup),
                Shot.gallery("tree_route", Fixture.HYBRID, VisualQa::pendingRoute),
                Shot.gallery("tree_keystone", Fixture.HYBRID, VisualQa::routePreviewTooltip),
                Shot.gallery("tree_exclusive_pair", Fixture.CONFLICT, VisualQa::conflictTooltip),
                Shot.gallery("tree_black_hole", Fixture.BLACK_HOLE, VisualQa::blackHoleTooltip),
                Shot.gallery("tree_gate", Fixture.HYBRID, VisualQa::portalTooltip),
                Shot.gallery("stats_panel", Fixture.HYBRID, screen -> {
                    pendingRoute(screen);
                    TreeScreenQa.showStats(screen);
                }),
                Shot.gallery("birth_sign", Fixture.HYBRID, VisualQa::birthChart),
                Shot.gallery("birth_sign_tooltip", Fixture.HYBRID, VisualQa::birthChartTooltip)));
        if (AstralSorceryCompat.isLoaded()) {
            ASTRAL_NODES.forEach(path -> shots.add(new Shot("astral_" + path.replace('/', '_'), GALLERY_RESOLUTION, Fixture.HYBRID,
                    Look.DETAILED, screen -> hover(screen, ASTRAL_KEYSTONE_ZOOM, path))));
            ASTRAL_THEMES.forEach(theme -> shots.add(new Shot("astral_minor_" + theme.replace('/', '_'), GALLERY_RESOLUTION, Fixture.HYBRID,
                    Look.DETAILED, screen -> hover(screen, ASTRAL_KEYSTONE_ZOOM, firstMinorOf(theme)))));
        }
        shots.add(new Shot("banner_tree", BANNER_RESOLUTION, Fixture.HYBRID, Look.NORMAL, VisualQa::bannerTree));
        return shots;
    }

    private static void bannerTree(SkillTreeScreen screen) {
        Minecraft.getInstance().options.hideGui = true;
        TreeScreenQa.fit(screen);
        TreeScreenQa.scaleZoom(screen, BANNER_ZOOM_FACTOR);
    }

    private static void birthChart(SkillTreeScreen screen) {
        restoreLiveSign();
        TreeScreenQa.openSign(screen);
    }

    private static void birthChartTooltip(SkillTreeScreen screen) {
        restoreLiveSign();
        liveSign.ifPresent(signId -> TreeScreenQa.openSignHovering(screen, signId));
    }

    private static void restoreLiveSign() {
        script.expect("the player has a birth sign", liveSign.isPresent());
        liveSign.ifPresent(signId -> SignService.set(ClientSkillState.state().orElseThrow(), signId));
    }

    private static void hybridCloseup(SkillTreeScreen screen) {
        TreeScreenQa.zoom(screen, 1.0, "duelist/hub");
    }

    private static void pendingRoute(SkillTreeScreen screen) {
        select(screen, "berserker/frenzy");
        TreeScreenQa.zoom(screen, 0.9, "berserker/frenzy");
    }

    private static void routePreviewTooltip(SkillTreeScreen screen) {
        hover(screen, 0.9, "berserker/juggernaut");
    }

    private static void conflictTooltip(SkillTreeScreen screen) {
        hover(screen, 1.4, "duelist/thousand_cuts");
    }

    private static void blackHoleTooltip(SkillTreeScreen screen) {
        hover(screen, BLACK_HOLE_ZOOM, BLACK_HOLE_SKILL);
    }

    private static void portalTooltip(SkillTreeScreen screen) {
        hover(screen, 0.6, "guardian/portal");
    }
}
