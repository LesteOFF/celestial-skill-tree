package dev.lesteoff.celestialskilltree.compat.relics;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.registry.LivingFragmentItem;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RelicsCompat {
    public static final String MOD_ID = "relics";
    private static final String EXPERIENCE_EVENT = "it.hurts.sskirillss.relics.api.events.relic.leveling.RelicExperienceChangeEvent";
    private static final String LEGACY_EXPERIENCE_EVENT = "it.hurts.sskirillss.relics.api.events.leveling.ExperienceAddEvent";
    private static final Map<UUID, Double> FRACTIONS = new HashMap<>();

    private RelicsCompat() {
    }

    public static void register() {
        if (Reflection.exists(EXPERIENCE_EVENT)) {
            OptionalEvents.listen(MOD_ID, EXPERIENCE_EVENT,
                    (Event event) -> share(Reflection.call(event, "getDelta"), Reflection.call(event, "getBearer")));
            return;
        }
        Reflection.requireTypes(LEGACY_EXPERIENCE_EVENT);
        OptionalEvents.listen(MOD_ID, LEGACY_EXPERIENCE_EVENT,
                (Event event) -> share(Reflection.call(event, "getAmount"), Reflection.call(event, "getEntity")));
    }

    private static void share(Object experience, Object bearer) {
        double shared = ((Number) experience).doubleValue() * ServerConfig.RELIC_XP_SHARE.get();
        if (shared > 0 && bearer instanceof ServerPlayer player) {
            double owed = FRACTIONS.getOrDefault(player.getUUID(), 0.0) + shared;
            int whole = (int) owed;
            FRACTIONS.put(player.getUUID(), owed - whole);
            if (whole > 0) {
                player.giveExperiencePoints(whole);
                LivingFragmentItem.feed(player, whole);
            }
        }
    }
}
