package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class StolenNodes {

    private StolenNodes() {
    }

    public static Set<String> of(ServerPlayer player) {
        return Set.copyOf(ModAttachments.stolenNodes(player).keySet());
    }

    public static boolean stealNewest(ServerPlayer player, int seconds) {
        Optional<String> newest = newestHeld(player);
        newest.ifPresent(node -> {
            long returnsAt = player.serverLevel().getGameTime() + (long) seconds * SharedConstants.TICKS_PER_SECOND;
            ModAttachments.stolenNodes(player).put(node, returnsAt);
            EffectEngine.refresh(player);
            player.sendSystemMessage(Component.translatable("message.celestialskilltree.node_stolen", nameOf(node), seconds)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        });
        return newest.isPresent();
    }

    private static Optional<String> newestHeld(ServerPlayer player) {
        PlayerSkillState state = ModAttachments.state(player);
        Set<String> stolen = of(player);
        List<String> oldestFirst = state.orderedAllocations().stream().map(Allocation::nodeId)
                .filter(id -> !stolen.contains(id) && !state.startingRoot().map(id::equals).orElse(false)).toList();
        return oldestFirst.isEmpty() ? Optional.empty() : Optional.of(oldestFirst.get(oldestFirst.size() - 1));
    }

    private static Component nameOf(String nodeId) {
        return SkillTreeManager.graph().flatMap(graph -> graph.node(nodeId)).map(SkillNodeDefinition::nameKey)
                .<Component>map(Component::translatable).orElse(Component.literal(nodeId));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        boolean checksNow = event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer
                && event.player.tickCount % SharedConstants.TICKS_PER_SECOND == 0 && !ModAttachments.stolenNodes(event.player).isEmpty();
        if (checksNow) {
            returnDueNodes((ServerPlayer) event.player);
        }
    }

    private static void returnDueNodes(ServerPlayer player) {
        Map<String, Long> stolen = ModAttachments.stolenNodes(player);
        long now = player.serverLevel().getGameTime();
        if (stolen.values().removeIf(returnsAt -> returnsAt <= now)) {
            EffectEngine.refresh(player);
            player.sendSystemMessage(Component.translatable("message.celestialskilltree.node_returned").withStyle(ChatFormatting.AQUA));
        }
    }
}
