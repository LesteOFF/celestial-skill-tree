package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.TreeOrigin;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.CommunityTree;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import dev.lesteoff.celestialskilltree.server.SkillService;
import dev.lesteoff.celestialskilltree.server.TreeViewers;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;

@PrefixGameTestTemplate(false)
public final class PerformanceGameTests {
    private static final String COMMUNITY_BATCH = "community_sync";
    private static final String APPLY_BATCH = "editor_apply";
    private static final String HUB = "celestialskilltree:new_class/hub";
    private static final String HUB_FILE = "classes/new_class.json";
    private static final int DONATIONS = 10;
    private static final int CROPS = 49;
    private static final int TWO_SECONDS = 45;
    private static final int OWNER_LEVEL = 4;

    private PerformanceGameTests() {
    }

    static <P extends CustomPacketPayload> List<P> sent(ServerPlayer player, Class<P> type) {
        EmbeddedChannel channel = (EmbeddedChannel) player.connection.getConnection().channel();
        return channel.outboundMessages().stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(type::isInstance).map(type::cast).toList();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = COMMUNITY_BATCH, timeoutTicks = 200)
    public static void manyDonationsSendOneMessageToWhoIsLooking(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String star = CommunityTree.stars().getFirst().id();
            scenario.communityProgress(Map.of(star, 0L));
            ServerPlayer watching = scenario.player();
            ServerPlayer playing = scenario.player();
            scenario.after(TWO_SECONDS, () -> {
                TreeViewers.watchCommunity(watching);
                for (long xp = 1; xp <= DONATIONS; xp++) {
                    scenario.communityProgress(Map.of(star, xp));
                }
                scenario.after(TWO_SECONDS, () -> {
                    List<Payloads.CommunityProgressSync> received = sent(watching, Payloads.CommunityProgressSync.class);
                    scenario.same(2, received.size(), "one message for opening the screen and one for " + DONATIONS + " donations in a row");
                    scenario.same(DONATIONS, received.getLast().community().progress(star).orElseThrow().donated(), "the last total arrives");
                    scenario.same(0, sent(playing, Payloads.CommunityProgressSync.class).size(), "messages to who has the screen closed");
                });
            });
        });
    }

    private static <E extends Event> int posted(Class<E> type, Predicate<E> counted, Runnable action) {
        AtomicInteger count = new AtomicInteger();
        Consumer<E> counter = event -> {
            if (counted.test(event)) {
                count.incrementAndGet();
            }
        };
        NeoForge.EVENT_BUS.addListener(type, counter);
        try {
            action.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(counter);
        }
        return count.get();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theTreeIsSentOnceAndOnlyAgainWhenAsked(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            scenario.same(1, sent(player, Payloads.GraphSync.class).size(), "trees sent at login");
            scenario.same(1, sent(player, Payloads.StateSync.class).size(), "states sent at login");
            SkillService.resync(player);
            scenario.same(1, sent(player, Payloads.GraphSync.class).size(), "an unchanged tree is not sent again");
            scenario.same(2, sent(player, Payloads.StateSync.class).size(), "the state always is");
            SkillService.sendGraph(player);
            scenario.same(2, sent(player, Payloads.GraphSync.class).size(), "a player who asks gets the tree again");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void harvestingManyCropsAtOnceGrowsTheFieldOnce(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            CombatBugGameTests.equipLegendary(scenario, player, "colonist/gaias_step");
            Predicate<SkillEvents.TriggerFiring> own = event -> event.getPlayer() == player;
            scenario.same(1, posted(SkillEvents.TriggerFiring.class, own, () -> {
                for (int crop = 0; crop < CROPS; crop++) {
                    Triggers.fire(player, Triggers.ON_HARVEST, null);
                }
            }), "growths in the same tick");
            scenario.nextTick(() -> scenario.same(1, posted(SkillEvents.TriggerFiring.class, own,
                    () -> Triggers.fire(player, Triggers.ON_HARVEST, null)), "growths in the next tick"));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = APPLY_BATCH, timeoutTicks = 2400)
    public static void applyingInstallsTheTreeWithoutReloadingTheServer(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Path pack = TreeFolder.folder();
            TreeFolderGameTests.deleteRecursively(pack);
            ServerPlayer player = scenario.player();
            scenario.server().getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), OWNER_LEVEL, false));
            try {
                TreeFolderGameTests.writeRawFiles(pack, HandTreeConversion.fromScratch());
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            scenario.check(EditorSessions.claim(player).isEmpty(), "holds the editor");
            EditorDocument document = TreeFolder.currentDocument(scenario.server()).orElseThrow();
            document.apply(new EditorOperation.SetField(HUB_FILE, "/nodes/0/name", new JsonPrimitive("Renamed")));
            int graphsBefore = sent(player, Payloads.GraphSync.class).size();
            AtomicInteger reloads = new AtomicInteger();
            Consumer<AddReloadListenerEvent> countReload = event -> reloads.incrementAndGet();
            NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, countReload);
            Payloads.EditorResult result = EditorSessions.apply(player, new Payloads.EditorApply(UUID.randomUUID(), SkillTreeManager.revision(),
                    EditorCodec.pack(EditorDocument.toText(document.changedFiles()))));
            String installed = SkillTreeManager.graph().flatMap(graph -> graph.node(HUB)).map(node -> node.nameKey()).orElse("");
            scenario.after(TWO_SECONDS, () -> {
                NeoForge.EVENT_BUS.unregister(countReload);
                int graphsSent = sent(player, Payloads.GraphSync.class).size() - graphsBefore;
                int documentsSent = sent(player, Payloads.EditorOpen.class).size();
                EditorSessions.release(player);
                scenario.server().getPlayerList().getOps().remove(player.getGameProfile());
                TreeFolderGameTests.deleteRecursively(pack);
                TreeFolderGameTests.deleteRecursively(TreeFolder.backups());
                WorldSkillData.of(scenario.server()).setTreeOrigin(TreeOrigin.DRAWN);
                TreeFolderGameTests.whenDone(scenario, TreeFolderGameTests.reload(scenario.server()), () -> {
                    scenario.check(result.ok(), "applied: " + result.errors());
                    scenario.same("Renamed", installed, "the new tree is active right away");
                    scenario.same(0, reloads.get(), "full server reloads");
                    scenario.same(1, graphsSent, "trees sent to the player");
                    scenario.same(1, documentsSent, "documents sent back to the editor");
                });
            });
        });
    }
}
