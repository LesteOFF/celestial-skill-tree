package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(CelestialSkillTree.MODID)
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
        String layout = "{\"pins\":{\"celestialskilltree:never_existed\":[1,2]}}";
        return new Payloads.EditorApply(UUID.randomUUID(), revision, EditorCodec.pack(Map.of(EditorDocument.LAYOUT, layout)));
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void aSecondEditorSeesTheLock(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer first = owner(scenario);
            ServerPlayer second = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(first).isEmpty(), "the first one gets the editor");
                scenario.same(first.getGameProfile().getName(), EditorSessions.claim(second).orElse(""), "the second sees who edits");
                Payloads.EditorResult result = EditorSessions.apply(second, pin(SkillTreeManager.revision()));
                scenario.same(EditorSessions.NOT_HOLDER, result.errors().get(0), "only the holder applies");
                EditorSessions.release(first);
                scenario.check(EditorSessions.claim(second).isEmpty(), "free again after the first closes");
            } finally {
                forget(scenario, first, second);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void aHolderWhoLostPermissionDoesNotLockTheEditor(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer first = owner(scenario);
            ServerPlayer second = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(first).isEmpty(), "the first one gets the editor");
                scenario.server().getPlayerList().getOps().remove(first.getGameProfile());
                scenario.check(EditorSessions.claim(second).isEmpty(), "the editor is free once its holder is no longer an owner");
                scenario.check(EditorSessions.holds(second), "the second one holds it");
            } finally {
                forget(scenario, first, second);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void anOversizedFileIsRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(player).isEmpty(), "holds the editor");
                String huge = "{\"pins\":{},\"padding\":\"" + "x".repeat(EditorCodec.MAX_FILE_BYTES) + "\"}";
                byte[] files = EditorCodec.pack(Map.of(EditorDocument.LAYOUT, huge));
                Payloads.EditorResult result = EditorSessions.apply(player,
                        new Payloads.EditorApply(UUID.randomUUID(), SkillTreeManager.revision(), files));
                scenario.check(!result.ok(), "refused");
                scenario.same(EditorSessions.TOO_BIG, result.errors().get(0), "the reason");
                scenario.check(!Files.exists(TreeFolder.folder()), "nothing written");
            } finally {
                forget(scenario, player);
            }
        });
    }
}
