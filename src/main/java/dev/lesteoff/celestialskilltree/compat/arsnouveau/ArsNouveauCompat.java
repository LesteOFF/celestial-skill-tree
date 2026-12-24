package dev.lesteoff.celestialskilltree.compat.arsnouveau;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

public final class ArsNouveauCompat {
    public static final String MOD_ID = "ars_nouveau";
    private static final String EVENTS = "com.hollingsworth.arsnouveau.api.event.";
    private static final String CAPABILITIES = "com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry";

    private ArsNouveauCompat() {
    }

    public static void register() {
        Reflection.requireTypes(CAPABILITIES);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellCastEvent", ArsNouveauCompat::onGlyphCast);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellResolveEvent$Post", ArsNouveauCompat::onSpellResolve);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellCostCalcEvent$Post", ArsNouveauCompat::onSpellCostPost);
        OptionalEvents.listen(MOD_ID, EVENTS + "ManaRegenCalcEvent", ArsNouveauCompat::onManaRegen);
        LegendaryEffects.registerManaProvider(MOD_ID, new LegendaryEffects.ManaProvider() {
            @Override
            public double getMana(ServerPlayer player) {
                return OptionalEvents.guarded(MOD_ID, 0.0, () -> currentMana(player));
            }

            @Override
            public double consumeMana(ServerPlayer player, double amount) {
                return OptionalEvents.guarded(MOD_ID, 0.0, () -> drainMana(player, amount));
            }
        });
    }

    private static void onGlyphCast(LivingEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Triggers.fire(player, Triggers.ON_GLYPH_CAST, null);
        }
    }

    private static void onSpellCostPost(Event event) {
        Object context = Reflection.field(event, "context");
        if (context == null || !(Reflection.call(context, "getUnwrappedCaster") instanceof ServerPlayer player)
                || LegendaryEffects.isRecasting(player)) {
            return;
        }
        int cost = (int) Reflection.field(event, "currentCost");
        if (cost <= 0) {
            return;
        }
        if (LegendaryEffects.shouldRefundMana(player)) {
            Reflection.setField(event, "currentCost", 0);
            return;
        }
        double mana = currentMana(player);
        Triggers.fireIfManaRanOut(player, mana, mana - cost, maxMana(player));
    }

    private static void onManaRegen(LivingEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && LegendaryEffects.inLeyline(player)) {
            double regen = (double) Reflection.call(event, "getRegen");
            Reflection.call(event, "setRegen", regen * 2.0);
        }
    }

    private static void onSpellResolve(Event event) {
        if (!(Reflection.field(event, "shooter") instanceof ServerPlayer player)) {
            return;
        }
        if (!LegendaryEffects.isRecasting(player)) {
            Triggers.fire(player, Triggers.ON_SPELL_RESOLVE, null);
            recastIfTriggered(player, event);
        }
    }

    private static void recastIfTriggered(ServerPlayer player, Event event) {
        Object context = Reflection.field(event, "context");
        Object resolver = Reflection.field(event, "resolver");
        Object hitResult = Reflection.field(event, "rayTraceResult");
        if (context == null || resolver == null || hitResult == null || !LegendaryEffects.tryStartRecast(player)) {
            return;
        }
        try {
            Object clonedContext = Reflection.call(context, "clone");
            Object clonedResolver = Reflection.call(resolver, "getNewResolver", clonedContext);
            Reflection.call(clonedResolver, "onResolveEffect", player.level(), hitResult);
        } finally {
            LegendaryEffects.endRecast(player);
        }
    }

    private static double currentMana(ServerPlayer player) {
        Object manaCap = Reflection.callStatic(CAPABILITIES, "getMana", player);
        return manaCap == null ? 0.0 : (double) Reflection.call(manaCap, "getCurrentMana");
    }

    private static double maxMana(ServerPlayer player) {
        Object manaCap = Reflection.callStatic(CAPABILITIES, "getMana", player);
        return manaCap == null ? 0.0 : (int) Reflection.call(manaCap, "getMaxMana");
    }

    private static double drainMana(ServerPlayer player, double amount) {
        Object manaCap = Reflection.callStatic(CAPABILITIES, "getMana", player);
        if (manaCap == null) {
            return 0.0;
        }
        double current = (double) Reflection.call(manaCap, "getCurrentMana");
        double used = Math.min(current, amount);
        if (used <= 0.0) {
            return 0.0;
        }
        Reflection.call(manaCap, "removeMana", used);
        Triggers.fireIfManaRanOut(player, current, current - used, maxMana(player));
        return used;
    }
}
