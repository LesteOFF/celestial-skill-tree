package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.Window;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.StreamSupport;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class ShortQa {
    static final boolean ENABLED = System.getProperty("celestialskilltree.short") != null;
    static final String REPORT_FILE = "celestialskilltree_short.txt";

    private static final int WIDTH = 1080;
    private static final int HEIGHT = 1920;
    private static final int GUI_SCALE = 3;
    private static final int FIELD_OF_VIEW = 80;
    private static final long MIDNIGHT = 18_000L;
    private static final int SLOWED_TICK_RATE = 5;
    private static final int TERRAIN_TICKS = 200;
    private static final int SKY_FADE_TICKS = 180;
    private static final int PREROLL_TICKS = 60;
    private static final int STEP_TIMEOUT_TICKS = 600;
    private static final int RECORD_TIMEOUT_TICKS = 1200;
    private static final int STARTING_BUILD = 30;
    private static final int ROUTE_POINTS = 300;

    private static final double CHART_AT = 8.0;
    private static final double CLOSING_AT = 11.0;
    private static final double DURATION = 14.0;
    private static final double TITLE_UNTIL = 2.2;
    private static final double CONFIRM_AT = 8.2;
    private static final double ZOOM_FROM = 8.0;
    private static final double ZOOM_TO = 10.8;
    private static final double DIP_SECONDS = 0.65;
    private static final double ROUTE_PADDING = 120;
    private static final double CHART_CLOSE_UP = 1.7;
    private static final long CHART_WARMUP_NANOS = 1_000_000_000L;

    private static final int HERO_LAUNCH_TICK = PREROLL_TICKS + 28;
    private static final int HERO_FLIGHT_TICKS = 50;
    private static final Vec3 HERO_TRAJECTORY = new Vec3(0.35, -0.8, -0.45);
    private static final int BACKGROUND_EVERY_TICKS = 12;
    private static final double BACKGROUND_HEIGHT = 46;

    private static final ShortOverlay.Card SHOWER = new ShortOverlay.Card(2.3, 4.2, 1, "STAR SHOWER", "A whole night of falling stars");
    private static final ShortOverlay.Card FRAGMENT = new ShortOverlay.Card(4.6, 7.7, 2, "STAR FRAGMENT", "Every landing leaves one behind");
    private static final ShortOverlay.Card POINT = new ShortOverlay.Card(8.4, 10.9, 3, "+1 SKILL POINT", "Spend it on your constellation");

    private static final boolean CLEAN = Boolean.getBoolean("celestialskilltree.clean");
    private static final List<String> ANCHORS = new ArrayList<>();
    private static final ShortOverlay OVERLAY = new ShortOverlay();
    private static final RandomSource RANDOM = RandomSource.create(MediaQa.MEDIA_SEED);
    private static final ShortCamera CAMERA = new ShortCamera();

    private static boolean staging;
    private static ShortRecorder recorder;
    private static volatile Vec3 landing = Vec3.ZERO;
    private static int stagedTicks;
    private static long chartStartNanos;
    private static List<String> route = List.of();
    private static TreeScreenQa.View zoomFrom;
    private static TreeScreenQa.View zoomTo;
    private static boolean confirmed;
    private static Path result;

    private ShortQa() {
    }

    static QaScript plan() {
        String scene = System.getProperty("celestialskilltree.short");
        if (WikiClips.SCENE.equals(scene)) {
            return WikiClips.plan();
        }
        if ("constellations".equals(scene)) {
            return ConstellationQa.plan();
        }
        if ("guardian".equals(scene)) {
            return GuardianShortQa.plan();
        }
        if ("legendary".equals(scene)) {
            return LegendaryShortQa.plan();
        }
        if (RouletteShortQa.handles(scene)) {
            return RouletteShortQa.plan();
        }
        if (TreeShortQa.handles(scene)) {
            return TreeShortQa.plan(scene);
        }
        QaScript qa = new QaScript("Short", REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.NORMAL, MediaQa.MEDIA_SEED);
        qa.then("set up the set", ShortQa::setUp);
        qa.step("fly to the plains", () -> MediaQa.teleportToBiome(Biomes.PLAINS, 2, 0f, -20f),
                () -> qa.ticks() >= TERRAIN_TICKS, 2 * TERRAIN_TICKS);
        qa.step("flatten the stage", ShortQa::flattenStage, () -> !landing.equals(Vec3.ZERO) && qa.ticks() >= 20, STEP_TIMEOUT_TICKS);
        qa.step("learn a starting build", () -> InWorldQa.command("celestialskilltree player @s node unlock random "
                + STARTING_BUILD + " grant_cost"), () -> qa.ticks() >= 40, STEP_TIMEOUT_TICKS);
        qa.step("bank points for a keystone", () -> InWorldQa.command("celestialskilltree player @s points add " + ROUTE_POINTS),
                () -> qa.ticks() >= 40, STEP_TIMEOUT_TICKS);
        qa.step("call the star shower", () -> {
            route = MediaQa.keystoneRoute();
            InWorldQa.command("celestialskilltree world shower");
        }, () -> InWorldQa.skyEvent() == SkyEvent.STAR_SHOWER && qa.ticks() >= SKY_FADE_TICKS, 2 * SKY_FADE_TICKS);
        qa.step("switch to a vertical frame", ShortQa::goVertical, () -> qa.ticks() >= 40, STEP_TIMEOUT_TICKS);
        qa.step("roll the sky before recording", ShortQa::stage, () -> stagedTicks >= PREROLL_TICKS, STEP_TIMEOUT_TICKS);
        qa.step("record the short", ShortQa::record, () -> time() >= DURATION, RECORD_TIMEOUT_TICKS);
        qa.then("write the video", ShortQa::finish);
        qa.then("report", () -> qa.note("video: " + result + ", route " + route.size() + ", tree view " + zoomTo));
        qa.whenFinished(() -> Minecraft.getInstance().stop());
        return qa;
    }

    private static void setUp() {
        MediaQa.setUpCamera();
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.options.hideGui = false;
        minecraft.options.bobView().set(false);
        minecraft.options.fov().set(FIELD_OF_VIEW);
        minecraft.options.fovEffectScale().set(0.0);
        InWorldQa.command("time set " + MIDNIGHT);
        InWorldQa.command("gamerule doMobLoot false");
    }

    private static void flattenStage() {
        InWorldQa.onServerPlayer(player -> {
            ServerLevel level = player.serverLevel();
            int x = player.getBlockX();
            int z = player.getBlockZ() + 10;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            fill(player, x, z, y - 4, y - 2, "dirt");
            fill(player, x, z, y - 1, y - 1, "grass_block");
            fill(player, x, z, y, y + 7, "air");
            landing = new Vec3(x + 0.5, y, z + 0.5);
        });
    }

    private static void fill(ServerPlayer player, int x, int z, int bottom, int top, String block) {
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                "fill %d %d %d %d %d %d %s".formatted(x - 10, bottom, z - 20, x + 10, top, z + 12, block));
    }

    private static void goVertical() {
        resizeFrame(WIDTH, HEIGHT);
    }

    static void resizeFrame(int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        ObfuscationReflectionHelper.setPrivateValue(Window.class, window, width, "framebufferWidth");
        ObfuscationReflectionHelper.setPrivateValue(Window.class, window, height, "framebufferHeight");
        minecraft.options.guiScale().set(GUI_SCALE);
        minecraft.resizeDisplay();
    }

    private static void stage() {
        frameTheShot();
        InWorldQa.command("kill @e[type=!minecraft:player]");
        InWorldQa.command("gamemode spectator");
        InWorldQa.command("tick rate " + SLOWED_TICK_RATE);
        staging = true;
    }

    private static void frameTheShot() {
        CAMERA.key(0.0, 3, 28, -14.5, landing.add(0, 17, 12));
        CAMERA.key(1.7, -12, 20, -11, landing.add(-4, 14, 8));
        CAMERA.key(4.0, -29, 5.7, 1.6, landing.add(0, 1, 0));
        CAMERA.key(5.6, -55, 2.6, 0.8, landing.add(0, 0.5, 0));
        CAMERA.key(CHART_AT, -105, 1.9, 0.7, landing.add(0, 0.4, 0));
    }

    private static void record() {
        Window window = Minecraft.getInstance().getWindow();
        stagedTicks = PREROLL_TICKS;
        recorder = new ShortRecorder(Minecraft.getInstance().gameDirectory.toPath()
                .resolve(FrameRecorder.MEDIA_DIRECTORY).resolve("short"), window.getWidth(), window.getHeight());
    }

    private static void finish() {
        result = recorder.finish();
        recorder = null;
        if (CLEAN) {
            writeAnchors();
        }
        staging = false;
        InWorldQa.command("tick rate 20");
        InWorldQa.command("celestialskilltree world stop");
    }

    private static double time() {
        if (recorder == null) {
            return 0;
        }
        if (chartStartNanos > 0) {
            return CHART_AT + Math.max(0, System.nanoTime() - chartStartNanos) / 1_000_000_000.0;
        }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return (stagedTicks - PREROLL_TICKS + partial) / 20.0;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!staging || chartStartNanos > 0) {
            return;
        }
        keepStarsFalling(++stagedTicks);
        if (recorder != null && (stagedTicks - PREROLL_TICKS) / 20.0 >= CHART_AT) {
            openChart();
        }
    }

    private static void keepStarsFalling(int tick) {
        if (tick % BACKGROUND_EVERY_TICKS == 0) {
            Vec3 spot = landing.add(Mth.nextDouble(RANDOM, -22, 22), 0, Mth.nextDouble(RANDOM, 14, 46));
            double side = RANDOM.nextBoolean() ? 0.45 : -0.45;
            launchStar(spot, new Vec3(side, -0.78, Mth.nextDouble(RANDOM, -0.3, 0.3)), BACKGROUND_HEIGHT / 0.78);
        }
        if (tick == HERO_LAUNCH_TICK) {
            launchStar(landing, HERO_TRAJECTORY, HERO_FLIGHT_TICKS);
        }
    }

    private static void launchStar(Vec3 spot, Vec3 trajectory, double flightTicks) {
        Vec3 start = spot.subtract(trajectory.scale(flightTicks));
        InWorldQa.onServerPlayer(player -> FallingStar.launch(player.serverLevel(), start, trajectory));
    }

    private static void openChart() {
        Minecraft minecraft = Minecraft.getInstance();
        chartStartNanos = System.nanoTime() + CHART_WARMUP_NANOS;
        minecraft.options.hideGui = true;
        InWorldQa.command("tick rate 20");
        SkillTreeScreen screen = new SkillTreeScreen();
        minecraft.setScreen(screen);
        VisualQa.hideTutorial();
        MediaQa.parkCursor();
        TreeScreenQa.setup(screen, route, false, false);
        TreeScreenQa.fit(screen);
        zoomTo = TreeScreenQa.framing(screen, route, ROUTE_PADDING);
        zoomFrom = new TreeScreenQa.View(zoomTo.zoom() * CHART_CLOSE_UP, zoomTo.x(), zoomTo.y());
    }

    private static void animateChart(SkillTreeScreen screen, double time) {
        if (!confirmed && time >= CONFIRM_AT) {
            confirmed = true;
            TreeScreenQa.confirm(screen);
        }
        TreeScreenQa.show(screen, zoomFrom.towards(zoomTo, CubicBezier.PICO_SUAVE.ease(time, ZOOM_FROM, ZOOM_TO)));
    }

    @SubscribeEvent
    public static void beforeFrame(RenderFrameEvent.Pre event) {
        if (!staging) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getToasts().clear();
        if (minecraft.screen instanceof SkillTreeScreen screen && zoomFrom != null) {
            animateChart(screen, time());
        } else if (minecraft.player != null) {
            CAMERA.place(minecraft.player, time());
        }
    }

    @SubscribeEvent
    public static void afterFrame(RenderFrameEvent.Post event) {
        if (recorder != null && System.nanoTime() >= chartStartNanos) {
            recorder.capture(Math.min(time(), DURATION));
        }
    }

    @SubscribeEvent
    public static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (staging) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void drawOverWorld(RenderGuiEvent.Post event) {
        if (recorder != null && Minecraft.getInstance().screen == null) {
            draw(event.getGuiGraphics());
        }
    }

    @SubscribeEvent
    public static void drawOverChart(ScreenEvent.Render.Post event) {
        if (recorder != null) {
            GuiGraphics graphics = event.getGuiGraphics();
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 600);
            draw(graphics);
            graphics.pose().popPose();
        }
    }

    @SubscribeEvent
    public static void listen(PlaySoundEvent event) {
        if (recorder != null && event.getSound() != null) {
            Vec3 listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            recorder.hear(time(), event.getSound(), listener);
        }
    }

    private static void trackFragment(GuiGraphics graphics, double time) {
        if (time < FRAGMENT.from() || time >= FRAGMENT.to()) {
            return;
        }
        CAMERA.project(fragment(), graphics.guiWidth(), graphics.guiHeight()).ifPresent(point -> ANCHORS.add(String.format(
                Locale.ROOT, "[%.3f,%.4f,%.4f]", time, point.x / graphics.guiWidth(), point.y / graphics.guiHeight())));
    }

    private static void writeAnchors() {
        try {
            Files.writeString(result.resolveSibling("anchor.json"), "[" + String.join(",", ANCHORS) + "]");
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void draw(GuiGraphics graphics) {
        double time = time();
        if (CLEAN) {
            trackFragment(graphics, time);
            return;
        }
        OVERLAY.title(graphics, time, TITLE_UNTIL);
        OVERLAY.card(graphics, time, SHOWER, Optional.empty());
        OVERLAY.card(graphics, time, FRAGMENT,
                CAMERA.project(fragment(), graphics.guiWidth(), graphics.guiHeight()));
        OVERLAY.card(graphics, time, POINT, Optional.empty());
        OVERLAY.dim(graphics, 1 - Math.min(1, Math.abs(time - CHART_AT) / DIP_SECONDS));
        OVERLAY.closing(graphics, time - CLOSING_AT);
    }

    private static Vec3 fragment() {
        return StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
                .filter(entity -> entity instanceof ItemEntity item && item.getItem().is(ModItems.STAR_FRAGMENT.get()))
                .map(entity -> entity.position().add(0, 0.35, 0))
                .filter(position -> position.distanceToSqr(landing) < 9)
                .findFirst()
                .orElse(landing.add(0, 0.4, 0));
    }
}
