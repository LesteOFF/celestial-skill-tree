package dev.lesteoff.celestialskilltree.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.screen.SkillTexts;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

final class RouletteShortQa {
    private static final String SCENE_ID = "roulette";
    private static final int WIDTH = 1080;
    private static final int HEIGHT = 1920;
    private static final double REVEAL_END = 3.0;
    private static final double REEL_START = 3.6;
    private static final double REEL_END = 5.2;
    private static final int REEL_TICKS = 14;
    private static final double SPIN_START = 6.6;
    private static final double SPIN_END = 9.6;
    private static final int SPIN_LAPS = 2;
    private static final double WINNER_END = 11.0;
    private static final double OTHER_STEP = 2.0;
    private static final double END_START = 15.0;
    private static final double DURATION = 18.0;
    private static final double CLOSE_UP_ZOOM = 1.3;
    private static final int OTHER_COUNT = 2;
    private static final int FRAME_SETTLE_TICKS = 40;
    private static final int RECORD_TIMEOUT_TICKS = 3600;
    private static final String IRONS_MOD = "irons_spellbooks";
    private static final String STAR_OPERATION = "add_multiplied_base";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private record Move(double start, double length, TreeScreenQa.View target) {
    }

    private record Cue(double at, SoundEvent sound, float pitch) {
    }

    private static final List<Move> MOVES = new ArrayList<>();
    private static final Deque<Cue> CUES = new ArrayDeque<>();
    private static String seedText = "";
    private static long seed;
    private static Path result;

    private RouletteShortQa() {
    }

    static boolean handles(String scene) {
        return SCENE_ID.equals(scene);
    }

    static QaScript plan() {
        seedText = System.getProperty("celestialskilltree.seed", "");
        seed = WorldOptions.parseSeed(seedText).orElse(MediaQa.MEDIA_SEED);
        QaScript qa = new QaScript("Short", ShortQa.REPORT_FILE, InWorldQa::situation);
        new InWorldQa(qa).enterWorld(WorldPresets.FLAT, seed);
        qa.then("set up the set", MediaQa::setUpCamera);
        qa.step("prepare the frame", () -> ShortQa.resizeFrame(WIDTH, HEIGHT),
                () -> qa.ticks() >= FRAME_SETTLE_TICKS, 2 * FRAME_SETTLE_TICKS);
        qa.step("record the roulette", RouletteShortQa::record, ChartRecording::done, RECORD_TIMEOUT_TICKS);
        qa.then("write the video", () -> result = ChartRecording.finish());
        qa.then("report", () -> qa.note("roulette seed '" + seedText + "', video: " + result));
        qa.whenFinished(ChartRecording::cleanup);
        qa.whenFinished(() -> Minecraft.getInstance().stop());
        return qa;
    }

    private static void record() {
        SkillGraphSnapshot graph = ClientSkillState.graph()
                .orElseThrow(() -> new IllegalStateException("no skill tree loaded on client"));
        SkillNodeDefinition star = graph.nodes().values().stream()
                .filter(node -> node.type() == NodeType.STAR)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("tree has no Star of World"));
        List<SkillNodeDefinition> ring = ringAround(graph, star.position());
        Random random = new Random(seed);
        List<SkillNodeDefinition> luckySector = luckySector(ring);
        SkillNodeDefinition winner = luckySector.isEmpty() ? ring.get(random.nextInt(ring.size()))
                : luckySector.getLast();
        List<SkillNodeDefinition> others = others(ring, luckySector, winner, random);

        SkillTreeScreen screen = ChartRecording.open(WIDTH, HEIGHT, REVEAL_END);
        TreeScreenQa.View fit = TreeScreenQa.view(screen);

        MOVES.clear();
        MOVES.add(new Move(0.0, 0.0, fit));
        MOVES.add(new Move(REVEAL_END, 0.8, closeUp(star)));
        MOVES.add(new Move(6.0, 0.6, fit));
        MOVES.add(new Move(SPIN_END + 0.2, 0.7, closeUp(winner)));
        for (int index = 0; index < others.size(); index++) {
            MOVES.add(new Move(WINNER_END + index * OTHER_STEP, 0.8, closeUp(others.get(index))));
        }
        MOVES.add(new Move(END_START, 0.8, fit));

