package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class SoulSyncs {
    private SoulSyncs() {
    }

    public static SoulPayloads.SoulSync payload(ServerPlayer player) {
        return new SoulPayloads.SoulSync(ModAttachments.souls(player).copy(), Allies.usedSlots(player), ServerConfig.soulRules());
    }

    public static void send(ServerPlayer player) {
        SoulPayloads.SoulSync sync = payload(player);
        if (player.connection != null && player.connection.hasChannel(sync)) {
            PacketDistributor.sendToPlayer(player, sync);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }
}
