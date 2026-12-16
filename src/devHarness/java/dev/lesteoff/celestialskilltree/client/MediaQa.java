package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.datafixers.util.Pair;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.EditorDemo;
import dev.lesteoff.celestialskilltree.client.editor.EditorQa;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

final class MediaQa {
    private static final String REPORT_FILE = "celestialskilltree_media.txt";
    private static final String STILL_PREFIX = "media_";
    private static final String PNG = ".png";
    private static final long MEDIA_SEED = 20261205L;
    private static final int RENDER_DISTANCE = 12;
    private static final int FIELD_OF_VIEW = 85;
    private static final int SEARCH_RADIUS = 4000;
    private static final int SEARCH_STEP = 32;
    private static final int TERRAIN_TICKS = 200;
    private static final int SKY_FADE_TICKS = 160;
    private static final int STAR_FLIGHT_TICKS = 50;
    private static final int SHOWER_STARS = 6;
    private static final int SHOWER_FRAMES = 100;
    private static final int SPARKLE_FADE_TICKS = 80;
    private static final int STAR_EVERY_TICKS = 5;
    private static final int STARS_PER_CALL = 2;
    private static final int ECLIPSE_FRAMES = 80;
    private static final int ECLIPSE_FRAME_EVERY = 2;
    private static final int RECORD_TIMEOUT_TICKS = 400;
    private static final int MOB_SETTLE_TICKS = 30;
    private static final long MIDNIGHT = 18_000L;
    private static final long MORNING = 1_000L;
    private static final long DUSK = 13_000L;
    private static final double VILLAGE_BACKOFF = 28;
    private static final double VILLAGE_HEIGHT = 4;
    private static final float VILLAGE_PITCH = 0f;
    private static final int CLEAR_AHEAD = 10;
    private static final float EAST = -90f;
    private static final int MOB_BACKOFF = 10;
    private static final int MOB_SPACING = 4;
    private static final int MOBS_IN_FRONT = 3;
    private static final int STARTING_BUILD = 30;
    private static final int OPEN_TICKS = 20;
    private static final int CURSOR_SETTLE_TICKS = 2;
    private static final double START_ZOOM = 1.6;
    private static final int ZOOM_FRAMES = 150;
    private static final int HOLD_FRAMES = 30;
    private static final int ROUTE_POINTS = 300;
    private static final double ROUTE_ZOOM = 1.1;
    private static final int MIN_ROUTE_LENGTH = 3;
    private static final int ROUTE_FRAMES = 70;
    private static final int CONFIRM_AT_FRAME = 20;

    private final QaScript script;
    private TreeScreenQa.View zoomFrom;
    private TreeScreenQa.View zoomTo;
    private List<String> route = List.of();
    private static volatile BlockPos village = BlockPos.ZERO;

    private MediaQa(QaScript script) {
        this.script = script;
    }

    static QaScript plan() {
        QaScript qa = new QaScript("Media", REPORT_FILE, InWorldQa::situation);
        QaCategory.checkRequested(qa);
        new InWorldQa(qa).enterWorld(WorldPresets.NORMAL, MEDIA_SEED);
        MediaQa media = new MediaQa(qa);
        qa.then("set up the camera", MediaQa::setUpCamera);
        QaCategory.SKY.include(media::addSkyScenes);
        QaCategory.ECLIPSE.include(media::addEclipseScenes);
        QaCategory.SHOWCASE.include(media::addConstellatedScene);
        QaCategory.TREE.include(media::addTreeScenes);
        QaCategory.EDITOR.include(media::addEditorScene);
        qa.pause("let the frames reach the disk", 40);
        return qa;
    }

    private static void setUpCamera() {
        VisualQa.resize(VisualQa.GALLERY_RESOLUTION);
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(null);
        minecraft.options.hideGui = true;
        minecraft.options.cloudStatus().set(CloudStatus.OFF);
        minecraft.options.renderDistance().set(RENDER_DISTANCE);
        minecraft.options.fov().set(FIELD_OF_VIEW);
        InWorldQa.command("gamerule sendCommandFeedback false");
        InWorldQa.command("gamerule doDaylightCycle false");
        InWorldQa.command("gamerule doWeatherCycle false");
        InWorldQa.command("gamerule doMobSpawning false");
        InWorldQa.command("gamemode creative");
        InWorldQa.command("difficulty normal");
        InWorldQa.command("weather clear");
    }