        List<Double> reelTicks = decelerating(REEL_START, REEL_END, REEL_TICKS);
        int winnerIndex = ring.indexOf(winner);
        List<Double> hops = decelerating(SPIN_START, SPIN_END, SPIN_LAPS * ring.size() + winnerIndex);
        scheduleSounds(reelTicks, hops, !luckySector.isEmpty(), others.size());

        JsonObject report = new JsonObject();
        report.addProperty("seed", seedText);
        report.addProperty("jackpot", !luckySector.isEmpty());
        report.addProperty("irons", ModList.get().isLoaded(IRONS_MOD));
        report.add("star", star(star, reelTicks));
        report.add("ring", points(screen, ring));
        report.add("hops", times(hops));
        report.add("winner", legendary(graph, winner));
        JsonArray rest = new JsonArray();
        others.forEach(node -> rest.add(legendary(graph, node)));
        report.add("others", rest);
        write(report);

        ChartRecording.direct(DURATION, RouletteShortQa::directFrame);
    }

    private static void directFrame(SkillTreeScreen screen) {
        double now = ChartRecording.time();
        TreeScreenQa.show(screen, viewAt(now));
        while (!CUES.isEmpty() && CUES.peek().at() <= now) {
            Cue cue = CUES.poll();
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(cue.sound(), cue.pitch(), 1.0F));
        }
    }

    private static TreeScreenQa.View viewAt(double seconds) {
        TreeScreenQa.View view = MOVES.getFirst().target();
        for (Move move : MOVES.subList(1, MOVES.size())) {
            if (seconds < move.start()) {
                break;
            }
            double end = move.start() + move.length();
            view = seconds >= end ? move.target()
                    : view.towards(move.target(), CubicBezier.PICO_SUAVE.ease(seconds, move.start(), end));
        }
        return view;
    }

    private static TreeScreenQa.View closeUp(SkillNodeDefinition node) {
        return new TreeScreenQa.View(CLOSE_UP_ZOOM, node.position().x(), node.position().y());
    }

    private static List<SkillNodeDefinition> ringAround(SkillGraphSnapshot graph, Vec2 center) {
        List<SkillNodeDefinition> legendaries = graph.nodes().values().stream()
                .filter(node -> node.type() == NodeType.LEGENDARY)
                .sorted(Comparator.<SkillNodeDefinition>comparingDouble(node -> clockwiseFromTop(node.position(), center))
                        .thenComparing(SkillNodeDefinition::id))
                .toList();
        if (legendaries.isEmpty()) {
            throw new IllegalStateException("tree has no legendaries");
        }
        return legendaries;
    }

    private static double clockwiseFromTop(Vec2 position, Vec2 center) {
        double angle = Math.atan2(position.x() - center.x(), center.y() - position.y());
        return angle < 0 ? angle + 2 * Math.PI : angle;
    }

    private static List<SkillNodeDefinition> luckySector(List<SkillNodeDefinition> ring) {
        Map<String, List<SkillNodeDefinition>> bySector = ring.stream()
                .collect(Collectors.groupingBy(SkillNodeDefinition::sector));
        return bySector.values().stream().filter(nodes -> nodes.size() > 1).findFirst().orElse(List.of());
    }

    private static List<SkillNodeDefinition> others(List<SkillNodeDefinition> ring, List<SkillNodeDefinition> luckySector,
            SkillNodeDefinition winner, Random random) {
        List<SkillNodeDefinition> shuffled = new ArrayList<>(ring);
        Collections.shuffle(shuffled, random);
        List<SkillNodeDefinition> ordered = new ArrayList<>(luckySector);
        ordered.addAll(shuffled);
        return ordered.stream().filter(node -> node != winner).distinct().limit(OTHER_COUNT).toList();
    }

    private static List<Double> decelerating(double from, double to, int steps) {
        List<Double> times = new ArrayList<>(steps);
        for (int step = 1; step <= steps; step++) {
            times.add(from + (to - from) * (1 - Math.sqrt(1 - (double) step / steps)));
        }
        return times;
    }

    private static void scheduleSounds(List<Double> reelTicks, List<Double> hops, boolean jackpot, int otherCount) {
        List<Cue> cues = new ArrayList<>();
        SoundEvent click = SoundEvents.UI_BUTTON_CLICK.value();
        reelTicks.forEach(at -> cues.add(new Cue(at, click, 1.7F)));
        cues.add(new Cue(REEL_END, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F));
        hops.forEach(at -> cues.add(new Cue(at, click, 1.4F)));
        cues.add(new Cue(SPIN_END + 0.05,
                jackpot ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, 1.0F));
        for (int index = 0; index < otherCount; index++) {
            cues.add(new Cue(WINNER_END + index * OTHER_STEP, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F + 0.2F * index));
        }
        CUES.clear();
        cues.stream().sorted(Comparator.comparingDouble(Cue::at)).forEach(CUES::add);
    }

    private static JsonObject star(SkillNodeDefinition star, List<Double> reelTicks) {
        JsonObject entry = new JsonObject();
        entry.addProperty("icon", copyIcon(star.icon()));
        JsonArray bonuses = new JsonArray();
        ClientSkillState.worldRules().star().bonuses()
                .forEach(bonus -> bonuses.add(bonusText(bonus.attribute(), bonus.percent())));
        entry.add("bonuses", bonuses);
        JsonArray pool = new JsonArray();
        List<String> attributes = LegendaryDrawer.starAttributes();
        for (int index = 0; index < attributes.size(); index++) {
            pool.add(bonusText(attributes.get(index), (5 + index % 6) / 100.0));
        }
        entry.add("pool", pool);
        entry.add("ticks", times(reelTicks));
        return entry;
    }

    private static String bonusText(String attribute, double percent) {
        return SkillTexts.effectLine(new SkillEffect.Attribute(attribute, STAR_OPERATION, percent)).text().getString();
    }

    private static JsonObject legendary(SkillGraphSnapshot graph, SkillNodeDefinition node) {
        JsonObject entry = new JsonObject();
        entry.addProperty("name", SkillTexts.name(node).getString());
        entry.addProperty("text", SkillTexts.description(node).getString());
        entry.addProperty("sector", sectorName(graph, node.sector()));
        entry.addProperty("icon", copyIcon(node.icon()));
        return entry;
    }

    private static String sectorName(SkillGraphSnapshot graph, String sectorId) {
        return graph.sectors().stream()
                .filter(sector -> sector.id().equals(sectorId))
                .map(sector -> Component.translatable(sector.nameKey()).getString())
                .findFirst()
                .orElse(sectorId);
    }

    private static String copyIcon(String icon) {
        ResourceLocation location = ResourceLocation.parse(icon);
        String name = "icons/" + Path.of(location.getPath()).getFileName();
        Path target = ChartRecording.folder().resolve(name);
        try (InputStream source = Minecraft.getInstance().getResourceManager().open(location)) {
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        return name;
    }

    private static JsonObject point(SkillTreeScreen screen, Vec2 treePosition) {
        Vec2 pixel = TreeScreenQa.pixelOf(screen, treePosition, WIDTH);
        JsonObject entry = new JsonObject();
        entry.addProperty("x", pixel.x());
        entry.addProperty("y", pixel.y());
        return entry;
    }

    private static JsonArray points(SkillTreeScreen screen, List<SkillNodeDefinition> nodes) {
        JsonArray array = new JsonArray();
        nodes.forEach(node -> array.add(point(screen, node.position())));
        return array;
    }

    private static JsonArray times(List<Double> seconds) {
        JsonArray array = new JsonArray();
        seconds.forEach(array::add);
        return array;
    }

    private static void write(JsonObject report) {
        try {
            Files.createDirectories(ChartRecording.folder());
            Files.writeString(ChartRecording.folder().resolve("highlights.json"), GSON.toJson(report));
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }
}
