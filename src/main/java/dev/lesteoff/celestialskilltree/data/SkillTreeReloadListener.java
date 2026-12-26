package dev.lesteoff.celestialskilltree.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.classes.AscensionTree;
import dev.lesteoff.celestialskilltree.classes.ClassCatalogs;
import dev.lesteoff.celestialskilltree.classes.ClassTrees;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.generation.CatalogEditor;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.CommunityParser;
import dev.lesteoff.celestialskilltree.graph.CommunityTier;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.ModRequirement;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SignParser;
import dev.lesteoff.celestialskilltree.graph.SkillSign;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

public final class SkillTreeReloadListener extends SimplePreparableReloadListener<SkillTreeReloadListener.Prepared> {
    private static final String JSON_SUFFIX = ".json";
    private static final String MAIN_FILE_ID = "celestialskilltree:main";
    private static final String LAYOUT_DIRECTORY = "skill_layout";
    static final String MIGRATIONS = "skill_migrations";

    public record Prepared(Map<String, String> migrations, List<String> errors,
                           Map<String, JsonElement> signFiles, Map<String, JsonElement> communityFiles,
                           Map<String, JsonElement> classFiles, Optional<JsonElement> ascensionFile,
                           CatalogSources catalog, Optional<JsonElement> layout) {
    }

