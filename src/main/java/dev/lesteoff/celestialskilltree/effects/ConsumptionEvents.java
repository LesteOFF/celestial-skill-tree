package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodTag;
import dev.lesteoff.celestialskilltree.effects.food.CookedMeals;
import dev.lesteoff.celestialskilltree.effects.food.EnrichedFoodTag;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class ConsumptionEvents {
    private static final Map<UUID, Map<MobEffect, Integer>> EFFECTS_BEFORE_MEAL = new HashMap<>();
    private static final Map<ServerPlayer, BlockMeal> BLOCK_BEFORE_BITE = new HashMap<>();
    private static final int STRONGEST_RESISTANCE_AMPLIFIER = 3;

    private ConsumptionEvents() {
    }

    private record BlockMeal(ServerLevel level, BlockPos pos, BlockState state, int foodLevel) {
        boolean eaten(ServerPlayer eater) {
            return eater.getFoodData().getFoodLevel() > foodLevel && level.getBlockState(pos) != state;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeBlockBite(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level && BossRewards.isRealPlayer(event.getEntity())
                && event.getEntity().getFoodData().needsFood()) {
            BLOCK_BEFORE_BITE.putIfAbsent((ServerPlayer) event.getEntity(),
                    new BlockMeal(level, event.getPos(), level.getBlockState(event.getPos()), event.getEntity().getFoodData().getFoodLevel()));
        }
    }

    @SubscribeEvent
    public static void afterBlockBites(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BLOCK_BEFORE_BITE.isEmpty()) {
            return;
        }
        Map<ServerPlayer, BlockMeal> bites = Map.copyOf(BLOCK_BEFORE_BITE);
        BLOCK_BEFORE_BITE.clear();
        bites.forEach((eater, meal) -> {
            if (meal.eaten(eater)) {
                Triggers.fire(eater, "on_eat", null);
            }
        });
    }

    private static boolean isMeal(ItemStack stack) {
        return !(stack.getItem() instanceof PotionItem)
                && (feeds(stack) || stack.getUseAnimation() == UseAnim.DRINK);
    }

    public static boolean feeds(ItemStack stack) {
        return stack.isEdible() || stack.getUseAnimation() == UseAnim.EAT;
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        EFFECTS_BEFORE_MEAL.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player && isMeal(event.getItem())) {
            Map<MobEffect, Integer> active = new HashMap<>();
            player.getActiveEffects().forEach(effect -> active.put(effect.getEffect(), effect.getDuration()));
            EFFECTS_BEFORE_MEAL.put(player.getUUID(), active);
        }
    }

    @SubscribeEvent
    public static void onUseStop(LivingEntityUseItemEvent.Stop event) {
        EFFECTS_BEFORE_MEAL.remove(event.getEntity().getUUID());
    }

    private static void finishMeal(ServerPlayer player, ItemStack meal, Map<MobEffect, Integer> before) {
        CookedFoodTag.read(meal).ifPresent(cooked -> CookedMeals.apply(player, cooked));
        EnrichedFoodTag.feed(player, meal);
        double bonus = EffectEngine.attributeValue(player, ModAttributes.POTION_DURATION);
        if (bonus != 0) {
            for (MobEffectInstance active : List.copyOf(player.getActiveEffects())) {
                boolean gainedFromMeal = active.getDuration() > before.getOrDefault(active.getEffect(), 0);
                if (gainedFromMeal && active.getEffect().isBeneficial() && !active.getEffect().isInstantenous()) {
                    player.addEffect(new MobEffectInstance(active.getEffect(), (int) Math.max(1, Math.round(active.getDuration() * (1.0 + bonus))),
                            active.getAmplifier(), active.isAmbient(), active.isVisible(), active.showIcon()));
                }
            }
        }
        if (feeds(meal)) {
            Triggers.fire(player, "on_eat", null);
        }
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        Map<MobEffect, Integer> beforeMeal = EFFECTS_BEFORE_MEAL.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer eater && beforeMeal != null && isMeal(event.getItem())) {
            finishMeal(eater, event.getItem(), beforeMeal);
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getItem().getItem() instanceof PotionItem)) {
            return;
        }
        boolean anyBeneficial = false;
        double bonus = EffectEngine.attributeValue(player, ModAttributes.POTION_DURATION);
        boolean perpetual = LegendaryEffects.hasPerpetualPotion(player);
        int extraLevel = LegendaryEffects.potionAmplifyBonus(player);
        for (MobEffectInstance drunk : PotionUtils.getMobEffects(event.getItem())) {
            if (drunk.getEffect().isBeneficial()) {
                anyBeneficial = true;
                if (drunk.getEffect().isInstantenous()) {
                    if (extraLevel > 0) {
                        drunk.getEffect().applyInstantenousEffect(player, player, player, drunk.getAmplifier(), 1.0);
                    }
                } else {
                    enhanceDrunkEffect(player, drunk, bonus, perpetual, extraLevel);
                }
            }
        }
        LegendaryEffects.onPotionDrunk(player);
        if (anyBeneficial) {
            Triggers.fire(player, "on_potion", null);
        }
    }

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getEffectInstance().getEffect().getCategory() == MobEffectCategory.HARMFUL
                && LegendaryEffects.isCleanseImmune(player)) {
            event.setResult(Event.Result.DENY);
        }
    }

    private static void enhanceDrunkEffect(ServerPlayer player, MobEffectInstance drunk, double bonus,
                                           boolean perpetual, int extraLevel) {
        if (perpetual || extraLevel > 0) {
            boolean resistance = drunk.getEffect() == MobEffects.DAMAGE_RESISTANCE;
            int duration = perpetual && !resistance ? MobEffectInstance.INFINITE_DURATION
                    : (int) Math.max(1, Math.round(drunk.getDuration() * (1.0 + bonus)));
            int amplifier = drunk.getAmplifier() + extraLevel;
            player.addEffect(new MobEffectInstance(drunk.getEffect(), duration,
                    resistance ? Math.min(amplifier, STRONGEST_RESISTANCE_AMPLIFIER) : amplifier,
                    drunk.isAmbient(), drunk.isVisible(), drunk.showIcon()));
            return;
        }
        extendDuration(player, drunk, bonus);
    }

    private static void extendDuration(ServerPlayer player, MobEffectInstance drunk, double bonus) {
        if (bonus == 0) {
            return;
        }
        int target = (int) Math.max(1, Math.round(drunk.getDuration() * (1.0 + bonus)));
        MobEffectInstance active = player.getEffect(drunk.getEffect());
        if (active != null && active.getAmplifier() == drunk.getAmplifier() && active.getDuration() < target) {
            player.addEffect(new MobEffectInstance(drunk.getEffect(), target, drunk.getAmplifier(), drunk.isAmbient(),
                    drunk.isVisible(), drunk.showIcon()));
        }
    }

    public static void forget(UUID id) {
        EFFECTS_BEFORE_MEAL.remove(id);
    }
}
