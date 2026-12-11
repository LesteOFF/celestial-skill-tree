package dev.lesteoff.celestialskilltree.effects.food;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.Attunement;
import dev.lesteoff.celestialskilltree.effects.AttunementEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

public final class CookedMeals {
    private static final double UNRATED_HEAL = 0;
    private static final double UNRATED_FOOD = 0;
    private static final double UNRATED_DURATION = 1;

    private CookedMeals() {
    }

    public static void apply(ServerPlayer eater, CookedFood food) {
        int stars = OwnQuality.stars(food);
        Attunement attunement = AttunementEvents.of(eater);
        eater.heal((float) (ServerConfig.perStar(ServerConfig.COOKED_HEAL, stars, UNRATED_HEAL) * attunement.percentSurvival()));
        int extraFood = (int) ServerConfig.perStar(ServerConfig.COOKED_FOOD, stars, UNRATED_FOOD);
        if (extraFood > 0) {
            eater.getFoodData().eat(extraFood, 0f);
        }
        food.seasonings().forEach(seasoning -> season(eater, attunement.season(seasoning.lasting(starFactor(stars)))));
    }

    public static int scaledDuration(CookedFood.Seasoning seasoning, int quality) {
        return seasoning.lasting(starFactor(quality)).durationTicks();
    }

    private static double starFactor(int quality) {
        return ServerConfig.perStar(ServerConfig.SEASONING_DURATION, quality, UNRATED_DURATION);
    }

    private static void season(ServerPlayer eater, CookedFood.Seasoning seasoning) {
        BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(seasoning.effect()))
                .ifPresent(effect -> eater.addEffect(new MobEffectInstance(effect, seasoning.durationTicks(), seasoning.amplifier())));
    }
}
