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
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

public final class CookingEvents {
    private static final ThreadLocal<Integer> PAUSES = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Boolean> IN_CRAFTING_GRID = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<ItemStack> DRAWN_WITHOUT_STARS = ThreadLocal.withInitial(() -> ItemStack.EMPTY);

    private CookingEvents() {
    }

    public static void onCrafted(ItemStack stack, Level level, Player player) {
        if (PAUSES.get() == 0) {
            mark(stack, level, player, !IN_CRAFTING_GRID.get());
        }
    }

    public static void beforeQuickMove(Slot slot, Player player) {
        ItemStack stack = slot.getItem();
        if (!(slot instanceof MerchantResultSlot) && !slot.mayPlace(stack) && hasRoomFor(player, stack)
                && mark(stack, player.level(), player, !(slot instanceof ResultSlot))) {
            DRAWN_WITHOUT_STARS.set(stack);
        }
        pause();
    }

    private static boolean hasRoomFor(Player player, ItemStack stack) {
        return player.getInventory().items.stream().anyMatch(held -> held.isEmpty()
                || ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < held.getMaxStackSize());
    }

    public static void finishClick() {
        ItemStack leftBehind = DRAWN_WITHOUT_STARS.get();
        if (!leftBehind.isEmpty() && !leftBehind.has(ModDataComponents.COOKED)) {
            leftBehind.set(ModDataComponents.COOKED, CookedFood.of(0, List.of()));
        }
        resumeAll();
    }

    public static void enterCraftingGrid() {
        IN_CRAFTING_GRID.set(true);
    }

    public static void leaveCraftingGrid() {
        IN_CRAFTING_GRID.remove();
    }

    public static void pause() {
        PAUSES.set(PAUSES.get() + 1);
    }

    public static void resume() {
        PAUSES.set(Math.max(0, PAUSES.get() - 1));
    }

    public static void resumeAll() {
        PAUSES.remove();
        DRAWN_WITHOUT_STARS.remove();
    }

    private static boolean mark(ItemStack stack, Level level, Player player, boolean doublesPortion) {
        if (level.isClientSide() || !BossRewards.isRealPlayer(player) || !stack.has(DataComponents.FOOD)
                || stack.has(ModDataComponents.COOKED)) {
            return false;
        }
        ServerPlayer cook = (ServerPlayer) player;
        Triggers.fire(cook, Triggers.ON_COOK, null);
        List<CookedFood.Seasoning> seasonings = seasoningsFor(stack, cook);
        if (OwnQuality.deferredToQualityFood()) {
            if (!seasonings.isEmpty()) {
                stack.set(ModDataComponents.COOKED, CookedFood.of(0, seasonings));
            }
            LegendaryEffects.applyMasterChef(cook, stack, doublesPortion);
            return false;
        }
        int quality = FoodQuality.roll(cook.getRandom()::nextDouble, EffectEngine.attributeValue(cook, ModAttributes.COOKING_QUALITY),
                ServerConfig.QUALITY_STEP.get());
        if (quality > 0) {
            stack.set(ModDataComponents.COOKED, CookedFood.of(quality, seasonings));
        }
        LegendaryEffects.applyMasterChef(cook, stack, doublesPortion);
        return quality == 0;
    }

    private static List<CookedFood.Seasoning> seasoningsFor(ItemStack stack, ServerPlayer cook) {
        List<SkillEffect.Seasoning> known = EffectEngine.build(cook).seasonings().stream().map(CompiledBuild.Keyed::effect).toList();
        int slots = (int) EffectEngine.attributeValue(cook, ModAttributes.SEASONING_SLOTS);
        double lasting = 1 + EffectEngine.attributeValue(cook, ModAttributes.SEASONING_DURATION);
        return CookedFood.pick(known, tag -> stack.is(ModTags.itemTag(tag)), slots).stream().map(seasoning -> seasoning.lasting(lasting)).toList();
    }
}
