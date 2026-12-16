package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import net.minecraft.Util;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class TreeFolderGameTests {
    private static final String RELOAD_BATCH = "editor_reload";
    private static final double NUDGE = 0.75;
    private static final String ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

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

    static void whenDone(Scenario scenario, CompletableFuture<?> future, Runnable next) {
        if (future.isDone()) {
            future.join();
            next.run();
        } else {
            scenario.nextTick(() -> whenDone(scenario, future, next));
        }
    }

    private static HandTree.HandNode node(String id, String kind, Optional<String> classId, Vec2 position) {
        return new HandTree.HandNode(
                id,
                kind,
                classId,
                position,
                id,
                "",
                ICON,
                1,
                SkillNodeDefinition.SINGLE_RANK,
                new JsonArray(),
                1.0,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                NodeTraits.NO_MULTIPLIER,
                new JsonObject(),
                Optional.empty()
        );
    }

    private static void writeRawFiles(Path folder, HandTree tree) throws IOException {
        for (Map.Entry<String, JsonObject> entry : HandTreeJson.files(tree).entrySet()) {
            Path target = folder.resolve(entry.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, PRETTY.toJson(entry.getValue()), StandardCharsets.UTF_8);
        }
    }

    @GameTest(template = Scenario.EMPTY)
    public static void pathsOutsideThePackAreRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path root = TreeFolder.folder();
            for (String path : List.of("../x.json", "C:/x.json", "/etc/x", "a/../../b",
                    "celestialskilltree/skill_themes/a.json", "classes/../../x.json", "classes/A.json",
                    "classes/.json", "classes\\warrior.json")) {
                scenario.check(TreeFolder.safePath(root, path).isEmpty(), "refused: " + path);
            }
            for (String path : List.of(HandTreeJson.TREE_FILE, "classes/warrior.json", HandTreeJson.NO_CLASS_FILE)) {
                Path accepted = TreeFolder.safePath(root, path).orElseThrow();
                scenario.check(accepted.startsWith(root.toAbsolutePath().normalize()), "stays inside the pack: " + accepted);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 2400)
    public static void aValidEditReachesTheTreeAfterApply(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            deleteRecursively(pack);
            WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
            SkillNodeDefinition notable = scenario.graph().nodes().values().stream()
                    .filter(node -> node.type() == NodeType.NOTABLE)
                    .findFirst()
                    .orElseThrow();
            Vec2 moved = new Vec2(notable.position().x() + NUDGE, notable.position().y() + NUDGE);
            EditorDocument document = TreeFolder.startDocument(scenario.server(), false, "en_us");
            document.apply(new EditorOperation.MoveNode(notable.id(), moved));
            TreeFolder.Result result = TreeFolder.write(scenario.server(), document);
            scenario.check(!result.report().hasErrors(), "accepted: " + result.report().errors());
            scenario.check(Files.isRegularFile(pack.resolve(HandTreeJson.TREE_FILE)), "tree.json written");
            whenDone(scenario, result.reload(), () -> {
                scenario.same(moved, SkillTreeManager.graph().orElseThrow().node(notable.id()).orElseThrow().position(), "the new position");
                scenario.check(GeneratedTree.usesDefault(scenario.server()), "world uses default tree");
                deleteRecursively(pack);
                WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
                whenDone(scenario, TreeFolder.reload(scenario.server()), () -> scenario.same(notable.position(),
                        SkillTreeManager.graph().orElseThrow().node(notable.id()).orElseThrow().position(), "back as generated"));
            });
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 2400)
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
            whenDone(scenario, result.reload(), () -> {
                deleteRecursively(pack);
                deleteRecursively(TreeFolder.backups());
                WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
                whenDone(scenario, TreeFolder.reload(scenario.server()), () -> scenario.check(!Files.exists(pack), "back as generated"));
            });
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 1200)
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

    private static boolean readOnlyFilesRefuseReplacement() {
        return Util.getPlatform() == Util.OS.WINDOWS;
    }

    private static Path stagedCopy(Path file) {
        return file.resolveSibling(file.getFileName() + ".tmp");
    }

    private static void blockWrites(Path file) throws IOException {
        if (readOnlyFilesRefuseReplacement()) {
            Files.setAttribute(file, "dos:readonly", true);
        } else {
            Files.createDirectory(stagedCopy(file));
        }
    }

    private static void unblockWrites(Path file) throws IOException {
        if (readOnlyFilesRefuseReplacement()) {
            Files.setAttribute(file, "dos:readonly", false);
        } else {
            Files.delete(stagedCopy(file));
        }
    }

    @GameTest(template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 1200)
    public static void aFailedWriteKeepsThePreviousTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            try {
                deleteRecursively(pack);
                HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "Class A", 0xFF112233, ICON);
                HandTree.HandClass classB = new HandTree.HandClass("celestialskilltree:b", "Class B", 0xFF445566, ICON);
                String nodeA = "celestialskilltree:a/hub";
                String nodeB = "celestialskilltree:b/node";
                HandTree initial = new HandTree(
                        HandTree.VERSION,
                        List.of(classA, classB),
                        List.of(node(nodeA, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                                node(nodeB, "minor", Optional.of("celestialskilltree:b"), new Vec2(32.0, 0.0))),
                        List.of(new HandTree.HandLink(nodeA, nodeB, "path", List.of(), false)),
                        List.of(),
                        Optional.empty()
                );
                writeRawFiles(pack, initial);

                Path treePath = pack.resolve(HandTreeJson.TREE_FILE);
                Path pathA = pack.resolve("classes/a.json");
                Path pathB = pack.resolve("classes/b.json");
                byte[] originalTree = Files.readAllBytes(treePath);
                byte[] originalA = Files.readAllBytes(pathA);
                byte[] originalB = Files.readAllBytes(pathB);

                EditorDocument document = TreeFolder.currentDocument(scenario.server()).orElseThrow();
                document.apply(new EditorOperation.SetStartView(Optional.of(nodeA)));
                document.apply(new EditorOperation.MoveNode(nodeA, new Vec2(10.0, 10.0)));
                document.apply(new EditorOperation.MoveNode(nodeB, new Vec2(20.0, 20.0)));

                TreeFolder.Result result;
                blockWrites(pathB);
                try {
                    result = TreeFolder.write(scenario.server(), document);
                } finally {
                    unblockWrites(pathB);
                }

                scenario.check(result.report().hasErrors(), "failed write reports error");
                scenario.check(result.written().isEmpty(), "failed write reports nothing written");
                scenario.check(Arrays.equals(originalTree, Files.readAllBytes(treePath)), "tree.json restored byte-for-byte");
                scenario.check(Arrays.equals(originalA, Files.readAllBytes(pathA)), "classes/a.json restored byte-for-byte");
                scenario.check(Arrays.equals(originalB, Files.readAllBytes(pathB)), "classes/b.json kept byte-for-byte");
                try (Stream<Path> walk = Files.walk(pack)) {
                    List<Path> temps = walk.filter(path -> path.getFileName().toString().endsWith(".tmp")).toList();
                    scenario.check(temps.isEmpty(), "no .tmp files left behind: " + temps);
                }
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            } finally {
                deleteRecursively(pack);
                WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
            }
        });
    }
}
