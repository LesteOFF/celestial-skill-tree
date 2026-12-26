package dev.lesteoff.celestialskilltree.effects.summon;

import java.util.UUID;

public record AllyMark(UUID owner, String species, long summonedAt, boolean boss) {
    public static final AllyMark NONE = new AllyMark(new UUID(0, 0), "", 0, false);

    public boolean present() {
        return !species.isEmpty();
    }
}
