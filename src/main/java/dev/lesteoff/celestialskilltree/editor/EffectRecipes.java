package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EffectRecipes {
    private static final String PREFIX = "recipe:";
    private static final Map<String, String> RECIPES = new LinkedHashMap<>();

    static {
        RECIPES.put("cooking_star", "{\"type\":\"attribute\",\"attribute\":\"celestialskilltree:cooking_quality\",\"operation\":\"add_value\",\"amount\":0.1}");
        RECIPES.put("more_health", "{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.max_health\",\"operation\":\"add_value\",\"amount\":4}");
        RECIPES.put("faster", "{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.movement_speed\",\"operation\":\"add_multiplied_base\",\"amount\":0.1}");
        RECIPES.put("faster_mining", "{\"type\":\"attribute\",\"attribute\":\"celestialskilltree:block_break_speed\",\"operation\":\"add_multiplied_base\",\"amount\":0.2}");
        RECIPES.put("more_damage", "{\"type\":\"damage_modifier\",\"direction\":\"dealt\",\"scope\":\"all\",\"amount\":0.1}");
        RECIPES.put("less_damage", "{\"type\":\"damage_modifier\",\"direction\":\"taken\",\"scope\":\"all\",\"amount\":-0.1}");
        RECIPES.put("armor_sneaking", "{\"type\":\"conditional_attribute\",\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\","
                + "\"amount\":2,\"condition\":{\"type\":\"sneaking\"}}");
        RECIPES.put("heal_on_kill", "{\"type\":\"trigger\",\"trigger\":\"on_kill\",\"action\":{\"type\":\"heal\",\"amount\":2}}");
        RECIPES.put("regen_on_potion", "{\"type\":\"trigger\",\"trigger\":\"on_potion\",\"action\":{\"type\":\"self_effect\","
                + "\"effect\":\"minecraft:regeneration\",\"duration_ticks\":60,\"amplifier\":0},\"cooldown_ticks\":200}");
    }

    private EffectRecipes() {
    }

    public static List<String> ids() {
        return RECIPES.keySet().stream().map(name -> PREFIX + name).toList();
    }

    public static boolean isRecipe(String id) {
        return id.startsWith(PREFIX) && RECIPES.containsKey(name(id));
    }

    public static String name(String id) {
        return id.substring(PREFIX.length());
    }

    public static JsonObject effect(String id) {
        return JsonParser.parseString(RECIPES.get(name(id))).getAsJsonObject();
    }
}
