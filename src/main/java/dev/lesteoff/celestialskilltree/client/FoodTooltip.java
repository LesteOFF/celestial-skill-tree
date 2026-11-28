package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.ChatFormatting;
import com.mojang.datafixers.util.Pair;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import java.util.stream.Stream;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class FoodTooltip {
    private static final int PERCENT = 100;

    private FoodTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        boolean hasBeneficialEffect = grantedEffects(event.getItemStack()).anyMatch(FoodTooltip::isExtended);
        boolean tracksDuration = event.getEntity() != null && event.getEntity().getAttributes().hasAttribute(ModAttributes.POTION_DURATION.get());
        if (!hasBeneficialEffect || !tracksDuration) {
            return;
        }
        long bonus = Math.round(event.getEntity().getAttributeValue(ModAttributes.POTION_DURATION.get()) * PERCENT);
        if (bonus != 0) {
            event.getToolTip().add(Component.translatable("gui.celestialskilltree.food.effect_bonus", String.format("%+d%%", bonus))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    private static Stream<MobEffectInstance> grantedEffects(ItemStack stack) {
        if (stack.getItem() instanceof PotionItem) {
            return PotionUtils.getMobEffects(stack).stream();
        }
        FoodProperties food = stack.getItem().getFoodProperties(stack, null);
        return food == null ? Stream.empty() : food.getEffects().stream().map(Pair::getFirst);
    }

    private static boolean isExtended(MobEffectInstance effect) {
        return effect.getEffect().isBeneficial() && !effect.getEffect().isInstantenous();
    }
}
