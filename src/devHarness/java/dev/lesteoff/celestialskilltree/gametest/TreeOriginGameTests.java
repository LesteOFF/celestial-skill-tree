package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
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
import java.util.Map;

@PrefixGameTestTemplate(false)
public final class TreeOriginGameTests {
    private static final String BATCH = "tree_origin";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private TreeOriginGameTests() {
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
