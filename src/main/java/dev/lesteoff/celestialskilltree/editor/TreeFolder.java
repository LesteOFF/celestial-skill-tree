package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.data.TreeFile;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class TreeFolder {
    private static final String SOURCE = "editor";
    private static final Pattern SAFE_PATH = Pattern.compile("[a-z0-9_./-]+");
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public record Check(Optional<SkillGraphSnapshot> graph, ValidationReport report) {
    }

    public record Result(List<String> written, ValidationReport report, CompletableFuture<Void> reload) {
    }

    private TreeFolder() {
    }

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(CelestialSkillTree.MODID).resolve("tree");
    }

    public static Map<String, JsonElement> configFiles(String directory, List<String> errors) {
        Map<String, JsonElement> files = new TreeMap<>();
        Path root = folder();
        if (!Files.isDirectory(root)) {
            return files;
        }
        try (Stream<Path> namespaces = Files.list(root)) {
            for (Path folder : namespaces.map(namespace -> namespace.resolve(directory)).filter(Files::isDirectory).toList()) {
                readJsonFiles(root, folder, files, errors);
            }
        } catch (IOException failure) {
            errors.add("could not list " + root + ": " + failure.getMessage());
        }
        return files;
    }

    public static EditorDocument currentDocument(MinecraftServer server) {
        ResourceManager resources = server.getResourceManager();
        Map<String, JsonObject> files = new TreeMap<>();
        List<String> errors = new ArrayList<>();
        for (Folder folder : Folder.values()) {
            resources.listResources(folder.directory(), location -> location.getPath().endsWith(EditorDocument.JSON))
                    .forEach((location, resource) -> read(location, resource).ifPresent(json -> files.put(key(location), json)));
            configFiles(folder.directory(), errors).forEach((path, json) -> {
                if (json.isJsonObject()) {
                    files.put(path, json.getAsJsonObject());
                }
            });
        }
        errors.forEach(error -> CelestialSkillTree.LOGGER.warn("[skill editor] {}", error));
        return new EditorDocument(files);
    }

    public static Check check(MinecraftServer server, EditorDocument document) {
        ValidationReport report = new ValidationReport();
        document.changedFiles().keySet().stream().filter(path -> safePath(folder(), path).isEmpty())
                .forEach(path -> report.error(SOURCE, path, "this file cannot be written by the editor"));
        CatalogParser.Outcome catalog = SkillTreeReloadListener.parseCatalog(document.toSources());
        ValidationReport layoutReport = new ValidationReport();
        LayoutOverrides layout = SkillTreeReloadListener.layout(document.file(EditorDocument.LAYOUT).map(JsonElement.class::cast),
                SkillTreeManager.TREE_ID, layoutReport);
        if (catalog.catalog().isEmpty()) {
            report.addAll(catalog.report());
            report.addAll(layoutReport);
            return new Check(Optional.empty(), report);
        }
        GraphParser.Outcome outcome = GeneratedTree.trial(server, catalog.catalog().get(), catalog.report(), layout, layoutReport);
        report.addAll(outcome.report());
        return new Check(outcome.snapshot(), report);
    }

    public static Result write(MinecraftServer server, EditorDocument document) {
        Check check = check(server, document);
        if (check.report().hasErrors() || check.graph().isEmpty()) {
            return refused(check.report());
        }
        List<String> written = new ArrayList<>();
        try {
            Map<String, String> texts = new TreeMap<>();
            document.changedFiles().forEach((path, json) -> texts.put(path, PRETTY.toJson(json)));
            if (!TreeFile.exists()) {
                GeneratedTree.freeze(server);
            }
            for (Map.Entry<String, String> file : texts.entrySet()) {
                Path target = safePath(folder(), file.getKey()).orElseThrow();
                Files.createDirectories(target.getParent());
                Files.writeString(target, file.getValue(), StandardCharsets.UTF_8);
                written.add(file.getKey());
            }
        } catch (IOException | RuntimeException failure) {
            CelestialSkillTree.LOGGER.error("[skill editor] could not write the tree to {}", folder(), failure);
            check.report().error(SOURCE, "", "could not write the tree files: " + failure.getMessage());
            return new Result(List.copyOf(written), check.report(), CompletableFuture.completedFuture(null));
        }
        return new Result(List.copyOf(written), check.report(), reload(server));
    }

    public static CompletableFuture<Void> reload(MinecraftServer server) {
        return server.reloadResources(server.getPackRepository().getSelectedIds());
    }

    public static Optional<Path> safePath(Path root, String path) {
        boolean wellFormed = SAFE_PATH.matcher(path).matches() && !path.contains("..") && !path.startsWith("/") && !path.contains("//")
                && Folder.of(path).isPresent();
        if (!wellFormed) {
            return Optional.empty();
        }
        Path base = root.toAbsolutePath().normalize();
        Path resolved = base.resolve(path).normalize();
        return resolved.startsWith(base) && !resolved.equals(base) ? Optional.of(resolved) : Optional.empty();
    }

    private static void readJsonFiles(Path root, Path folder, Map<String, JsonElement> files, List<String> errors) throws IOException {
        try (Stream<Path> walk = Files.walk(folder)) {
            for (Path file : walk.filter(path -> Files.isRegularFile(path) && path.toString().endsWith(EditorDocument.JSON)).toList()) {
                String path = root.relativize(file).toString().replace('\\', '/');
                try {
                    files.put(path, JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)));
                } catch (IOException | RuntimeException unreadable) {
                    errors.add("config tree file " + path + ": unreadable JSON: " + unreadable.getMessage());
                }
            }
        }
    }

    private static Result refused(ValidationReport report) {
        return new Result(List.of(), report, CompletableFuture.completedFuture(null));
    }

    private static String key(ResourceLocation location) {
        return location.getNamespace() + "/" + location.getPath();
    }

    private static Optional<JsonObject> read(ResourceLocation location, Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            return json.isJsonObject() ? Optional.of(json.getAsJsonObject()) : Optional.empty();
        } catch (IOException | RuntimeException unreadable) {
            CelestialSkillTree.LOGGER.warn("[skill editor] skipping unreadable {}: {}", location, unreadable.getMessage());
            return Optional.empty();
        }
    }
}
