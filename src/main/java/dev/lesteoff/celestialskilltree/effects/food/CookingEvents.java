package dev.lesteoff.celestialskilltree.effects.food;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.BossRewards;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModDataComponents;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

public final class CookingEvents {
    private static final ThreadLocal<Integer> PAUSES = ThreadLocal.withInitial(() -> 0);

    private CookingEvents() {
    }

    public static void onCrafted(ItemStack stack, Level level, Player player) {
        if (PAUSES.get() == 0) {
            mark(stack, level, player);
        }
    }

    public static void beforeQuickMove(Slot slot, Player player) {
        if (!(slot instanceof MerchantResultSlot) && !slot.mayPlace(slot.getItem())) {
            mark(slot.getItem(), player.level(), player);
        }
        pause();
    }

    public static void pause() {
        PAUSES.set(PAUSES.get() + 1);
    }

    public static void resume() {
        PAUSES.set(Math.max(0, PAUSES.get() - 1));
    }

    public static void resumeAll() {
        PAUSES.remove();
    }

    private static void mark(ItemStack stack, Level level, Player player) {
        if (level.isClientSide() || !BossRewards.isRealPlayer(player) || !stack.has(DataComponents.FOOD)
                || stack.has(ModDataComponents.COOKED)) {
            return;
        }
        ServerPlayer cook = (ServerPlayer) player;
        Triggers.fire(cook, Triggers.ON_COOK, null);
        List<CookedFood.Seasoning> seasonings = seasoningsFor(stack, cook);
        if (OwnQuality.deferredToQualityFood()) {
            if (!seasonings.isEmpty()) {
                stack.set(ModDataComponents.COOKED, CookedFood.of(0, seasonings));
            }
            LegendaryEffects.applyDoubleCook(cook, stack);
            return;
        }
        int quality = FoodQuality.roll(cook.getRandom()::nextDouble, EffectEngine.attributeValue(cook, ModAttributes.COOKING_QUALITY),
                ServerConfig.QUALITY_STEP.get());
        if (quality > 0) {
            stack.set(ModDataComponents.COOKED, CookedFood.of(quality, seasonings));
        }
        LegendaryEffects.applyDoubleCook(cook, stack);
    }

    private static List<CookedFood.Seasoning> seasoningsFor(ItemStack stack, ServerPlayer cook) {
        List<SkillEffect.Seasoning> known = EffectEngine.build(cook).seasonings().stream().map(CompiledBuild.Keyed::effect).toList();
        int slots = (int) EffectEngine.attributeValue(cook, ModAttributes.SEASONING_SLOTS);
        double lasting = 1 + EffectEngine.attributeValue(cook, ModAttributes.SEASONING_DURATION);
        return CookedFood.pick(known, tag -> stack.is(ModTags.itemTag(tag)), slots).stream().map(seasoning -> seasoning.lasting(lasting)).toList();
    }
}
