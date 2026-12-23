package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import dev.lesteoff.celestialskilltree.server.SkillRequests;
import dev.lesteoff.celestialskilltree.server.TreeViewers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

public final class NetworkSetup {
    public static final String VERSION = "21";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CelestialSkillTree.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static int nextId;

    private NetworkSetup() {
    }

    public static void register() {
        toServer(Payloads.RequestSync.class, Payloads.RequestSync::encode, Payloads.RequestSync::decode, SkillRequests::onRequestSync);
        toServer(Payloads.BuyPoint.class, Payloads.BuyPoint::encode, Payloads.BuyPoint::decode, SkillRequests::onBuyPoint);
        toServer(Payloads.ConfirmAllocation.class, Payloads.ConfirmAllocation::encode, Payloads.ConfirmAllocation::decode,
                SkillRequests::onConfirm);
        toServer(Payloads.RequestReset.class, Payloads.RequestReset::encode, Payloads.RequestReset::decode, SkillRequests::onReset);
        toServer(Payloads.RequestRefund.class, Payloads.RequestRefund::encode, Payloads.RequestRefund::decode, SkillRequests::onRefund);
        toServer(Payloads.ToggleNode.class, Payloads.ToggleNode::encode, Payloads.ToggleNode::decode, SkillRequests::onToggle);
        toServer(Payloads.DonateXp.class, Payloads.DonateXp::encode, Payloads.DonateXp::decode, SkillRequests::onDonate);
        toServer(Payloads.TreeViewing.class, Payloads.TreeViewing::encode, Payloads.TreeViewing::decode, TreeViewers::onViewing);
        toServer(Payloads.CommunityViewing.class, Payloads.CommunityViewing::encode, Payloads.CommunityViewing::decode,
                TreeViewers::onCommunityViewing);
        toServer(Payloads.UseBoon.class, Payloads.UseBoon::encode, Payloads.UseBoon::decode, SkillRequests::onUseBoon);
        toServer(Payloads.EditorApplyPart.class, Payloads.EditorApplyPart::encode, Payloads.EditorApplyPart::decode, EditorSessions::onApplyPart);
        toServer(Payloads.EditorStart.class, Payloads.EditorStart::encode, Payloads.EditorStart::decode, EditorSessions::onStart);
        toServer(Payloads.EditorSwitchAccepted.class, Payloads.EditorSwitchAccepted::encode, Payloads.EditorSwitchAccepted::decode, EditorSessions::onSwitchAccepted);
        toServer(Payloads.EditorGrant.class, Payloads.EditorGrant::encode, Payloads.EditorGrant::decode, EditorSessions::onGrant);
        toServer(Payloads.EditorReload.class, Payloads.EditorReload::encode, Payloads.EditorReload::decode, EditorSessions::onReload);
        toClient(Payloads.EditorClose.class, Payloads.EditorClose::encode, Payloads.EditorClose::decode,
                msg -> ClientHandlers.editorClose());
        toClient(Payloads.EditorOpen.class, Payloads.EditorOpen::encode, Payloads.EditorOpen::decode,
                msg -> ClientHandlers.editorOpen(msg));
        toClient(Payloads.EditorChooseStart.class, Payloads.EditorChooseStart::encode, Payloads.EditorChooseStart::decode,
                msg -> ClientHandlers.editorChooseStart());
        toClient(Payloads.EditorConfirmSwitch.class, Payloads.EditorConfirmSwitch::encode, Payloads.EditorConfirmSwitch::decode,
                msg -> ClientHandlers.editorConfirmSwitch());
        toClient(Payloads.EditorResult.class, Payloads.EditorResult::encode, Payloads.EditorResult::decode,
                msg -> ClientHandlers.editorResult(msg));
        toClient(Payloads.TreeViewer.class, Payloads.TreeViewer::encode, Payloads.TreeViewer::decode, msg -> ClientHandlers.viewer(msg));
        toClient(Payloads.RageBurst.class, Payloads.RageBurst::encode, Payloads.RageBurst::decode, msg -> ClientHandlers.rageBurst(msg));
        toClient(Payloads.RicochetTrail.class, Payloads.RicochetTrail::encode, Payloads.RicochetTrail::decode,
                msg -> ClientHandlers.ricochet(msg));
        toClient(Payloads.Gesture.class, Payloads.Gesture::encode, Payloads.Gesture::decode, msg -> ClientHandlers.gesture(msg));
        toClient(Payloads.Stargaze.class, Payloads.Stargaze::encode, Payloads.Stargaze::decode, msg -> ClientHandlers.stargaze());
        toClient(Payloads.GraphSync.class, Payloads.GraphSync::encode, Payloads.GraphSync::decode, msg -> ClientHandlers.graph(msg));
        toClient(Payloads.StateSync.class, Payloads.StateSync::encode, Payloads.StateSync::decode, msg -> ClientHandlers.state(msg));
        toClient(Payloads.CommunityProgressSync.class, Payloads.CommunityProgressSync::encode, Payloads.CommunityProgressSync::decode,
                msg -> ClientHandlers.community(msg));
        toClient(Payloads.TransactionResult.class, Payloads.TransactionResult::encode, Payloads.TransactionResult::decode,
                msg -> ClientHandlers.result(msg));
        toClient(Payloads.OpenScreen.class, Payloads.OpenScreen::encode, Payloads.OpenScreen::decode, msg -> ClientHandlers.open(msg));
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendToAll(Object message) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), message);
    }

    public static void sendToTracking(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }

    public static void sendToTrackingAndSelf(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), message);
    }

    private static <M> void toServer(Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, M> decoder,
                                     BiConsumer<M, ServerPlayer> handler) {
        CHANNEL.messageBuilder(type, nextId++, NetworkDirection.PLAY_TO_SERVER).encoder(encoder).decoder(decoder)
                .consumerMainThread((message, context) -> {
                    ServerPlayer sender = context.get().getSender();
                    if (sender != null) {
                        handler.accept(message, sender);
                    }
                }).add();
    }

    private static <M> void toClient(Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, M> decoder,
                                     Consumer<M> handler) {
        CHANNEL.messageBuilder(type, nextId++, NetworkDirection.PLAY_TO_CLIENT).encoder(encoder).decoder(decoder)
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> handler.accept(message)))
                .add();
    }
}
