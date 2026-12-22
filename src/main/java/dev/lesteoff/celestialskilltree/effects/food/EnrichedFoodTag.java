package dev.lesteoff.celestialskilltree.effects.food;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class EnrichedFoodTag {
    private static final String KEY = "celestialskilltree:enriched";
    private static final String NUTRITION = "nutrition";
    private static final String SATURATION = "saturation";
    private static final int FULL_FOOD_LEVEL = 20;

    public record Extra(int nutrition, float saturation) {
    }

    private EnrichedFoodTag() {
    }

    public static void write(ItemStack stack, int nutrition, float saturation) {
        CompoundTag extra = new CompoundTag();
        extra.putInt(NUTRITION, nutrition);
        extra.putFloat(SATURATION, saturation);
        stack.addTagElement(KEY, extra);
    }

    public static Optional<Extra> read(ItemStack stack) {
        return Optional.ofNullable(stack.getTagElement(KEY))
                .map(extra -> new Extra(extra.getInt(NUTRITION), extra.getFloat(SATURATION)));
    }

    public static void feed(ServerPlayer eater, ItemStack meal) {
        read(meal).ifPresent(extra -> {
            FoodData food = eater.getFoodData();
            food.setFoodLevel(Math.min(FULL_FOOD_LEVEL, food.getFoodLevel() + extra.nutrition()));
            food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + extra.saturation()));
        });
    }
}
