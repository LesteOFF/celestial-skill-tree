package dev.lesteoff.celestialskilltree.compat.arsnouveau;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.entity.living.LivingEvent;

public final class ArsNouveauCompat {
    public static final String MOD_ID = "ars_nouveau";
    private static final String EVENTS = "com.hollingsworth.arsnouveau.api.event.";

    private ArsNouveauCompat() {
    }

    public static void register() {
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellCastEvent", ArsNouveauCompat::onGlyphCast);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellResolveEvent$Post", ArsNouveauCompat::onSpellResolve);
    }

    private static void onGlyphCast(LivingEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Triggers.fire(player, Triggers.ON_GLYPH_CAST, null);
        }
    }

    private static void onSpellResolve(Event event) {
        if (Reflection.field(event, "shooter") instanceof ServerPlayer player) {
            Triggers.fire(player, Triggers.ON_SPELL_RESOLVE, null);
        }
    }
}
