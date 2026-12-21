package dev.lesteoff.celestialskilltree.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.client.SeedHighlights.Highlight;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class TreeShortQa {
    static final String TREE_ID = "tree";
    static final String SEED_ID = "seed";

    private static final int WIDTH = 1080;
    private static final int HALF_HEIGHT = 960;
    private static final int FULL_HEIGHT = 1920;
    private static final double REVEAL_END = 3.0;
    private static final double HIGHLIGHTS_START = 3.5;
    private static final double HIGHLIGHT_STEP = 3.0;
    private static final double ZOOM_IN_END = 0.8;
    private static final double HOLD_END = 2.2;
    private static final double DURATION = 15.5;
    private static final int FRAME_SETTLE_TICKS = 40;
    private static final int RECORD_TIMEOUT_TICKS = 3600;
    private static final String DEFAULT_VERSUS = "default";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static int targetWidth;
    private static int targetHeight;
    private static String seedText = "";
    private static String versusLabel = DEFAULT_VERSUS;
    private static long otherSeed;
    private static TreeScreenQa.View fitView;
    private static List<Highlight> highlights = List.of();
    private static List<TreeScreenQa.View> highlightViews = List.of();
    private static Path result;

    private TreeShortQa() {
    }

    static boolean handles(String scene) {
        return TREE_ID.equals(scene) || SEED_ID.equals(scene);
    }

    static QaScript plan(String scene) {
        boolean singleSeed = SEED_ID.equals(scene);
        targetWidth = WIDTH;
        targetHeight = singleSeed ? FULL_HEIGHT : HALF_HEIGHT;
        seedText = System.getProperty("celestialskilltree.seed", "");
        String versusText = System.getProperty("celestialskilltree.versus", "");
        versusLabel = singleSeed ? DEFAULT_VERSUS : versusText;
        long seed = parseSeed(seedText);
        otherSeed = singleSeed ? TreeGenerator.SHARED_SEED : parseSeed(versusText);
        QaScript qa = new QaScript("Short", ShortQa.REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.FLAT, seed);
        qa.then("set up the set", MediaQa::setUpCamera);
        qa.step("prepare the chart", () -> prepare(singleSeed, versusText), () -> qa.ticks() >= FRAME_SETTLE_TICKS, 2 * FRAME_SETTLE_TICKS);
        qa.step("record the chart", TreeShortQa::record, ChartRecording::done, RECORD_TIMEOUT_TICKS);
        qa.then("write the video", TreeShortQa::finish);
        qa.then("report", () -> qa.note("seed '" + seedText + "' vs '" + versusLabel + "', video: " + result + ", tree view " + fitView));
        qa.whenFinished(ChartRecording::cleanup);
        qa.whenFinished(() -> Minecraft.getInstance().stop());
        return qa;
    }

    private static long parseSeed(String text) {
        return WorldOptions.parseSeed(text).orElse(MediaQa.MEDIA_SEED);
    }

    private static void prepare(boolean singleSeed, String versusText) {
        if (!singleSeed && versusText.isBlank()) {
            throw new IllegalStateException("scene 'tree' requires -Pversus=<seed>");
        }
        ShortQa.resizeFrame(targetWidth, targetHeight);
        SkillGraphSnapshot shown = ClientSkillState.graph()
                .orElseThrow(() -> new IllegalStateException("no skill tree loaded on client"));
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        Catalog catalog = SeedTrees.loaded(server);
        SkillGraphSnapshot other = TreeGenerator.generate(SkillTreeManager.TREE_ID, catalog, otherSeed, TreeDraw.EMPTY,
                GeneratedTree.limits(server), TreeLayout.SEEDED).graph()
                .orElseThrow(() -> new IllegalStateException("failed to generate comparison tree"));
        Map<String, String> classNames = classNames(shown, other);
        highlights = SeedHighlights.between(shown, other, id -> classNames.getOrDefault(id, id));
        if (highlights.isEmpty()) {
            throw new IllegalStateException("seed " + seedText + " has fewer than " + SeedHighlights.COUNT + " differences");
        }
        writeHighlights();
    }

    private static Map<String, String> classNames(SkillGraphSnapshot shown, SkillGraphSnapshot other) {
        Map<String, String> names = new HashMap<>();
        shown.sectors().forEach(sector -> names.put(sector.id(), Component.translatable(sector.nameKey()).getString()));
        other.sectors().forEach(sector -> names.putIfAbsent(sector.id(), Component.translatable(sector.nameKey()).getString()));
        return names;
    }

    private static void writeHighlights() {
        JsonObject root = new JsonObject();
        root.addProperty("seed", seedText);
        root.addProperty("versus", versusLabel);
        root.addProperty("duration", DURATION);
        JsonArray items = new JsonArray();
        for (int index = 0; index < highlights.size(); index++) {
            Highlight highlight = highlights.get(index);
            double from = HIGHLIGHTS_START + index * HIGHLIGHT_STEP;
            JsonObject entry = new JsonObject();
            entry.addProperty("from", from);
            entry.addProperty("to", from + HIGHLIGHT_STEP);
            entry.addProperty("kind", highlight.kind());
            entry.addProperty("label", highlight.label());
            items.add(entry);
        }
        root.add("items", items);
        try {
            Files.createDirectories(ChartRecording.folder());
            Files.writeString(ChartRecording.folder().resolve("highlights.json"), GSON.toJson(root));
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }

    private static void record() {
        SkillTreeScreen screen = ChartRecording.open(targetWidth, targetHeight, REVEAL_END);
        fitView = TreeScreenQa.view(screen);
        highlightViews = highlights.stream()
                .map(highlight -> TreeScreenQa.framing(screen, highlight.minX(), highlight.minY(), highlight.maxX(), highlight.maxY()))
                .toList();
        ChartRecording.direct(DURATION, shown -> TreeScreenQa.show(shown, viewAt(ChartRecording.time())));
    }

    private static void finish() {
        result = ChartRecording.finish();
    }

    private static TreeScreenQa.View viewAt(double seconds) {
        for (int index = 0; index < highlightViews.size(); index++) {
            double start = HIGHLIGHTS_START + index * HIGHLIGHT_STEP;
            double end = start + HIGHLIGHT_STEP;
            if (seconds >= start && seconds < end) {
                double local = seconds - start;
                TreeScreenQa.View target = highlightViews.get(index);
                if (local < ZOOM_IN_END) {
                    return fitView.towards(target, CubicBezier.PICO_SUAVE.ease(local, 0, ZOOM_IN_END));
                }
                if (local < HOLD_END) {
                    return target;
                }
                return target.towards(fitView, CubicBezier.PICO_SUAVE.ease(local, HOLD_END, HIGHLIGHT_STEP));
            }
        }
        return fitView;
    }
}
