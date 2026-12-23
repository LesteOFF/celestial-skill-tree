package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@PrefixGameTestTemplate(false)
public final class TreeFolderGameTests {
    private static final String RELOAD_BATCH = "editor_reload";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String BATCH = "tree_origin";

    private TreeFolderGameTests() {
    }

    static void deleteRecursively(Path folder) {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            });
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static CompletableFuture<Void> reload(MinecraftServer server) {
        return server.reloadResources(server.getPackRepository().getSelectedIds());
    }

    static void whenDone(Scenario scenario, CompletableFuture<?> future, Runnable next) {
        if (future.isDone()) {
            future.join();
            next.run();
        } else {
            scenario.nextTick(() -> whenDone(scenario, future, next));
        }
    }

    static void writeRawFiles(Path folder, HandTree tree) throws IOException {
        for (Map.Entry<String, JsonObject> entry : HandTreeJson.files(tree).entrySet()) {
            Path target = folder.resolve(entry.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, PRETTY.toJson(entry.getValue()), StandardCharsets.UTF_8);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 2400)
    public static void applyingOverASavedTreeKeepsTheOldOne(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            deleteRecursively(pack);
            deleteRecursively(TreeFolder.backups());
            try {
                writeRawFiles(pack, HandTreeConversion.fromScratch());
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            EditorDocument document = TreeFolder.startDocument(scenario.server(), false, "en_us");
            TreeFolder.Result result = TreeFolder.write(scenario.server(), document);
            scenario.check(!result.report().hasErrors(), "accepted: " + result.report().errors());
            try (Stream<Path> kept = Files.list(TreeFolder.backups())) {
                scenario.check(kept.anyMatch(folder -> Files.isRegularFile(folder.resolve(HandTreeJson.TREE_FILE))), "the old tree is kept");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            deleteRecursively(pack);
            deleteRecursively(TreeFolder.backups());
            WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
            whenDone(scenario, reload(scenario.server()), () -> scenario.check(!Files.exists(pack), "back as generated"));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 1200)
    public static void anInvalidTreeWritesNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            deleteRecursively(pack);
            EditorDocument document = TreeFolder.startDocument(scenario.server(), true, "en_us");
            document.apply(new EditorOperation.RemoveNode("celestialskilltree:new_class/hub"));
            TreeFolder.Result result = TreeFolder.write(scenario.server(), document);
            scenario.check(result.report().hasErrors(), "the invalid tree is refused");
            scenario.check(result.written().isEmpty(), "nothing written: " + result.written());
            scenario.check(!Files.exists(pack.resolve(HandTreeJson.TREE_FILE)), "no tree.json on disk");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void aNewWorldUsesTheDefaultTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());
                data.setTreeOrigin(TreeOrigin.UNDECIDED);
                GeneratedTree.generateFor(server);

                scenario.same(TreeOrigin.DEFAULT, data.treeOrigin(), "new world adopts DEFAULT origin");
                scenario.check(GeneratedTree.usesDefault(server), "usesDefault is true");
                SkillGraphSnapshot graph = SkillTreeManager.graph().orElseThrow();
                scenario.check(graph.contains("celestialskilltree:new_class/hub"), "scratch hub loaded");
                scenario.same(1L, (long) graph.nodes().size(), "scratch tree has 1 node");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);
            }
        });
    }

    private static void writeHandTree(Path folder, HandTree tree) {
        try {
            for (Map.Entry<String, JsonObject> entry : HandTreeJson.files(tree).entrySet()) {
                Path target = folder.resolve(entry.getKey());
                Files.createDirectories(target.getParent());
                Files.writeString(target, PRETTY.toJson(entry.getValue()), StandardCharsets.UTF_8);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
