package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeFile;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class TreeFolderGameTests {
    private static final String RELOAD_BATCH = "editor_reload";
    private static final String THEME = "celestialskilltree:arcanist/antidote";
    private static final double NUDGE = 0.75;

    private TreeFolderGameTests() {
    }

    private static SkillNodeDefinition themedNotable(Scenario scenario) {
        SkillGraphSnapshot graph = scenario.graph();
        return graph.nodes().values().stream().filter(node -> node.type() == NodeType.NOTABLE || node.type() == NodeType.MAJOR)
                .filter(node -> !node.traits().amplifiesNeighbours() && !node.cluster().equals(node.sector()))
                .min(Comparator.comparingDouble(node -> node.position().distanceTo(graph.node(node.sector() + "/hub")
                        .map(SkillNodeDefinition::position).orElse(node.position()))))
                .orElseThrow();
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

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void anInvalidCatalogWritesNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String before = scenario.graph().fingerprint();
            EditorDocument document = TreeFolder.currentDocument(scenario.server());
            document.apply(new EditorOperation.SetField(EditorDocument.Folder.THEMES.path(THEME), "/class",
                    new JsonPrimitive("celestialskilltree:no_such_class")));
            TreeFolder.Result result = TreeFolder.write(scenario.server(), document);
            scenario.check(result.report().hasErrors(), "the catalog is refused");
            scenario.check(result.written().isEmpty(), "nothing written: " + result.written());
            Path file = TreeFolder.folder().resolve(EditorDocument.Folder.THEMES.path(THEME));
            scenario.check(!Files.exists(file), "no file on disk");
            scenario.same(before, scenario.graph().fingerprint(), "the current tree stays");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void pathsOutsideThePackAreRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path root = TreeFolder.folder();
            for (String path : List.of("../x.json", "C:/x.json", "/etc/x", "a/../../b", "celestialskilltree/skill_themes/../../../x.json",
                    "celestialskilltree/skill_themes/A.json", "minecraft/recipe/x.json", "celestialskilltree\\skill_themes\\x.json")) {
                scenario.check(TreeFolder.safePath(root, path).isEmpty(), "refused: " + path);
            }
            Path accepted = TreeFolder.safePath(root, "celestialskilltree/skill_themes/arcanist/new_theme.json").orElseThrow();
            scenario.check(accepted.startsWith(root.toAbsolutePath().normalize()), "stays inside the pack: " + accepted);
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void disablingABundledThemeRemovesItFromTheTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String theme = themedNotable(scenario).cluster();
            EditorDocument document = TreeFolder.currentDocument(scenario.server());
            document.apply(new EditorOperation.RemoveEntry(EditorDocument.Folder.THEMES, theme));
            TreeFolder.Check check = TreeFolder.check(scenario.server(), document);
            scenario.check(!check.report().hasErrors(), "valid: " + check.report().errors());
            scenario.check(check.graph().orElseThrow().nodes().values().stream().noneMatch(node -> node.cluster().equals(theme)),
                    "gone from the tree");
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void playersGetPointsBackForSkillsThatLeft(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillNodeDefinition notable = themedNotable(scenario);
            String theme = notable.cluster();
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(player, path(notable.sector()) + "/hub", path(notable.id()));
            EditorDocument document = TreeFolder.currentDocument(scenario.server());
            document.apply(new EditorOperation.RemoveEntry(EditorDocument.Folder.THEMES, theme));
            SkillGraphSnapshot changed = TreeFolder.check(scenario.server(), document).graph().orElseThrow();
            Reconciler.Report report = Reconciler.reconcile(state, changed, Map.of());
            scenario.check(report.removed().contains(notable.id()), "the notable left: " + report.removed());
            scenario.check(report.refunded() > 0, "points come back");
            scenario.check(SkillService.treeChangedMessage(report).isPresent(), "the player is told");
        });
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    @GameTest(template = Scenario.EMPTY, batch = RELOAD_BATCH, timeoutTicks = 2400)
    public static void aValidEditReachesTheTreeAfterApply(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            deleteRecursively(pack);
            SkillNodeDefinition notable = scenario.graph().nodes().values().stream()
                    .filter(node -> node.type() == NodeType.NOTABLE && !node.traits().amplifiesNeighbours()).findFirst().orElseThrow();
            Vec2 pin = new Vec2(notable.position().x() + NUDGE, notable.position().y() + NUDGE);
            EditorDocument document = TreeFolder.currentDocument(scenario.server());
            document.apply(new EditorOperation.PinNode(notable.id(), pin.x(), pin.y()));
            TreeFolder.Result result = TreeFolder.write(scenario.server(), document);
            scenario.check(!result.report().hasErrors(), "accepted: " + result.report().errors());
            scenario.same(List.of(EditorDocument.LAYOUT), result.written(), "only the layout is written");
            scenario.check(TreeFile.exists(), "the tree is saved to the config");
            Set<String> skills = Set.copyOf(scenario.graph().nodes().keySet());
            whenDone(scenario, result.reload(), () -> {
                scenario.same(pin, SkillTreeManager.graph().orElseThrow().node(notable.id()).orElseThrow().position(), "the new position");
                scenario.same(skills, Set.copyOf(SkillTreeManager.graph().orElseThrow().nodes().keySet()), "the same tree, read from the file");
                deleteRecursively(pack);
                whenDone(scenario, TreeFolder.reload(scenario.server()), () -> scenario.same(notable.position(),
                        SkillTreeManager.graph().orElseThrow().node(notable.id()).orElseThrow().position(), "back as generated"));
            });
        });
    }
}
