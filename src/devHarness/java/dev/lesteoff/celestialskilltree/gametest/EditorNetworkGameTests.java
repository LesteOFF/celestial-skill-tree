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
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class EditorNetworkGameTests {
    private static final String BATCH = "editor_sessions";
    private static final int OWNER_LEVEL = 4;
    private static final int MAX_SERVERBOUND_BYTES = 32_767;
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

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
                String huge = "{\"version\":1,\"classes\":[],\"padding\":\"" + "x".repeat(EditorCodec.MAX_FILE_BYTES) + "\"}";
                byte[] files = EditorCodec.pack(Map.of(HandTreeJson.TREE_FILE, huge));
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void toggleWithoutDefaultTreeAsksWithoutHoldingTheLock(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
            ServerPlayer player = owner(scenario);
            try {
                scenario.check(EditorSessions.toggle(player), "toggle succeeds without default tree");
                scenario.check(!EditorSessions.holds(player), "the lock waits for the start choice");
                scenario.check(!GeneratedTree.defaultTreeExists(), "toggle does not write default tree");
                scenario.check(EditorSessions.toggle(player), "toggling again asks again instead of switching off");
                scenario.check(!EditorSessions.holds(player), "still not held");
            } finally {
                forget(scenario, player);
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void acceptSwitchSwitchesWorldToDefault(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = owner(scenario);
            WorldSkillData data = WorldSkillData.of(scenario.server());
            try {
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                writeHandTree(TreeFolder.folder(), HandTreeConversion.fromScratch());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(scenario.server());
                scenario.check(!GeneratedTree.usesDefault(scenario.server()), "world starts drawn");

                scenario.check(EditorSessions.toggle(player), "toggle asks for switch confirmation");
                scenario.check(!EditorSessions.holds(player), "the lock waits for the confirmation");
                scenario.check(!GeneratedTree.usesDefault(scenario.server()), "still drawn before acceptance");

                scenario.check(EditorSessions.acceptSwitch(player), "acceptSwitch succeeds");
                scenario.check(GeneratedTree.usesDefault(scenario.server()), "world switched to default");
                scenario.same(1L, (long) SkillTreeManager.graph().orElseThrow().nodes().size(), "default tree active");
            } finally {
                forget(scenario, player);
                TreeFolderGameTests.deleteRecursively(TreeFolder.folder());
                data.setTreeOrigin(TreeOrigin.DRAWN);
                GeneratedTree.generateFor(scenario.server());
            }
        });
    }

    private record Chain(String root, String mid, String leaf) {
    }

    private static Chain findTwoHopChain(SkillGraphSnapshot graph) {
        Map<String, String> parent = new java.util.HashMap<>();
        Map<String, Integer> dist = new java.util.HashMap<>();
        Queue<String> queue = new ArrayDeque<>();
        for (String root : graph.roots()) {
            parent.put(root, root);
            dist.put(root, 0);
            queue.add(root);
        }
        while (!queue.isEmpty()) {
            String current = queue.poll();
            int d = dist.get(current);
            if (d == 2) {
                String mid = parent.get(current);
                String root = parent.get(mid);
                return new Chain(root, mid, current);
            }
            for (String next : graph.neighbours(current)) {
                if (!dist.containsKey(next)) {
                    dist.put(next, d + 1);
                    parent.put(next, current);
                    queue.add(next);
                }
            }
        }
        throw new IllegalStateException("no 2-hop chain found in graph");
    }

    private static boolean allocatedConnected(SkillGraphSnapshot graph, Set<String> allocated, String startRoot) {
        if (!allocated.contains(startRoot)) {
            return false;
        }
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new ArrayDeque<>();
        visited.add(startRoot);
        queue.add(startRoot);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (String next : graph.neighbours(current)) {
                if (allocated.contains(next) && visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return visited.equals(allocated);
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void grantWithPreviousOwnsThePath(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer editor = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(editor).isEmpty(), "editor holds lock");
                SkillGraphSnapshot graph = scenario.graph();
                Chain chain = findTwoHopChain(graph);
                PlayerSkillState state = ModAttachments.state(editor);
                LedgerService.grant(state, 5, 100, false);

                scenario.check(EditorSessions.grant(editor, chain.leaf(), true, true), "grant with previous succeeds");
                scenario.check(state.isAllocated(chain.leaf()), "target node is allocated");
                scenario.check(state.allocations().keySet().stream().anyMatch(id -> graph.nodes().get(id).isRoot()), "a root is allocated");
                String ownedRoot = state.startingRoot().orElseGet(() -> state.allocations().keySet().stream()
                        .filter(id -> graph.nodes().get(id).isRoot()).findFirst().orElseThrow());
                scenario.check(allocatedConnected(graph, state.allocations().keySet(), ownedRoot), "allocated nodes form connected path");
                scenario.same(5L, (long) state.availablePoints(), "availablePoints unchanged");
                scenario.check(state.ledgerHolds(), "ledger holds");
            } finally {
                forget(scenario, editor);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void ungrantWithFollowingClearsThem(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer editor = owner(scenario);
            try {
                scenario.check(EditorSessions.claim(editor).isEmpty(), "editor holds lock");
                SkillGraphSnapshot graph = scenario.graph();
                Chain chain = findTwoHopChain(graph);
                PlayerSkillState state = ModAttachments.state(editor);
                LedgerService.grant(state, 5, 100, false);
                scenario.check(EditorSessions.grant(editor, chain.root(), true, false), "grant root");
                scenario.check(EditorSessions.grant(editor, chain.mid(), true, false), "grant mid");
                scenario.check(EditorSessions.grant(editor, chain.leaf(), true, false), "grant leaf");
                int pointsBefore = state.availablePoints();

                scenario.check(EditorSessions.grant(editor, chain.mid(), false, true), "ungrant with following succeeds");
                scenario.check(!state.isAllocated(chain.mid()), "mid is no longer allocated");
                scenario.check(!state.isAllocated(chain.leaf()), "leaf is no longer allocated");
                scenario.check(state.isAllocated(chain.root()), "root is still allocated");
                scenario.same((long) pointsBefore, (long) state.availablePoints(), "availablePoints unchanged");
                scenario.check(state.ledgerHolds(), "ledger holds");
            } finally {
                forget(scenario, editor);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void grantIsRefusedForANonHolder(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer regular = scenario.player();
            ServerPlayer first = owner(scenario);
            ServerPlayer second = owner(scenario);
            try {
                String root = scenario.graph().roots().get(0);
                scenario.check(EditorSessions.claim(first).isEmpty(), "first claims lock");

                PlayerSkillState regularState = ModAttachments.state(regular);
                long regularRevision = regularState.stateRevision();
                scenario.check(!EditorSessions.grant(regular, root, true, false), "regular player refused");
                scenario.check(!regularState.isAllocated(root), "regular player state unchanged");
                scenario.same(regularRevision, regularState.stateRevision(), "regular player revision unchanged");

                PlayerSkillState secondState = ModAttachments.state(second);
                long secondRevision = secondState.stateRevision();
                scenario.check(!EditorSessions.grant(second, root, true, false), "non-holder op refused");
                scenario.check(!secondState.isAllocated(root), "non-holder state unchanged");
                scenario.same(secondRevision, secondState.stateRevision(), "non-holder revision unchanged");
            } finally {
                forget(scenario, regular, first, second);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = "editor_reload", timeoutTicks = 2400)
    public static void startViewTravelsToTheClient(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String classId = "celestialskilltree:test_start";
            String rootId = "celestialskilltree:test_start/hub";
            String targetId = "celestialskilltree:test_start/focus";
            String icon = "celestialskilltree:textures/skill_icons/hub_arcanist.png";
            HandTree.HandClass testClass = new HandTree.HandClass(classId, "Test Start", 0xFF336699, icon);
            HandTree.HandNode rootNode = new HandTree.HandNode(rootId, "root", Optional.of(classId), new Vec2(0.0, 0.0),
                    "Hub", "", icon, 1, 1, new JsonArray(), 1.0, Optional.empty(), Optional.empty(),
                    Optional.empty(), false, NodeTraits.NO_MULTIPLIER, new JsonObject(), Optional.empty());
            HandTree.HandNode targetNode = new HandTree.HandNode(targetId, "minor", Optional.of(classId), new Vec2(120.0, -60.0),
                    "Focus", "", icon, 1, 1, new JsonArray(), 1.0, Optional.empty(), Optional.empty(),
                    Optional.empty(), false, NodeTraits.NO_MULTIPLIER, new JsonObject(), Optional.empty());
            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(testClass),
                    List.of(rootNode, targetNode),
                    List.of(new HandTree.HandLink(rootId, targetId, "path", List.of(), false)),
                    List.of(),
                    Optional.of(targetId)
            );
            SkillGraphSnapshot assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, new ValidationReport()).orElseThrow();
            scenario.same(Optional.of(targetId), assembled.startView(), "assembled graph carries startView");
            try {
                byte[] encoded = GraphCodec.encode(assembled);
                SkillGraphSnapshot decoded = GraphCodec.decode(encoded);
                scenario.same(Optional.of(targetId), decoded.startView(), "decoded graph carries startView");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }

            Path pack = TreeFolder.folder();
            TreeFolderGameTests.deleteRecursively(pack);
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(tree));
            TreeFolder.Result result = TreeFolder.write(scenario.server(), document);
            scenario.check(!result.report().hasErrors(), "tree with start_view writes cleanly: " + result.report().errors());
            TreeFolderGameTests.whenDone(scenario, result.reload(), () -> {
                try {
                    scenario.same(Optional.of(targetId), SkillTreeManager.graph().orElseThrow().startView(),
                            "reloaded manager graph carries startView");
                } finally {
                    TreeFolderGameTests.deleteRecursively(pack);
                    WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
                    TreeFolderGameTests.whenDone(scenario, TreeFolder.reload(scenario.server()), () -> { });
                }
            });
        });
    }
}
