package dev.lesteoff.celestialskilltree.effects;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class Stillness {
    private static final double TOLERATED_DRIFT_SQUARED = 0.0025;
    private static final double TICKS_PER_SECOND = 20;
    private static final Map<UUID, Spot> SPOTS = new ConcurrentHashMap<>();

    private record Spot(Vec3 position, long since) {
    }

    private Stillness() {
    }

    static void watch(Player player) {
        SPOTS.merge(player.getUUID(), new Spot(player.position(), player.level().getGameTime()),
                (last, now) -> isSamePlace(last.position(), now.position()) ? last : now);
    }

    static double seconds(Player player) {
        Spot spot = SPOTS.get(player.getUUID());
        boolean stayed = spot != null && isSamePlace(spot.position(), player.position());
        return stayed ? (player.level().getGameTime() - spot.since()) / TICKS_PER_SECOND : 0;
    }

    static void forget(UUID playerId) {
        SPOTS.remove(playerId);
    }

    private static boolean isSamePlace(Vec3 before, Vec3 after) {
        return before.distanceToSqr(after) <= TOLERATED_DRIFT_SQUARED;
    }
}
