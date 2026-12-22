package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
public final class EditorNetworkGameTests {
    private static final String BATCH = "editor_sessions";
    private static final int OWNER_LEVEL = 4;
    private static final int MAX_SERVERBOUND_BYTES = 32_767;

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
        return sent(player, Payloads.EditorOpen::decode).stream().anyMatch(Payloads.EditorOpen::unsaved);
    }

    private static <M> List<M> sent(ServerPlayer player, Function<FriendlyByteBuf, M> decoder) {
        if (!(player.connection.connection.channel() instanceof EmbeddedChannel channel)) {
            return List.of();
        }
        return channel.outboundMessages().stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(ClientboundCustomPayloadPacket.class::cast)
                .flatMap(packet -> decodedWhole(packet.getData(), decoder).stream())
                .toList();
    }

    private static <M> Optional<M> decodedWhole(FriendlyByteBuf packet, Function<FriendlyByteBuf, M> decoder) {
        FriendlyByteBuf message = new FriendlyByteBuf(packet.copy());
        try {
            message.readUnsignedByte();
            M decoded = decoder.apply(message);
            return message.isReadable() ? Optional.empty() : Optional.of(decoded);
        } catch (RuntimeException anotherMessage) {
            return Optional.empty();
        }
    }

    private static Payloads.EditorApplyPart throughTheWire(Scenario scenario, Payloads.EditorApplyPart part) {
        FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
        part.encode(wire);
        scenario.check(wire.readableBytes() < MAX_SERVERBOUND_BYTES, "each part fits in a packet to the server");
        return Payloads.EditorApplyPart.decode(wire);
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void aLargeApplyArrivesWholeInParts(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(player).isEmpty(), "holds the editor");
                String noise = new Random(1).ints(100_000, 'a', 'z').mapToObj(Character::toString).collect(Collectors.joining());
                byte[] files = EditorCodec.pack(Map.of(HandTreeJson.TREE_FILE, "[\"" + noise + "\"]"));
                UUID request = UUID.randomUUID();
                List<Payloads.EditorApplyPart> parts = new Payloads.EditorApply(request, SkillTreeManager.revision(), files).parts();
                scenario.check(parts.size() > 1, "a large change needs more than one packet");
                parts.forEach(part -> EditorSessions.onApplyPart(throughTheWire(scenario, part), player));
                Payloads.EditorResult result = sent(player, Payloads.EditorResult::decode).stream()
                        .filter(sent -> sent.requestId().equals(request)).findFirst().orElseThrow();
                scenario.same(EditorSessions.UNREADABLE, result.errors().get(0), "the whole file was read and refused for its content");
            } finally {
                forget(scenario, player);
            }
        });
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
