package dev.lesteoff.celestialskilltree.server;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SavedHealth {
    private static final Map<UUID, Float> HEALTH = new ConcurrentHashMap<>();

    private SavedHealth() {
    }

    public static void remember(UUID player, float health) {
        HEALTH.put(player, health);
    }

    static boolean restore(ServerPlayer player) {
        Float saved = HEALTH.remove(player.getUUID());
        if (saved == null) {
            return false;
        }
        if (saved > player.getHealth()) {
            player.setHealth(saved);
        }
        return true;
    }
}
