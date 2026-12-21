package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class EditorNetworkGameTests {
    private static final String BATCH = "editor_sessions";
    private static final int OWNER_LEVEL = 4;

    private EditorNetworkGameTests() {
    }

    private static ServerPlayer owner(Scenario scenario) {
        ServerPlayer player = scenario.player();
        scenario.server().getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), OWNER_LEVEL, false));
        return player;
    }

    private static void forget(Scenario scenario, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            EditorSessions.release(player);
            scenario.server().getPlayerList().getOps().remove(player.getGameProfile());
        }
    }

    private static Payloads.EditorApply pin(int revision) {
        String tree = "{\"version\":1,\"classes\":[]}";
        return new Payloads.EditorApply(UUID.randomUUID(), revision, EditorCodec.pack(Map.of(HandTreeJson.TREE_FILE, tree)));
    }

    private static boolean sentUnsavedOpen(ServerPlayer player) {
        if (!(player.connection.getConnection().channel() instanceof EmbeddedChannel channel)) {
            return false;
        }
        return channel.outboundMessages().stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(ClientboundCustomPayloadPacket.class::cast)
                .map(ClientboundCustomPayloadPacket::payload)
                .filter(Payloads.EditorOpen.class::isInstance)
                .map(Payloads.EditorOpen.class::cast)
                .anyMatch(Payloads.EditorOpen::unsaved);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void aPlayerWithoutPermissionCannotApply(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            Payloads.EditorResult result = EditorSessions.apply(player, pin(SkillTreeManager.revision()));
            scenario.check(!result.ok(), "refused");
            scenario.same(EditorSessions.NO_PERMISSION, result.errors().get(0), "the reason");
            scenario.check(!Files.exists(TreeFolder.folder()), "nothing written");
            scenario.check(!EditorSessions.canEdit(player), "not an owner");
            forget(scenario, player);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void aStaleRevisionIsRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(player).isEmpty(), "holds the editor");
                Payloads.EditorResult result = EditorSessions.apply(player, pin(SkillTreeManager.revision() - 1));
                scenario.check(!result.ok(), "refused");
                scenario.same(EditorSessions.STALE, result.errors().get(0), "the reason");
            } finally {
                forget(scenario, player);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void startFromScratchSendsUnsavedTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
            ServerPlayer player = owner(scenario);
            try {
                scenario.check(EditorSessions.toggle(player), "toggle claims lock");
                scenario.check(EditorSessions.start(player, true), "start from scratch succeeds");
                scenario.check(!GeneratedTree.defaultTreeExists(), "start does not write to disk");
                scenario.check(sentUnsavedOpen(player), "sent EditorOpen with unsaved flag");
            } finally {
                forget(scenario, player);
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
            }
        });
    }
}
