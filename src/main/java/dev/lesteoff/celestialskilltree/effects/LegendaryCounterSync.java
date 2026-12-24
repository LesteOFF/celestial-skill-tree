package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class LegendaryCounterSync {
    private static final int PERIOD_TICKS = 5;
    private static final Map<UUID, Map<String, String>> LAST_SENT = new HashMap<>();

    private LegendaryCounterSync() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % PERIOD_TICKS == 0) {
            sendIfChanged(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
    }

    private static void sendIfChanged(ServerPlayer player) {
        Map<String, String> counters = LegendaryEffects.counters(player);
        if (counters.equals(LAST_SENT.getOrDefault(player.getUUID(), Map.of()))) {
            return;
        }
        LAST_SENT.put(player.getUUID(), counters);
        SkillService.send(player, new Payloads.LegendaryCounts(counters));
    }
}
