package dev.lesteoff.celestialskilltree.registry;

import com.mojang.serialization.Codec;

import java.util.HashMap;
import java.util.Map;

public final class SkillCooldowns {
    public static final Codec<SkillCooldowns> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG)
            .xmap(SkillCooldowns::new, c -> c.expiry);
    private static final int MAX_ENTRIES = 512;

    private final Map<String, Long> expiry;

    public SkillCooldowns() {
        this(Map.of());
    }

    private SkillCooldowns(Map<String, Long> m) {
        this.expiry = new HashMap<>(m);
    }

    public boolean isReady(String key, long now) {
        Long until = expiry.get(key);
        return until == null || until <= now;
    }

    public boolean tryUse(String key, long now, int cooldownTicks) {
        if (!isReady(key, now)) {
            return false;
        }
        if (expiry.size() >= MAX_ENTRIES) {
            expiry.values().removeIf(t -> t <= now);
        }
        if (cooldownTicks > 0) {
            expiry.put(key, now + cooldownTicks);
        }
        return true;
    }

    public void release(String key) {
        expiry.remove(key);
    }

    public void clear() {
        expiry.clear();
    }
}