    private void addSkyScenes() {
        script.step("fly to the open plains at midnight", () -> {
            InWorldQa.command("time set " + MIDNIGHT);
            teleportToBiome(Biomes.PLAINS, 2, 0f, -25f);
        }, () -> script.ticks() >= TERRAIN_TICKS, 2 * TERRAIN_TICKS);
        script.step("start a star shower", () -> InWorldQa.command("celestialskilltree world shower"),
                () -> InWorldQa.skyEvent() == SkyEvent.STAR_SHOWER && script.ticks() >= SKY_FADE_TICKS, 2 * SKY_FADE_TICKS);
        script.step("call the shower's stars", () -> callStars(SHOWER_STARS),
                () -> script.ticks() >= STAR_FLIGHT_TICKS, 2 * STAR_FLIGHT_TICKS);
        capture("star_shower");
        script.step("wait for the sky to clear of stars", () -> { }, () -> nearestFallingStar().isEmpty(), RECORD_TIMEOUT_TICKS);
        script.pause("let the landing sparkles fade", SPARKLE_FADE_TICKS);
        script.step("record a wave of falling stars", () -> {
            FrameRecorder.start("star_shower", SHOWER_FRAMES, 1);
        }, () -> {
            if (script.ticks() % STAR_EVERY_TICKS == 0) {
                callStars(STARS_PER_CALL);
            }
            return FrameRecorder.done();
        }, RECORD_TIMEOUT_TICKS);
        expectFrames("star_shower", SHOWER_FRAMES);
        script.step("stop the star shower", () -> InWorldQa.command("celestialskilltree world stop"),
                () -> InWorldQa.skyEvent() == SkyEvent.NONE, RECORD_TIMEOUT_TICKS);
    }

    private void addEclipseScenes() {
        script.step("fly over a village in the morning", () -> {
            InWorldQa.command("time set " + MORNING);
            teleportBesideVillage();
        }, () -> script.ticks() >= TERRAIN_TICKS, 2 * TERRAIN_TICKS);
        script.step("gather villagers in front of the camera", () -> summonInFront("minecraft:villager", 0),
                () -> script.ticks() >= MOB_SETTLE_TICKS, 2 * MOB_SETTLE_TICKS);
        script.step("record the eclipse coming", () -> {
            InWorldQa.command("celestialskilltree world eclipse");
            FrameRecorder.start("eclipse_begins", ECLIPSE_FRAMES, ECLIPSE_FRAME_EVERY);
        }, FrameRecorder::done, RECORD_TIMEOUT_TICKS);
        expectFrames("eclipse_begins", ECLIPSE_FRAMES);
        script.step("let zombies walk in the daylight", () -> summonInFront("minecraft:zombie", MOB_SPACING / 2),
                () -> InWorldQa.skyEvent() == SkyEvent.ECLIPSE && script.ticks() >= MOB_SETTLE_TICKS, 2 * SKY_FADE_TICKS);
        capture("eclipse_village");
        script.step("end the eclipse", () -> {
            InWorldQa.command("celestialskilltree world stop");
            InWorldQa.command("kill @e[type=minecraft:zombie]");
            InWorldQa.command("kill @e[type=minecraft:villager,nbt={NoAI:1b}]");
        }, () -> InWorldQa.skyEvent() == SkyEvent.NONE, RECORD_TIMEOUT_TICKS);
    }

    private void addConstellatedScene() {
        script.step("go to the forest at dusk", () -> {
            InWorldQa.command("time set " + DUSK);
            teleportToBiome(Biomes.FOREST, 0, 0f, 8f);
        }, () -> script.ticks() >= TERRAIN_TICKS, 2 * TERRAIN_TICKS);
        script.step("call a constellated monster", () -> InWorldQa.command(
                        "execute positioned ^ ^ ^5 positioned over motion_blocking run celestialskilltree world constellated"),
                () -> script.ticks() >= MOB_SETTLE_TICKS, 2 * MOB_SETTLE_TICKS);
        capture("constellated");
    }

