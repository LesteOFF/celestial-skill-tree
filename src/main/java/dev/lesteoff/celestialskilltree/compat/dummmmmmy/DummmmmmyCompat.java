package dev.lesteoff.celestialskilltree.compat.dummmmmmy;

import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;

public final class DummmmmmyCompat {
    public static final String MOD_ID = "dummmmmmy";
    private static final String CRIT_TRACKER = "net.mehvahdjukaar.dummmmmmy.common.ModEvents";

    private DummmmmmyCompat() {
    }

    public static void register() {
        Reflection.requireTypes(CRIT_TRACKER);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, SkillEvents.TreeCriticalHit.class,
                event -> OptionalEvents.guard(MOD_ID, () -> showAsCritical(event)));
    }

    private static void showAsCritical(SkillEvents.TreeCriticalHit event) {
        Reflection.callStatic(CRIT_TRACKER, "onEntityCriticalHit", event.getPlayer(), event.getVictim(), event.getMultiplier());
    }
}
