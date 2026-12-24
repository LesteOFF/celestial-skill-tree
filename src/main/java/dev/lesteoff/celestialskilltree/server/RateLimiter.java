package dev.lesteoff.celestialskilltree.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;

public final class RateLimiter {
    private final Map<UUID, long[]> windows = new HashMap<>();

    public boolean allow(UUID player, long serverTick, int perSecond) {
        long[] w = windows.computeIfAbsent(player, k -> new long[]{serverTick, 0});
        if (serverTick - w[0] >= SharedConstants.TICKS_PER_SECOND || serverTick < w[0]) {
            w[0] = serverTick;
            w[1] = 0;
        }
        return ++w[1] <= perSecond;
    }

    public void forget(UUID player) {
        windows.remove(player);
    }
}
