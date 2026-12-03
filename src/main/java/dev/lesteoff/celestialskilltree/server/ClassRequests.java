package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.classes.ClassIds;
import dev.lesteoff.celestialskilltree.classes.ClassPointRewards;
import dev.lesteoff.celestialskilltree.classes.ClassRules;
import dev.lesteoff.celestialskilltree.classes.ClassTree;
import dev.lesteoff.celestialskilltree.classes.ClassTrees;
import dev.lesteoff.celestialskilltree.classes.Milestones;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.network.ClassPayloads;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class ClassRequests {
    public static final String SUMMONER = ClassIds.SUMMONER;

    private ClassRequests() {
    }

    public static boolean isSummoner(ServerPlayer player) {
        return ModAttachments.classes(player).isActive(SUMMONER) && player.getAttributeValue(ModAttributes.SUMMON_CAP) > 0;
    }

    public static void onUnlock(ClassPayloads.UnlockClass message, IPayloadContext context) {
        sender(context).ifPresent(player -> ClassTrees.get(message.classId()).ifPresent(tree -> {
            ClassProgress progress = ModAttachments.classes(player);
            if (!unlockOffered(progress, tree.id())) {
                sendSync(player);
                return;
            }
            if (ClassRules.unlock(progress, tree) && progress.active().isEmpty() && !inCombat(player)) {
                progress.activate(tree.id(), ServerConfig.MAX_ACTIVE_CLASSES.get());
                EffectEngine.refresh(player);
            }
            sendSync(player);
        }));
    }

    public static void onActivate(ClassPayloads.ActivateClass message, IPayloadContext context) {
        sender(context).ifPresent(player -> {
            if (outOfCombat(player) && ClassTrees.get(message.classId()).isPresent()
                    && ModAttachments.classes(player).activate(message.classId(), ServerConfig.MAX_ACTIVE_CLASSES.get())) {
                EffectEngine.refresh(player);
            }
            sendSync(player);
        });
    }

    public static void onDeactivate(ClassPayloads.DeactivateClass message, IPayloadContext context) {
        sender(context).ifPresent(player -> {
            ClassProgress progress = ModAttachments.classes(player);
            if (progress.isActive(message.classId()) && outOfCombat(player)) {
                progress.deactivate(message.classId());
                EffectEngine.refresh(player);
            }
            sendSync(player);
        });
    }

    private static boolean unlockOffered(ClassProgress progress, String classId) {
        return ClassTrees.ascension().filter(ascension -> ascension.nodeUnlocking(classId)
                .filter(node -> ascension.reachable(node, ascension.held(progress))).isPresent()).isPresent();
    }

    private static boolean outOfCombat(ServerPlayer player) {
        if (inCombat(player)) {
            player.displayClientMessage(Component.translatable("class.celestialskilltree.in_combat"), true);
            return false;
        }
        return true;
    }

    public static void onBuy(ClassPayloads.BuyClassNode message, IPayloadContext context) {
        sender(context).ifPresent(player -> {
            Optional<ClassTree> tree = ClassTrees.get(message.classId());
            if (tree.isPresent() && ClassRules.buy(ModAttachments.classes(player), tree.get(), message.nodeId())) {
                EffectEngine.refresh(player);
            }
            sendSync(player);
        });
    }

    public static boolean inCombat(ServerPlayer player) {
        int window = ServerConfig.CLASS_SWAP_COMBAT_SECONDS.get() * SharedConstants.TICKS_PER_SECOND;
        int lastHit = Math.max(player.getLastHurtByMobTimestamp(), player.getLastHurtMobTimestamp());
        return lastHit > 0 && player.tickCount - lastHit < window;
    }

    public static void rewardKill(ServerPlayer owner, String victimSpecies) {
        reward(owner, victimSpecies, ServerConfig.CLASS_POINTS_PER_KILL.get());
    }

    public static void rewardExtraction(ServerPlayer owner, String species) {
        reward(owner, species, ServerConfig.CLASS_POINTS_PER_EXTRACTION.get());
    }

    private static void reward(ServerPlayer owner, String species, int base) {
        int granted = ClassPointRewards.awardIfActive(ModAttachments.classes(owner), SUMMONER, species, base,
                ServerConfig.CLASS_POINT_DECAY.get(), ServerConfig.CLASS_POINT_FLOOR.get());
        if (granted > 0) {
            sendSync(owner);
        }
    }

    public static void checkMilestones(ServerPlayer player) {
        PlayerSkillState state = ModAttachments.state(player);
        int totalNodes = SkillTreeManager.graph().map(graph -> graph.nodes().size()).orElse(0);
        int essence = Milestones.award(ServerConfig.milestones(), ModAttachments.classes(player), state.activeSpentPoints(),
                state.allocations().size(), totalNodes);
        if (essence > 0) {
            player.displayClientMessage(Component.translatable("ascension.celestialskilltree.milestone_reached", essence), false);
            sendSync(player);
        }
    }

    public static void sendSync(ServerPlayer player) {
        send(player, new ClassPayloads.ClassSync(ModAttachments.classes(player).copy()));
    }

    private static void sendTrees(ServerPlayer player) {
        send(player, new ClassPayloads.ClassTreesSync(ClassTrees.sources(), ClassTrees.ascensionSource(),
                ServerConfig.MILESTONES.get().stream().map(String::valueOf).toList()));
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            event.getRelevantPlayers().forEach(ClassRequests::reconcile);
        }
    }

    private static void reconcile(ServerPlayer player) {
        ClassProgress progress = ModAttachments.classes(player);
        progress.unlocked().forEach(classId -> ClassTrees.get(classId).ifPresent(tree -> ClassRules.prune(progress, tree)));
        progress.trimActive(ServerConfig.MAX_ACTIVE_CLASSES.get());
        checkMilestones(player);
        EffectEngine.refresh(player);
        sendTrees(player);
        sendSync(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sendSync(player);
        }
    }

    private static Optional<ServerPlayer> sender(IPayloadContext context) {
        return context.player() instanceof ServerPlayer player && SkillRequests.withinRateLimit(player) ? Optional.of(player) : Optional.empty();
    }
}
