package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class TreeOriginGameTests {
    private static final String BATCH = "tree_origin";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private TreeOriginGameTests() {
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void anOldWorldKeepsItsDrawnTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);

                SkillGraphSnapshot before = scenario.graph();
                Map<String, Vec2> positionsBefore = positions(before);

                SkillNodeDefinition root = before.nodes().values().stream()
                        .filter(SkillNodeDefinition::isRoot)
                        .filter(node -> minorNeighbour(before, node.id()).isPresent())
                        .findFirst()
                        .orElseThrow();
                SkillNodeDefinition neighbour = minorNeighbour(before, root.id()).orElseThrow();
                ServerPlayer player = scenario.blankPlayer();
                PlayerSkillState state = scenario.learn(player, stripNamespace(root.id()), stripNamespace(neighbour.id()));
                Map<String, Allocation> allocationsBefore = Map.copyOf(state.allocations());
                int availableBefore = state.availablePoints();

                CompoundTag legacyTag = data.save(new CompoundTag(), server.registryAccess());
                legacyTag.remove("tree_origin");
                WorldSkillData legacyLoaded = WorldSkillData.loadFromTag(legacyTag, server.registryAccess());
                scenario.same(TreeOrigin.DRAWN, legacyLoaded.treeOrigin(), "legacy tag with tree_draw loads as DRAWN");

                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());
                GeneratedTree.generateFor(server);

                scenario.same(TreeOrigin.DRAWN, data.treeOrigin(), "drawn world stays DRAWN");
                scenario.same(positionsBefore, positions(scenario.graph()), "graph IDs and positions unchanged");
                scenario.same(allocationsBefore, Map.copyOf(state.allocations()), "player allocations unchanged");
                scenario.same((long) availableBefore, (long) state.availablePoints(), "player available points unchanged");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void aMissingDefaultFallsBackToTheDraw(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DEFAULT);
                GeneratedTree.generateFor(server);

                scenario.same(TreeOrigin.DRAWN, data.treeOrigin(), "missing default falls back to DRAWN");
                scenario.check(!GeneratedTree.usesDefault(server), "usesDefault is false");
                SkillGraphSnapshot graph = SkillTreeManager.graph().orElseThrow();
                scenario.check(graph.nodes().size() > 1, "drawn tree has multiple nodes");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void useDefaultRefundsAndSwitches(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);

                SkillGraphSnapshot drawn = scenario.graph();
                SkillNodeDefinition root = drawn.nodes().values().stream()
                        .filter(SkillNodeDefinition::isRoot)
                        .filter(node -> minorNeighbour(drawn, node.id()).isPresent())
                        .findFirst()
                        .orElseThrow();
                SkillNodeDefinition neighbour = minorNeighbour(drawn, root.id()).orElseThrow();
                ServerPlayer player = scenario.blankPlayer();
                PlayerSkillState state = scenario.learn(player, stripNamespace(root.id()), stripNamespace(neighbour.id()));
                int totalPoints = state.totalPoints();
                int spentAfterBuying = state.activeSpentPoints();
                int availableAfterBuying = state.availablePoints();
                scenario.check(spentAfterBuying > 0, "learning skills spent points");
                scenario.same(2L, (long) state.allocations().size(), "learned 2 skills");
                scenario.same((long) totalPoints - spentAfterBuying, (long) availableAfterBuying, "available reduced by spent");

                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());

                int warningResult = execute(server, "celestialskilltree tree use_default");
                scenario.same(0L, (long) warningResult, "use_default without confirm returns 0");
                scenario.same(TreeOrigin.DRAWN, data.treeOrigin(), "use_default without confirm keeps DRAWN");
                scenario.check(scenario.graph().nodes().size() > 1, "use_default without confirm keeps drawn tree");
                scenario.same(2L, (long) state.allocations().size(), "use_default without confirm keeps allocations");

                int confirmResult = execute(server, "celestialskilltree tree use_default confirm");
                scenario.same(1L, (long) confirmResult, "use_default confirm returns 1");
                scenario.same(TreeOrigin.DEFAULT, data.treeOrigin(), "tree origin switched to DEFAULT");
                SkillGraphSnapshot active = SkillTreeManager.graph().orElseThrow();
                scenario.same(1L, (long) active.nodes().size(), "default tree has 1 node");
                scenario.check(active.contains("celestialskilltree:new_class/hub"), "default hub loaded");
                scenario.check(state.allocations().isEmpty(), "removed skills were refunded");
                scenario.same((long) totalPoints, (long) state.availablePoints(), "available points restored");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void resetDeletesTheFolderAndDraws(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());
                data.setTreeOrigin(TreeOrigin.DEFAULT);
                GeneratedTree.generateFor(server);
                scenario.same(1L, (long) scenario.graph().nodes().size(), "default tree active before reset");

                int result = execute(server, "celestialskilltree tree reset confirm");
                scenario.same(1L, (long) result, "reset confirm returns 1");
                scenario.check(!Files.exists(TreeFolder.folder()), "tree folder deleted");
                scenario.same(TreeOrigin.DRAWN, data.treeOrigin(), "tree origin returned to DRAWN");
                scenario.check(SkillTreeManager.graph().orElseThrow().nodes().size() > 1, "drawn tree restored");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void regenerateIsRefusedOnADefaultWorld(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());
                data.setTreeOrigin(TreeOrigin.DEFAULT);
                GeneratedTree.generateFor(server);

                scenario.same(0L, (long) execute(server, "celestialskilltree regenerate confirm"), "regenerate refused on DEFAULT");
                scenario.same(0L, (long) execute(server, "celestialskilltree tree size 20"), "tree size refused on DEFAULT");
                scenario.same(0L, (long) execute(server, "celestialskilltree tree rings 4"), "tree rings refused on DEFAULT");
                scenario.same(TreeOrigin.DEFAULT, data.treeOrigin(), "tree origin stays DEFAULT");
                SkillGraphSnapshot active = SkillTreeManager.graph().orElseThrow();
                scenario.same(1L, (long) active.nodes().size(), "1-node default tree stays active");
                scenario.check(active.contains("celestialskilltree:new_class/hub"), "default hub stays active");
            } finally {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(server);
            }
        });
    }

    private static int execute(MinecraftServer server, String command) {
        CommandSourceStack source = server.createCommandSourceStack().withPermission(3).withSuppressedOutput();
        try {
            return server.getCommands().getDispatcher().execute(command, source);
        } catch (CommandSyntaxException failure) {
            throw new GameTestAssertException("command failed: " + command + " (" + failure.getMessage() + ")");
        }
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

    private static Map<String, Vec2> positions(SkillGraphSnapshot graph) {
        Map<String, Vec2> result = new LinkedHashMap<>();
        graph.nodes().forEach((id, node) -> result.put(id, node.position()));
        return result;
    }

    private static Optional<SkillNodeDefinition> minorNeighbour(SkillGraphSnapshot graph, String nodeId) {
        return graph.neighbours(nodeId).stream()
                .map(graph::node)
                .flatMap(Optional::stream)
                .filter(node -> node.type() == NodeType.MINOR && node.requirements().isEmpty())
                .findFirst();
    }

    private static String stripNamespace(String id) {
        return id.substring(id.indexOf(':') + 1);
    }
}