    @Override
    protected Prepared prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        List<String> errors = new ArrayList<>();
        Map<String, String> migrations = new TreeMap<>();
        read(resourceManager, MIGRATIONS, errors)
                .forEach((fileId, json) -> readMigrations(MIGRATIONS + "/" + fileId, json, migrations, errors));
        List<String> signReadErrors = new ArrayList<>();
        Map<String, JsonElement> signFiles = read(resourceManager, "skill_signs", signReadErrors);
        Map<String, JsonElement> communityFiles = read(resourceManager, "skill_community", signReadErrors);
        Map<String, JsonElement> classFiles = read(resourceManager, ClassCatalogs.FOLDER, signReadErrors);
        Optional<JsonElement> ascensionFile = Optional.ofNullable(read(resourceManager, AscensionTree.FOLDER, signReadErrors).get(MAIN_FILE_ID));
        signReadErrors.forEach(error -> CelestialSkillTree.LOGGER.error("[skill signs] {}", error));
        return new Prepared(migrations, errors, signFiles, communityFiles, classFiles, ascensionFile,
                readCatalog(resourceManager, errors), readLayout(resourceManager, errors));
    }

    public static Optional<JsonElement> readLayout(ResourceManager resourceManager, List<String> errors) {
        return Optional.ofNullable(read(resourceManager, LAYOUT_DIRECTORY, errors, mod -> true).get(MAIN_FILE_ID));
    }

    public static LayoutOverrides layout(Optional<JsonElement> file, String treeId, ValidationReport report) {
        if (file.isEmpty() || CatalogParser.isDisabled(file.get())) {
            return LayoutOverrides.EMPTY;
        }
        if (!file.get().isJsonObject()) {
            report.error(LayoutParser.SOURCE, "", "file must be a JSON object");
            return LayoutOverrides.EMPTY;
        }
        return LayoutParser.parse(file.get().getAsJsonObject(), McKnownIds.INSTANCE, treeId, report);
    }

    private static void readMigrations(String source, JsonElement file, Map<String, String> migrations, List<String> errors) {
        try {
            JsonObject entries = file.getAsJsonObject().getAsJsonObject("migrations");
            for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                String from = entry.getKey();
                String to = entry.getValue().getAsString();
                if (Ids.isValid(from) && Ids.isValid(to)) {
                    migrations.put(from, to);
                } else {
                    errors.add(source + ": invalid id in '" + from + "' -> '" + to + "'");
                }
            }
        } catch (RuntimeException unreadable) {
            errors.add(source + ": " + unreadable.getMessage());
        }
    }

    public static CatalogSources readCatalog(ResourceManager resourceManager, List<String> errors) {
        Predicate<String> anyMod = mod -> true;
        Optional<JsonElement> rules = Optional.ofNullable(read(resourceManager, "skill_rules", errors, anyMod).get(MAIN_FILE_ID));
        List<String> profileErrors = new ArrayList<>();
        var profiles = read(resourceManager, "skill_specializations", profileErrors, anyMod);
        profileErrors.forEach(error -> CelestialSkillTree.LOGGER.warn("[skill tree] {}", error));
        return new CatalogSources(read(resourceManager, "skill_classes", errors, anyMod),
                read(resourceManager, "skill_themes", errors, anyMod), read(resourceManager, "skill_keystones", errors, anyMod),
                read(resourceManager, "skill_legendaries", errors, anyMod), rules, java.util.Set.of(),
                profiles);
    }

    private static Map<String, JsonElement> read(ResourceManager resourceManager, String directory, List<String> errors) {
        return read(resourceManager, directory, errors, ModList.get()::isLoaded);
    }

    private static Map<String, JsonElement> read(ResourceManager resourceManager, String directory, List<String> errors,
                                                 Predicate<String> isModLoaded) {
        Map<String, JsonElement> files = new HashMap<>();
        Map<ResourceLocation, Resource> resources = resourceManager.listResources(directory,
                location -> location.getPath().endsWith(JSON_SUFFIX));
        resources.forEach((location, resource) -> {
            String path = location.getPath();
            String id = location.getNamespace() + ":" + path.substring(directory.length() + 1, path.length() - JSON_SUFFIX.length());
            try (Reader reader = resource.openAsReader()) {
                JsonElement file = JsonParser.parseReader(reader);
                if (ModRequirement.isMet(file, isModLoaded)) {
                    files.put(id, file);
                }
            } catch (Exception unreadable) {
                errors.add(directory + "/" + id + " (pack " + resource.sourcePackId() + "): unreadable JSON: " + unreadable.getMessage());
            }
        });
        return files;
    }

    @Override
    protected void apply(Prepared prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        applyCatalog(prepared);
        installSigns(prepared.signFiles());
        installCommunityTiers(prepared.communityFiles());
        installClassTrees(prepared.classFiles());
        ClassTrees.installAscension(prepared.ascensionFile()).errors()
                .forEach(issue -> CelestialSkillTree.LOGGER.error("[ascension tree] {}", issue));
    }

    private static void installClassTrees(Map<String, JsonElement> classFiles) {
        ValidationReport report = ClassTrees.install(classFiles, McKnownIds.INSTANCE);
        report.errors().forEach(issue -> CelestialSkillTree.LOGGER.error("[class trees] {}", issue));
        CelestialSkillTree.LOGGER.info("Class trees loaded: {}", ClassTrees.all().size());
    }

    public static CatalogParser.Outcome parseCatalog(CatalogSources sources) {
        return new CatalogParser(McKnownIds.INSTANCE).parse(withChangesFromOtherMods(sources));
    }

    public static CatalogSources withChangesFromOtherMods(CatalogSources sources) {
        Predicate<String> isModLoaded = ModList.get()::isLoaded;
        CatalogEditor editor = new CatalogEditor(sources.availableWith(isModLoaded), isModLoaded);
        SkillEvents.post(new SkillEvents.CatalogLoading(editor));
        return editor.sources();
    }

    private static void applyCatalog(Prepared prepared) {
        ValidationReport layoutReport = new ValidationReport();
        LayoutOverrides layout = layout(prepared.layout(), SkillTreeManager.TREE_ID, layoutReport);
        GeneratedTree.accept(parseCatalog(prepared.catalog()), layout, layoutReport, prepared.errors(), prepared.migrations());
        prepared.errors().forEach(error -> CelestialSkillTree.LOGGER.error("[skill tree] {}", error));
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            GeneratedTree.generateFor(server);
        }
    }

    private static void installCommunityTiers(Map<String, JsonElement> communityFiles) {
        ValidationReport report = new ValidationReport();
        List<CommunityTier> tiers = new CommunityParser(McKnownIds.INSTANCE).parse(communityFiles, report);
        report.errors().forEach(issue -> CelestialSkillTree.LOGGER.error("[skill community] {}", issue));
        report.warnings().forEach(issue -> CelestialSkillTree.LOGGER.warn("[skill community] {}", issue));
        SkillTreeManager.installCommunityTiers(tiers);
        CelestialSkillTree.LOGGER.info("Community tiers loaded: {}", tiers.size());
    }

    private static void installSigns(Map<String, JsonElement> signFiles) {
        ValidationReport report = new ValidationReport();
        List<SkillSign> signs = new SignParser(McKnownIds.INSTANCE, ModList.get()::isLoaded).parse(signFiles, report);
        report.errors().forEach(issue -> CelestialSkillTree.LOGGER.error("[skill signs] {}", issue));
        report.warnings().forEach(issue -> CelestialSkillTree.LOGGER.warn("[skill signs] {}", issue));
        SkillTreeManager.installSigns(signs);
        CelestialSkillTree.LOGGER.info("Skill signs loaded: {}", signs.size());
    }

    static void logResult(SkillTreeManager.LoadResult result) {
        switch (result) {
            case APPLIED -> CelestialSkillTree.LOGGER.info("Skill tree loaded: {} nodes, revision {}",
                    SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0), SkillTreeManager.revision());
            case KEPT_PREVIOUS -> CelestialSkillTree.LOGGER.error("Skill tree reload rejected; keeping the last valid tree (revision {})",
                    SkillTreeManager.revision());
            case FAILED -> CelestialSkillTree.LOGGER.error("No valid skill tree available; skill features are disabled until a valid tree loads");
        }
    }

    public static Map<NodeType, Integer> costOverrides() {
        Map<NodeType, Integer> overrides = new EnumMap<>(NodeType.class);
        if (ServerConfig.SPEC.isLoaded()) {
            overrides.put(NodeType.MINOR, ServerConfig.COST_MINOR.get());
            overrides.put(NodeType.NOTABLE, ServerConfig.COST_NOTABLE.get());
            overrides.put(NodeType.MAJOR, ServerConfig.COST_NOTABLE.get());
            overrides.put(NodeType.KEYSTONE, ServerConfig.COST_KEYSTONE.get());
            overrides.put(NodeType.ROOT, ServerConfig.COST_ROOT.get());
        }
        return overrides;
    }
}
