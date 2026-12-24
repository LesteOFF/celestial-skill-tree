package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class TreeFolder {
    private static final int KEPT_BACKUPS = 10;
    private static final DateTimeFormatter BACKUP_NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final String SOURCE = "editor";
    private static final Pattern SAFE_PATH = Pattern.compile("[a-z0-9_./-]+");
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public record Check(Optional<SkillGraphSnapshot> graph, ValidationReport report) {
    }

    public record Result(List<String> written, ValidationReport report, boolean loaded) {
    }

    private TreeFolder() {
    }

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(CelestialSkillTree.MODID).resolve("tree");
    }

    public static Path backups() {
        return folder().resolveSibling("tree_backups");
    }

    public static Optional<EditorDocument> currentDocument(MinecraftServer server) {
        Path root = folder();
        Path treePath = root.resolve(HandTreeJson.TREE_FILE);
        if (!Files.isRegularFile(treePath)) {
            return Optional.empty();
        }
        Map<String, JsonObject> files = new TreeMap<>();
        List<Path> paths = new ArrayList<>(List.of(treePath));
        try {
            paths.addAll(classFiles(root));
        } catch (IOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not list {}: {}", root, failure.getMessage());
            return Optional.empty();
        }
        for (Path file : paths) {
            String relative = root.relativize(file).toString().replace('\\', '/');
            Optional<JsonObject> json = readJsonObject(file, relative);
            if (json.isEmpty()) {
                return Optional.empty();
            }
            files.put(relative, json.get());
        }
        return Optional.of(new EditorDocument(files));
    }

    private static List<Path> classFiles(Path root) throws IOException {
        Path classesDir = root.resolve("classes");
        if (!Files.isDirectory(classesDir)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(classesDir)) {
            return walk.filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(EditorDocument.JSON)).toList();
        }
    }

    public static Map<String, JsonObject> catalogFiles(ResourceManager resources) {
        Map<String, JsonObject> files = new TreeMap<>();
        resources.listResources("skill_layout", location -> location.getPath().endsWith(EditorDocument.JSON))
                .forEach((location, resource) -> read(location, resource).ifPresent(json -> files.put(key(location), json)));
        List<String> unreadable = new ArrayList<>();
        CatalogSources catalog = SkillTreeReloadListener.withChangesFromOtherMods(SkillTreeReloadListener.readCatalog(resources, unreadable));
        unreadable.forEach(error -> CelestialSkillTree.LOGGER.warn("[skill editor] skipping {}", error));
        putEntries(files, catalog.classes(), NodeSources::classPath);
        putEntries(files, catalog.themes(), NodeSources::themePath);
        putEntries(files, catalog.keystones(), NodeSources::keystonePath);
        putEntries(files, catalog.legendaries(), NodeSources::legendaryPath);
        return files;
    }

    private static void putEntries(Map<String, JsonObject> files, Map<String, JsonElement> entries, UnaryOperator<String> pathOf) {
        entries.forEach((id, entry) -> {
            if (entry.isJsonObject()) {
                files.put(pathOf.apply(id), entry.getAsJsonObject());
            }
        });
    }

    public static EditorDocument startDocument(MinecraftServer server, boolean fromScratch, String language) {
        Optional<SkillGraphSnapshot> graph = SkillTreeManager.graph();
        HandTree tree = fromScratch || graph.isEmpty()
                ? HandTreeConversion.fromScratch(HandTreeConversion.scratchClassName(language))
                : HandTreeConversion.fromGraph(graph.get(), catalogFiles(server.getResourceManager()));
        return EditorDocument.unsaved(HandTreeJson.files(tree));
    }

    public static Check check(MinecraftServer server, EditorDocument document) {
        ValidationReport report = new ValidationReport();
        Path root = folder();
        document.files().keySet().stream()
                .filter(path -> safePath(root, path).isEmpty())
                .forEach(path -> report.error(SOURCE, path, "this file cannot be written by the editor"));
        Optional<HandTree> tree = HandTreeOperations.tree(document, report);
        if (tree.isEmpty()) {
            if (!report.hasErrors()) {
                report.error(SOURCE, HandTreeJson.TREE_FILE, "missing " + HandTreeJson.TREE_FILE);
            }
            return new Check(Optional.empty(), report);
        }
        if (report.hasErrors()) {
            return new Check(Optional.empty(), report);
        }
        Optional<SkillGraphSnapshot> graph = HandTreeAssembler.assemble(tree.get(), McKnownIds.INSTANCE, report);
        int graphBytes = graph.map(built -> GraphCodec.encode(built).length).orElse(0);
        if (graphBytes > GraphCodec.MAX_BYTES) {
            report.error(SOURCE, HandTreeJson.TREE_FILE, "the tree is too large to send to players: " + EditorCodec.kilobytes(graphBytes)
                    + " KB of " + EditorCodec.kilobytes(GraphCodec.MAX_BYTES) + " KB at most, the largest file is "
                    + EditorCodec.largestFile(document.toText()));
        }
        return new Check(report.hasErrors() ? Optional.empty() : graph, report);
    }

    public static Result write(MinecraftServer server, EditorDocument document) {
        Check check = check(server, document);
        if (check.report().hasErrors() || check.graph().isEmpty()) {
            return refused(check.report());
        }
        Path root = folder();
        boolean firstWrite = !GeneratedTree.defaultTreeExists();
        Map<String, JsonObject> filesToWrite = firstWrite ? document.files() : document.changedFiles();
        Map<String, String> texts = new TreeMap<>();
        filesToWrite.forEach((path, json) -> texts.put(path, PRETTY.toJson(json)));
        List<Path> toDelete = firstWrite ? staleClassFiles(root, document.files().keySet()) : removedClassFiles(root, document);

        Map<Path, Path> staged = new LinkedHashMap<>();
        Map<Path, String> targetRelative = new LinkedHashMap<>();
        Map<Path, byte[]> backups = new LinkedHashMap<>();
        List<Path> createdTargets = new ArrayList<>();
        List<Path> modifiedTargets = new ArrayList<>();
        List<String> written = new ArrayList<>();

        try {
            backUp(root);
            for (Map.Entry<String, String> entry : texts.entrySet()) {
                Path target = safePath(root, entry.getKey()).orElseThrow();
                Files.createDirectories(target.getParent());
                Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
                Files.writeString(tmp, entry.getValue(), StandardCharsets.UTF_8);
                staged.put(target, tmp);
                targetRelative.put(target, entry.getKey());
            }
            for (Path target : staged.keySet()) {
                if (Files.exists(target)) {
                    backups.put(target, Files.readAllBytes(target));
                }
            }
            for (Path deleteTarget : toDelete) {
                if (Files.exists(deleteTarget)) {
                    backups.put(deleteTarget, Files.readAllBytes(deleteTarget));
                }
            }
            for (Map.Entry<Path, Path> entry : staged.entrySet()) {
                Path target = entry.getKey();
                Path tmp = entry.getValue();
                boolean existed = Files.exists(target);
                moveReplacing(tmp, target);
                if (existed) {
                    modifiedTargets.add(target);
                } else {
                    createdTargets.add(target);
                }
                written.add(targetRelative.get(target));
            }
            for (Path deleteTarget : toDelete) {
                if (Files.deleteIfExists(deleteTarget)) {
                    modifiedTargets.add(deleteTarget);
                }
            }
        } catch (IOException | RuntimeException failure) {
            rollback(staged.values(), createdTargets, modifiedTargets, backups);
            CelestialSkillTree.LOGGER.error("[skill editor] could not write the tree to {}", root, failure);
            check.report().error(SOURCE, "", "could not write the tree files: " + failure.getMessage());
            return refused(check.report());
        }

        boolean loaded = !GeneratedTree.switchToDefault(server).hasErrors();
        return new Result(List.copyOf(written), check.report(), loaded);
    }

    public static Optional<Path> backUp(Path root) throws IOException {
        if (!Files.isDirectory(root)) {
            return Optional.empty();
        }
        Path copy = backups().resolve(LocalDateTime.now().format(BACKUP_NAME));
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path source : walk.filter(path -> !path.getFileName().toString().endsWith(".tmp")).toList()) {
                Path target = copy.resolve(root.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.write(target, Files.readAllBytes(source));
                }
            }
        }
        pruneBackups();
        return Optional.of(copy);
    }

    private static void pruneBackups() {
        try (Stream<Path> list = Files.list(backups())) {
            list.filter(Files::isDirectory).sorted(Comparator.reverseOrder()).skip(KEPT_BACKUPS).toList()
                    .forEach(TreeFolder::deleteBackup);
        } catch (IOException | UncheckedIOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not list the old backups: {}", failure.toString());
        }
    }

    private static void deleteBackup(Path backup) {
        try (Stream<Path> walk = Files.walk(backup)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        } catch (IOException | UncheckedIOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not delete the old backup {}: {}", backup, failure.toString());
        }
    }

    public static Optional<Path> safePath(Path root, String path) {
        boolean isTreeOrClassFile = path.equals(HandTreeJson.TREE_FILE)
                || (path.startsWith(HandTreeJson.CLASSES_DIR)
                && path.endsWith(EditorDocument.JSON)
                && !path.endsWith("/" + EditorDocument.JSON)
                && path.length() > HandTreeJson.CLASSES_DIR.length() + EditorDocument.JSON.length());
        boolean wellFormed = SAFE_PATH.matcher(path).matches()
                && !path.contains("..")
                && !path.startsWith("/")
                && !path.contains("//")
                && isTreeOrClassFile;
        if (!wellFormed) {
            return Optional.empty();
        }
        Path base = root.toAbsolutePath().normalize();
        Path resolved = base.resolve(path).normalize();
        return resolved.startsWith(base) && !resolved.equals(base) ? Optional.of(resolved) : Optional.empty();
    }

    private static List<Path> removedClassFiles(Path root, EditorDocument document) {
        return document.removedFiles().stream()
                .flatMap(path -> safePath(root, path).stream())
                .toList();
    }

    private static List<Path> staleClassFiles(Path root, Set<String> keepRelativePaths) {
        try {
            return classFiles(root).stream()
                    .filter(file -> !keepRelativePaths.contains(root.relativize(file).toString().replace('\\', '/')))
                    .toList();
        } catch (IOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not scan {} for stale files: {}", root, failure.getMessage());
            return List.of();
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void rollback(Iterable<Path> temps, List<Path> createdTargets, List<Path> modifiedTargets, Map<Path, byte[]> backups) {
        for (Path tmp : temps) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
        }
        for (Path created : createdTargets) {
            try {
                Files.deleteIfExists(created);
            } catch (IOException ignored) {
            }
        }
        for (Path modified : modifiedTargets) {
            byte[] original = backups.get(modified);
            if (original == null) {
                continue;
            }
            try {
                Files.createDirectories(modified.getParent());
                Files.write(modified, original);
            } catch (IOException rollbackFailure) {
                CelestialSkillTree.LOGGER.error("[skill editor] rollback failed for {}", modified, rollbackFailure);
            }
        }
    }

    private static Optional<JsonObject> readJsonObject(Path file, String relative) {
        try {
            JsonElement json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (json.isJsonObject()) {
                return Optional.of(json.getAsJsonObject());
            }
            CelestialSkillTree.LOGGER.warn("[skill editor] skipping non-object {}", relative);
            return Optional.empty();
        } catch (IOException | RuntimeException unreadable) {
            CelestialSkillTree.LOGGER.warn("[skill editor] skipping unreadable {}: {}", relative, unreadable.getMessage());
            return Optional.empty();
        }
    }

    private static Result refused(ValidationReport report) {
        return new Result(List.of(), report, false);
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
