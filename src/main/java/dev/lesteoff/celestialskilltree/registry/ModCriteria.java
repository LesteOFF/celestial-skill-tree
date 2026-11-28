package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.server.MilestoneTrigger;
import net.minecraft.advancements.CriteriaTriggers;

import java.util.function.Supplier;

public final class ModCriteria {
    private static final MilestoneTrigger MILESTONE_TRIGGER = new MilestoneTrigger();
    public static final Supplier<MilestoneTrigger> MILESTONE = () -> MILESTONE_TRIGGER;

    private ModCriteria() {
    }

    public static void register() {
        CriteriaTriggers.register(MILESTONE_TRIGGER);
    }
}
