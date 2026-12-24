package dev.lesteoff.celestialskilltree.compat.ironsspellbooks;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.server.Discoveries;
import dev.lesteoff.celestialskilltree.text.EffectPhrases;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class IronsSpellbooksCompat {
    public static final String MOD_ID = "irons_spellbooks";
    private static final ResourceLocation MAX_MANA = ResourceLocation.fromNamespaceAndPath(MOD_ID, "max_mana");
    private static final String EVENTS = "io.redspace.ironsspellbooks.api.events.";
    private static final String SPELL_DISCOVERY = "celestialskilltree:spell/";
    private static final String MAGIC_DATA = "io.redspace.ironsspellbooks.api.magic.MagicData";
    private static final String SPELL_REGISTRY = "io.redspace.ironsspellbooks.api.registry.SpellRegistry";
    private static final String SYNC_MANA_PACKET = "io.redspace.ironsspellbooks.network.SyncManaPacket";

    private IronsSpellbooksCompat() {
    }

    public static void register() {
        Reflection.requireTypes(MAGIC_DATA, SPELL_REGISTRY, SYNC_MANA_PACKET);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellOnCastEvent", IronsSpellbooksCompat::onSpellCast);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellDamageEvent", IronsSpellbooksCompat::onSpellDamage);
        OptionalEvents.listen(MOD_ID, EVENTS + "ChangeManaEvent", IronsSpellbooksCompat::onManaChange);
        OptionalEvents.listen(MOD_ID, EVENTS + "SpellCooldownAddedEvent$Pre", IronsSpellbooksCompat::onCooldownAdded);
        Triggers.registerAction("restore_mana", (player, action) ->
                OptionalEvents.guarded(MOD_ID, false, () -> restoreMana(player, action)));
        Triggers.registerAction("blood_for_mana", (player, action) ->
                OptionalEvents.guarded(MOD_ID, false, () -> payManaWithBlood(player, action)));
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

    private static void onSpellCast(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || LegendaryEffects.isRecasting(player)) {
            return;
        }
        if ((int) Reflection.call(event, "getManaCost") > 0 && LegendaryEffects.shouldRefundMana(player)) {
            Reflection.call(event, "setManaCost", 0);
        }
        Triggers.fire(player, Triggers.ON_SPELL_CAST, null);
        String spellId = (String) Reflection.call(event, "getSpellId");
        Discoveries.reveal(player, SPELL_DISCOVERY + spellId.replace(':', '/'));
        recastIfTriggered(player, event, spellId);
    }

    private static void onSpellDamage(LivingEvent event) {
        if (event instanceof ICancellableEvent cancellable && cancellable.isCanceled()) {
            return;
        }
        Object source = Reflection.call(event, "getSpellDamageSource");
        if (source instanceof DamageSource damageSource
                && damageSource.getEntity() instanceof ServerPlayer player
                && event.getEntity() != player) {
            Triggers.fire(player, Triggers.ON_SPELL_RESOLVE, event.getEntity());
        }
    }

    private static void recastIfTriggered(ServerPlayer player, PlayerEvent event, String spellId) {
        if (!LegendaryEffects.tryStartRecast(player)) {
            return;
        }
        try {
            Object spell = Reflection.callStatic(SPELL_REGISTRY, "getSpell", spellId);
            if (spell == null) {
                return;
            }
            Object magicData = Reflection.callStatic(MAGIC_DATA, "getPlayerMagicData", player);
            int level = (int) Reflection.call(event, "getSpellLevel");
            Object castSource = Reflection.call(event, "getCastSource");
            Reflection.call(spell, "onCast", player.level(), level, player, castSource, magicData);
        } finally {
            LegendaryEffects.endRecast(player);
        }
    }

    private static void onManaChange(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Triggers.fireIfManaRanOut(player, (float) Reflection.call(event, "getOldMana"),
                    (float) Reflection.call(event, "getNewMana"), maxMana(player));
        }
    }

    private static double maxMana(ServerPlayer player) {
        return BuiltInRegistries.ATTRIBUTE.getHolder(MAX_MANA)
                .map(attribute -> EffectEngine.attributeValue(player, attribute)).orElse(0.0);
    }

    private static void onCooldownAdded(Event event) {
        boolean echoes = Reflection.call(event, "getEntity") instanceof ServerPlayer player
                && player.getRandom().nextDouble() < player.getAttributeValue(ModAttributes.SPELL_ECHO_CHANCE);
        if (echoes) {
            ((ICancellableEvent) event).setCanceled(true);
        }
    }

    private static double currentMana(ServerPlayer player) {
        Object magicData = Reflection.callStatic(MAGIC_DATA, "getPlayerMagicData", player);
        return (float) Reflection.call(magicData, "getMana");
    }

    private static double drainMana(ServerPlayer player, double amount) {
        Object magicData = Reflection.callStatic(MAGIC_DATA, "getPlayerMagicData", player);
        float current = (float) Reflection.call(magicData, "getMana");
        float used = (float) Math.min(current, amount);
        if (used <= 0f) {
            return 0.0;
        }
        Reflection.call(magicData, "setMana", Math.max(0f, current - used));
        CustomPacketPayload sync = (CustomPacketPayload) Reflection.construct(SYNC_MANA_PACKET, magicData);
        if (player.connection != null && player.connection.hasChannel(sync.type())) {
            PacketDistributor.sendToPlayer(player, sync);
        }
        return used;
    }

    private static boolean payManaWithBlood(ServerPlayer player, SkillEffect.Action action) {
        float price = (float) (action.amount() / EffectPhrases.MANA_PER_HEALTH);
        if (player.getHealth() <= price) {
            return false;
        }
        player.setHealth(player.getHealth() - price);
        return restoreMana(player, action);
    }

    private static boolean restoreMana(ServerPlayer player, SkillEffect.Action action) {
        afterTheCurrentManaChange(player, () -> {
            Object magicData = Reflection.callStatic(MAGIC_DATA, "getPlayerMagicData", player);
            Reflection.call(magicData, "addMana", (float) action.amount());
        });
        return true;
    }

    private static void afterTheCurrentManaChange(ServerPlayer player, Runnable change) {
        player.server.tell(new TickTask(player.server.getTickCount(), () -> OptionalEvents.guard(MOD_ID, change)));
    }
}
