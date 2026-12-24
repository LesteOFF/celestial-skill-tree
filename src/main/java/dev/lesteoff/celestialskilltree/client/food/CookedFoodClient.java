package dev.lesteoff.celestialskilltree.client.food;

import com.mojang.datafixers.util.Either;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.CookedTooltipModel;
import dev.lesteoff.celestialskilltree.effects.food.FoodQuality;
import dev.lesteoff.celestialskilltree.effects.food.OwnQuality;
import dev.lesteoff.celestialskilltree.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class CookedFoodClient {
    private static final int MASTERWORK_BORDER_START = 0xFFFFC83C;
    private static final int MASTERWORK_BORDER_END = 0xFF965A0A;

    private CookedFoodClient() {
    }

    @SubscribeEvent
    public static void registerTooltip(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(CookedFoodTooltip.class, ClientCookedFoodTooltip::new);
    }

    @SubscribeEvent
    public static void registerBadges(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.stream().filter(item -> item.components().has(DataComponents.FOOD))
                .forEach(item -> event.register(item, QualityBadge.INSTANCE));
    }

    @SubscribeEvent
    public static void addTooltip(RenderTooltipEvent.GatherComponents event) {
        CookedFood stored = event.getItemStack().get(ModDataComponents.COOKED);
        if (stored == null) {
            return;
        }
        CookedFood cooked = new CookedFood(OwnQuality.stars(stored), stored.seasonings());
        boolean expanded = Screen.hasShiftDown() || ClientConfig.DETAILED_TOOLTIPS.get();
        CookedTooltipModel model = CookedTooltipModel.of(cooked, expanded, configured(ServerConfig.COOKED_HEAL, cooked.quality()),
                (int) configured(ServerConfig.COOKED_FOOD, cooked.quality()));
        event.getTooltipElements().add(Math.min(1, event.getTooltipElements().size()), Either.right(new CookedFoodTooltip(model)));
    }

    @SubscribeEvent
    public static void goldenBorder(RenderTooltipEvent.Color event) {
        if (isMasterwork(event.getItemStack())) {
            event.setBorderStart(MASTERWORK_BORDER_START);
            event.setBorderEnd(MASTERWORK_BORDER_END);
        }
    }

    @SubscribeEvent
    public static void goldenName(ItemTooltipEvent event) {
        if (isMasterwork(event.getItemStack()) && !event.getToolTip().isEmpty()) {
            event.getToolTip().set(0, Component.translatable("gui.celestialskilltree.food.masterwork_name", event.getToolTip().get(0).getString())
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    private static boolean isMasterwork(ItemStack stack) {
        CookedFood cooked = stack.get(ModDataComponents.COOKED);
        return cooked != null && OwnQuality.stars(cooked) >= FoodQuality.MAX_STARS;
    }

    private static double configured(List<ModConfigSpec.DoubleValue> values, int quality) {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.perStar(values, quality, 0) : 0;
    }
}
