package dev.lesteoff.celestialskilltree.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalInt;

public final class TreeFile {
    public static final String NAME = "tree.json";
    private static final String SEED = "seed";
    private static final String SKILLS_PER_SECTOR = "skills_per_sector";
    private static final String RINGS = "rings";
    private static final String DRAW = "draw";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public record Saved(long seed, TreeLimits limits, DrawJson.Read draw) {
    }

    private TreeFile() {
    }

    public static Path path() {
        return TreeFolder.folder().resolve(NAME);
    }

    public static boolean exists() {
        return Files.exists(path());
    }

    public static Optional<Saved> read() {
        Path file = path();
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            TreeLimits limits = new TreeLimits(optionalInt(json, SKILLS_PER_SECTOR), optionalInt(json, RINGS));
            return Optional.of(new Saved(json.get(SEED).getAsLong(), limits, DrawJson.read(json.get(DRAW).toString())));
        } catch (IOException | RuntimeException unreadable) {
            CelestialSkillTree.LOGGER.error("[skill tree] could not read {}, drawing a tree for this world instead: {}", file, unreadable.getMessage());
            return Optional.empty();
        }
    }

    public static void write(long seed, TreeLimits limits, TreeDraw draw) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty(SEED, seed);
        limits.skillsPerSector().ifPresent(size -> json.addProperty(SKILLS_PER_SECTOR, size));
        limits.rings().ifPresent(rings -> json.addProperty(RINGS, rings));
        json.add(DRAW, JsonParser.parseString(DrawJson.write(draw)));
        Files.createDirectories(path().getParent());
        Files.writeString(path(), PRETTY.toJson(json), StandardCharsets.UTF_8);
    }

    static void keep(Saved saved, TreeDraw draw) {
        if (!saved.draw().discarded() && DrawJson.write(draw).equals(DrawJson.write(saved.draw().draw()))) {
            return;
        }
        try {
            write(saved.seed(), saved.limits(), draw);
        } catch (IOException failure) {
            CelestialSkillTree.LOGGER.error("[skill tree] could not update {}", path(), failure);
        }
    }

    private static OptionalInt optionalInt(JsonObject json, String key) {
        return json.has(key) ? OptionalInt.of(json.get(key).getAsInt()) : OptionalInt.empty();
    }
}