    private void addTreeScenes() {
        script.step("learn a starting build", () -> InWorldQa.command("celestialskilltree player @s node unlock random "
                + STARTING_BUILD + " grant_cost"), () -> learned() >= STARTING_BUILD, RECORD_TIMEOUT_TICKS);
        script.step("open the chart", () -> Minecraft.getInstance().setScreen(new SkillTreeScreen()),
                () -> script.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        parkCursorStep();
        script.step("record the chart zooming out", () -> {
            SkillTreeScreen screen = chart();
            TreeScreenQa.zoom(screen, START_ZOOM, ClientSkillState.state().orElseThrow().startingRoot().orElseThrow());
            zoomFrom = TreeScreenQa.view(screen);
            TreeScreenQa.fit(screen);
            zoomTo = TreeScreenQa.view(screen);
            TreeScreenQa.show(screen, zoomFrom);
            FrameRecorder.start("chart_zoom_out", ZOOM_FRAMES, 1);
        }, () -> {
            double progress = Math.min(1, (double) script.ticks() / (ZOOM_FRAMES - HOLD_FRAMES));
            TreeScreenQa.show(chart(), zoomFrom.towards(zoomTo, CubicBezier.PICO_SUAVE.ease(progress)));
            return FrameRecorder.done();
        }, RECORD_TIMEOUT_TICKS);
        expectFrames("chart_zoom_out", ZOOM_FRAMES);
        script.step("pick a route to a keystone", () -> {
            InWorldQa.command("celestialskilltree player @s points add " + ROUTE_POINTS);
            route = keystoneRoute();
        }, () -> !route.isEmpty() && ClientSkillState.state().orElseThrow().availablePoints() >= ROUTE_POINTS, RECORD_TIMEOUT_TICKS);
        script.step("mark the route", () -> {
            TreeScreenQa.setup(chart(), route, false, false);
            TreeScreenQa.zoom(chart(), ROUTE_ZOOM, route.get(route.size() / 2));
        }, () -> script.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        parkCursorStep();
        script.step("record the route lighting up", () -> FrameRecorder.start("route_confirm", ROUTE_FRAMES, 1), () -> {
            if (script.ticks() == CONFIRM_AT_FRAME) {
                TreeScreenQa.confirm(chart());
            }
            return FrameRecorder.done();
        }, RECORD_TIMEOUT_TICKS);
        expectFrames("route_confirm", ROUTE_FRAMES);
        script.then("check the route was learned", () -> script.expect("every star of the route is learned",
                route.stream().allMatch(ClientSkillState.state().orElseThrow()::isAllocated)));
    }

    private void addEditorScene() {
        EditorDemo[] demo = new EditorDemo[1];
        script.then("show the editor at the usual size", () -> {
            Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().options.hideGui = false;
            InWorldQa.prepareWindow();
        });
        script.step("open the editor", () -> InWorldQa.command(CelestialSkillTree.MODID + " editor"), EditorQa::isStartChoiceOpen,
                RECORD_TIMEOUT_TICKS);
        script.step("start from the current tree", EditorQa::chooseFromCurrent, EditorQa::isOpen, RECORD_TIMEOUT_TICKS);
        script.step("frame the demo", () -> {
            EditorQa.endTour();
            demo[0] = EditorDemo.around(EditorQa.notable());
        }, () -> script.ticks() >= OPEN_TICKS, 2 * OPEN_TICKS);
        script.step("record the editor demo", () -> FrameRecorder.start("editor_demo", EditorDemo.FRAMES, 1), () -> {
            demo[0].tick();
            return FrameRecorder.done();
        }, RECORD_TIMEOUT_TICKS);
        expectFrames("editor_demo", EditorDemo.FRAMES);
        script.step("leave the editor without applying", () -> {
            Minecraft.getInstance().setScreen(null);
            InWorldQa.command(CelestialSkillTree.MODID + " editor");
            InWorldQa.command(CelestialSkillTree.MODID + " tree reset confirm");
        }, () -> !EditorQa.isOpen(), RECORD_TIMEOUT_TICKS);
    }

    private void parkCursorStep() {
        script.step("move the cursor off the stars", MediaQa::parkCursor, () -> script.ticks() >= CURSOR_SETTLE_TICKS, 2 * CURSOR_SETTLE_TICKS);
    }

    private static void parkCursor() {
        Window window = Minecraft.getInstance().getWindow();
        GLFW.glfwSetCursorPos(window.getWindow(), window.getScreenWidth() - 1, window.getScreenHeight() / 2.0);
    }

    private static int learned() {
        return ClientSkillState.state().map(state -> state.allocations().size()).orElse(0);
    }

    private static SkillTreeScreen chart() {
        if (!(Minecraft.getInstance().screen instanceof SkillTreeScreen)) {
            Minecraft.getInstance().setScreen(new SkillTreeScreen());
        }
        return (SkillTreeScreen) Minecraft.getInstance().screen;
    }

    private static List<String> keystoneRoute() {
        SkillGraphSnapshot graph = ClientSkillState.graph().orElseThrow();
        PlayerSkillState state = ClientSkillState.state().orElseThrow();
        return graph.nodes().values().stream()
                .filter(node -> node.type() == NodeType.KEYSTONE && !state.isAllocated(node.id()))
                .flatMap(node -> PathFinder.route(graph, state, List.of(), node.id()).filter(PathFinder.Route::valid).stream())
                .map(PathFinder.Route::newNodes)
                .filter(nodes -> nodes.size() >= MIN_ROUTE_LENGTH)
                .min(Comparator.comparingInt(List::size))
                .orElse(List.of());
    }

    private static void summonInFront(String type, int sideShift) {
        for (int mob = 0; mob < MOBS_IN_FRONT; mob++) {
            InWorldQa.command("execute positioned " + (village.getX() - MOB_BACKOFF + mob % 2 * 2) + " 0 "
                    + (village.getZ() + (mob - MOBS_IN_FRONT / 2) * MOB_SPACING + sideShift)
                    + " positioned over motion_blocking run summon " + type + " ~ ~ ~ {NoAI:1b,Rotation:[90f,0f]}");
        }
    }

    private static void callStars(int count) {
        for (int star = 0; star < count; star++) {
            InWorldQa.command("celestialskilltree world star @s");
        }
    }

    private void capture(String name) {
        script.then("capture " + name, () -> script.capture(STILL_PREFIX + name + PNG));
    }

    private void expectFrames(String name, int frames) {
        script.then("count the frames of " + name, () -> script.expect(name + " has " + frames + " frames", frames,
                FrameRecorder.frameCount(name)));
    }

    private static void teleportToBiome(ResourceKey<Biome> biome, double above, float yaw, float pitch) {
        InWorldQa.onServerPlayer(player -> {
            ServerLevel level = player.serverLevel();
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(holder -> holder.is(biome), player.blockPosition(),
                    SEARCH_RADIUS, SEARCH_STEP, SEARCH_STEP);
            BlockPos spot = found == null ? player.blockPosition() : found.getFirst();
            double x = spot.getX() + 0.5;
            double z = spot.getZ() + 0.5;
            place(player, level, x, groundAt(level, x, z) + above, z, yaw, pitch);
        });
    }

    private static void teleportBesideVillage() {
        InWorldQa.onServerPlayer(player -> {
            ServerLevel level = player.serverLevel();
            village = Optional.ofNullable(level.findNearestMapStructure(StructureTags.VILLAGE, player.blockPosition(),
                    SEARCH_RADIUS / 16, false)).orElse(player.blockPosition());
            double x = village.getX() - VILLAGE_BACKOFF;
            double z = village.getZ() + 0.5;
            int highestAhead = groundAt(level, x, z);
            for (int ahead = 1; ahead <= CLEAR_AHEAD; ahead++) {
                highestAhead = Math.max(highestAhead, groundAt(level, x + ahead, z));
            }
            place(player, level, x, highestAhead + VILLAGE_HEIGHT, z, EAST, VILLAGE_PITCH);
        });
    }

    private static int groundAt(ServerLevel level, double x, double z) {
        return level.getChunkAt(BlockPos.containing(x, 0, z)).getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) + 1;
    }

    private static void place(ServerPlayer player, ServerLevel level, double x, double y, double z, float yaw, float pitch) {
        player.teleportTo(level, x, y, z, yaw, pitch);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    private static Optional<Entity> nearestFallingStar() {
        LocalPlayer player = Minecraft.getInstance().player;
        return StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
                .filter(FallingStar.class::isInstance)
                .min(Comparator.comparingDouble(player::distanceToSqr));
    }
}
