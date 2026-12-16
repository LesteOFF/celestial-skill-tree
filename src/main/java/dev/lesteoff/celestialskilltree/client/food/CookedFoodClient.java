package dev.lesteoff.celestialskilltree.client.food;

import com.mojang.datafixers.util.Either;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodTag;
import dev.lesteoff.celestialskilltree.effects.food.CookedTooltipModel;
import dev.lesteoff.celestialskilltree.effects.food.FoodQuality;
import dev.lesteoff.celestialskilltree.effects.food.OwnQuality;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class CookedFoodClient {
    private static final int MASTERWORK_BORDER_START = 0xFFFFC83C;
    private static final int MASTERWORK_BORDER_END = 0xFF965A0A;

    private CookedFoodClient() {
    }

    @Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void registerTooltip(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(CookedFoodTooltip.class, ClientCookedFoodTooltip::new);
        }

        @SubscribeEvent
        public static void registerBadges(RegisterItemDecorationsEvent event) {
            BuiltInRegistries.ITEM.stream().filter(Item::isEdible).forEach(item -> event.register(item, QualityBadge.INSTANCE));
        }
    }

    @SubscribeEvent
    public static void addTooltip(RenderTooltipEvent.GatherComponents event) {
        CookedFoodTag.read(event.getItemStack()).ifPresent(stored -> addFoodTooltip(event, stored));
    }

    private static void addFoodTooltip(RenderTooltipEvent.GatherComponents event, CookedFood stored) {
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
        return CookedFoodTag.read(stack).filter(cooked -> OwnQuality.stars(cooked) >= FoodQuality.MAX_STARS).isPresent();
    }

    private static double configured(List<ForgeConfigSpec.DoubleValue> values, int quality) {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.perStar(values, quality, 0) : 0;
    }
}
