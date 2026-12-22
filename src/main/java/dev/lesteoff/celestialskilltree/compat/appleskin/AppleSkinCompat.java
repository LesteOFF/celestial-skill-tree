package dev.lesteoff.celestialskilltree.compat.appleskin;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.food.EnrichedFoodTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;

public final class AppleSkinCompat {
    public static final String MOD_ID = "appleskin";
    private static final String FOOD_VALUES = "squeek.appleskin.api.food.FoodValues";
    private static final String FOOD_VALUES_EVENT = "squeek.appleskin.api.event.FoodValuesEvent";
    private static final float SATURATION_PER_MODIFIER = 2f;

    private AppleSkinCompat() {
    }

    public static void register() {
        Reflection.requireTypes(FOOD_VALUES);
        OptionalEvents.listen(MOD_ID, FOOD_VALUES_EVENT, AppleSkinCompat::showEnrichedValues);
    }

    private static void showEnrichedValues(Event event) {
        EnrichedFoodTag.read((ItemStack) Reflection.field(event, "itemStack")).ifPresent(extra -> {
            Object shown = Reflection.field(event, "modifiedFoodValues");
            int nutrition = (int) Reflection.field(shown, "hunger") + extra.nutrition();
            float saturation = (float) Reflection.call(shown, "getSaturationIncrement") + extra.saturation();
            Reflection.setField(event, "modifiedFoodValues",
                    Reflection.construct(FOOD_VALUES, nutrition, saturation / (nutrition * SATURATION_PER_MODIFIER)));
        });
    }
}
