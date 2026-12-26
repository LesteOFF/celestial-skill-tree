package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.Condition;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

import static dev.lesteoff.celestialskilltree.graph.EffectParser.*;
import static dev.lesteoff.celestialskilltree.graph.JsonFields.MAX_MAGNITUDE;

public final class EffectSchema {
    public enum Kind { NUMBER, INTEGER, TEXT, CHOICE, BOOLEAN, ATTRIBUTE, MOB_EFFECT, ITEM_TAG, BIOME_TAG, ENTITY_TAG, DIMENSION, ENTITY, ID, ACTION, CONDITION, ICON, CLASS, MOD, COLOR, READ_ONLY }

    public record Field(String name, Kind kind, double min, double max, boolean exclusiveMin, List<String> choices, boolean optional) {
        public boolean accepts(double value) {
            boolean aboveMin = exclusiveMin ? value > min : value >= min;
            return Double.isFinite(value) && aboveMin && value <= max;
        }

        public boolean isNumeric() {
            return kind == Kind.NUMBER || kind == Kind.INTEGER;
        }

        public boolean isNested() {
            return kind == Kind.ACTION || kind == Kind.CONDITION;
        }

        public Field asOptional() {
            return new Field(name, kind, min, max, exclusiveMin, choices, true);
        }
    }

    public record Type(String id) {
    }

    private static final String DEFAULT_EFFECT_ICON = "celestialskilltree:textures/gui/sprites/hud/icon/editor/ui_effects.png";
    private static final String VALUE_ICON_PREFIX = "celestialskilltree:textures/gui/sprites/hud/icon/editor/value_";

    public static final Map<String, List<Field>> EFFECTS = effects();
    public static final Map<String, List<Field>> ACTIONS = actions();
    public static final Map<String, List<Field>> CONDITIONS = conditions();

    private EffectSchema() {
    }

    public static List<Type> types() {
        return EFFECTS.keySet().stream().map(Type::new).toList();
    }

    public static String iconOf(JsonObject effect) {
        if (effect == null) {
            return DEFAULT_EFFECT_ICON;
        }
        String mobIcon = mobEffectIcon(effect);
        if (mobIcon != null) {
            return mobIcon;
        }
        String type = stringField(effect, "type");
        if ("trigger".equals(type) && effect.has("action") && effect.get("action").isJsonObject()) {
            JsonObject action = effect.getAsJsonObject("action");
            String actionMob = mobEffectIcon(action);
            if (actionMob != null) {
                return actionMob;
            }
            String actionType = stringField(action, "type");
            if (actionType != null && !actionType.isEmpty()) {
                return VALUE_ICON_PREFIX + actionType + ".png";
            }
        }
        if ("damage_modifier".equals(type)) {
            String scope = stringField(effect, "scope");
            if (scope != null && SkillEffect.DAMAGE_SCOPES.contains(scope)) {
                return VALUE_ICON_PREFIX + scope + ".png";
            }
        }
        if (SpecialEffects.contains(type)) {
            return SpecialEffects.icon(type);
        }
        if (type != null && EFFECTS.containsKey(type)) {
            return VALUE_ICON_PREFIX + type + ".png";
        }
        return DEFAULT_EFFECT_ICON;
    }

    private static String mobEffectIcon(JsonObject object) {
        String mob = stringField(object, "effect");
        if (mob != null && Ids.isValid(mob)) {
            return Ids.namespace(mob) + ":textures/mob_effect/" + Ids.path(mob) + ".png";
        }
        return null;
    }

    private static String stringField(JsonObject object, String key) {
        if (object == null || !object.has(key)) {
            return null;
        }
        JsonElement element = object.get(key);
        return element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() ? element.getAsString() : null;
    }

    public static JsonObject defaultEffect(String typeId) {
        if (SpecialEffects.contains(typeId)) {
            return SpecialEffects.effect(typeId);
        }
        String raw = switch (typeId == null ? "" : typeId) {
            case "attribute" -> "{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":1}";
            case "conditional_attribute" -> "{\"type\":\"conditional_attribute\",\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":1,\"condition\":{\"type\":\"sneaking\"}}";
            case "conditional_effect" -> "{\"type\":\"conditional_effect\",\"effect\":\"minecraft:regeneration\",\"amplifier\":0,\"condition\":{\"type\":\"sneaking\"}}";
            case "damage_modifier" -> "{\"type\":\"damage_modifier\",\"direction\":\"dealt\",\"scope\":\"all\",\"amount\":0.1}";
            case "trigger" -> "{\"type\":\"trigger\",\"trigger\":\"on_kill\",\"action\":{\"type\":\"heal\",\"amount\":2}}";
            case "seasoning" -> "{\"type\":\"seasoning\",\"id\":\"custom_seasoning\",\"effect\":\"minecraft:regeneration\",\"duration_ticks\":200,\"amplifier\":0}";
            default -> null;
        };
        return raw == null ? EntryTemplates.effect() : JsonParser.parseString(raw).getAsJsonObject();
    }

    private static Map<String, List<Field>> effects() {
        Map<String, List<Field>> effects = new LinkedHashMap<>();
        List<Field> attribute = List.of(of("attribute", Kind.ATTRIBUTE), choice("operation", SkillEffect.OPERATIONS),
                number("amount", -MAX_MAGNITUDE, MAX_MAGNITUDE));
        effects.put("attribute", attribute);
        effects.put("conditional_attribute", with(attribute, of("condition", Kind.CONDITION)));
        effects.put("conditional_effect", List.of(of("effect", Kind.MOB_EFFECT), amplifier(), of("condition", Kind.CONDITION)));
        effects.put("damage_modifier", List.of(choice("direction", List.of("dealt", "taken")),
                suggested("scope", SkillEffect.DAMAGE_SCOPES), number("amount", MIN_DAMAGE_MODIFIER, MAX_DAMAGE_MODIFIER),
                of("condition", Kind.CONDITION).asOptional()));
        effects.put("trigger", List.of(suggested("trigger", SkillEffect.TRIGGERS), of("action", Kind.ACTION),
                integer("cooldown_ticks", 0, MAX_COOLDOWN_TICKS).asOptional(), of("condition", Kind.CONDITION).asOptional()));
        effects.put("seasoning", with(mobEffect(), of("id", Kind.TEXT), of("item_tag", Kind.ITEM_TAG).asOptional()));
        SpecialEffects.kinds().forEach(kind -> effects.put(kind, specialFields(SpecialEffects.effect(kind))));
        return effects;
    }

    private static List<Field> specialFields(JsonObject standard) {
        return Stream.of(number("amount", 0, MAX_MAGNITUDE), number("cap", 0, MAX_MAGNITUDE), duration())
                .filter(field -> standard.has(field.name())).map(Field::asOptional).toList();
    }

    public static JsonObject retyped(JsonObject old, Map<String, List<Field>> types, String newType) {
        boolean wholeEffect = types == EFFECTS;
        JsonObject retyped = wholeEffect ? defaultEffect(newType) : typeOnly(newType);
        if (SpecialEffects.contains(newType)) {
            return retyped;
        }
        List<Field> before = types.getOrDefault(stringField(old, "type"), List.of()).stream().map(Field::asOptional).toList();
        types.getOrDefault(newType, List.of()).stream()
                .filter(field -> old.has(field.name()) && before.contains(field.asOptional()))
                .forEach(field -> retyped.add(field.name(), old.get(field.name()).deepCopy()));
        return retyped;
    }

    public static JsonObject typeOnly(String type) {
        JsonObject object = new JsonObject();
        object.addProperty("type", type);
        return object;
    }

    private static Map<String, List<Field>> actions() {
        Map<String, List<Field>> actions = new LinkedHashMap<>();
        amounts(actions, MAX_HEAL, "heal", "cheat_death", "burst", "smite_target", "chaos_target", "sacrifice_ally");
        amounts(actions, MAX_HEAL_SHARE, "heal_percent");
        amounts(actions, MAX_MANA_RESTORE, "restore_mana", "blood_for_mana");
        amounts(actions, MAX_GUST_RADIUS, "gust", "pull");
        amounts(actions, MAX_LAUNCH_SPEED, "launch_target", "lunge");
        amounts(actions, MAX_SUNSTRIKE_RANGE, "sunstrike");
        amounts(actions, MAX_GROW_RADIUS, "grow_area");
        amounts(actions, MAX_GRANTED_EXPERIENCE, "grant_experience");
        actions.put("blink_behind_target", List.of());
        actions.put("web_target", List.of());
        actions.put("shadow_exchange", List.of());
        actions.put("area_effect", with(mobEffect(), positive("amount", MAX_GUST_RADIUS)));
        actions.put("ally_effect", with(mobEffect(), positive("amount", MAX_GUST_RADIUS)));
        actions.put("ignite_target", List.of(duration()));
        actions.put("raise_ally", List.of(of("entity", Kind.ENTITY), duration()));
        for (String type : new TreeSet<>(SkillEffect.Action.TYPES)) {
            actions.putIfAbsent(type, mobEffect());
        }
        return actions;
    }

    private static Map<String, List<Field>> conditions() {
        Map<String, List<Field>> conditions = new LinkedHashMap<>();
        for (String type : List.of("holding", "wearing", "has_curio")) {
            conditions.put(type, List.of(of("tag", Kind.ITEM_TAG)));
        }
        conditions.put("in_biome_tag", List.of(of("tag", Kind.BIOME_TAG)));
        conditions.put("target_type", List.of(of("tag", Kind.ENTITY_TAG)));
        conditions.put("in_dimension", List.of(of("dimension", Kind.DIMENSION)));
        conditions.put("astral_discovered", List.of(of("constellation", Kind.ID)));
        conditions.put("astral_attuned", List.of(of("constellation", Kind.ID).asOptional()));
        conditions.put("astral_tier", List.of(choice("tier", Condition.ASTRAL_TIERS)));
        conditions.put("sky_event", List.of(choice("event", Condition.SKY_EVENTS)));
        conditions.put("attribute_at_least", List.of(of("attribute", Kind.ATTRIBUTE),
                number("value", -MAX_ATTRIBUTE_THRESHOLD, MAX_ATTRIBUTE_THRESHOLD)));
        conditions.put("below_y", List.of(number("y", -MAX_Y, MAX_Y)));
        conditions.put("food_level_at_least", List.of(number("amount", 0, MAX_FOOD_LEVEL)));
        for (String type : List.of("health_below", "target_health_above", "target_health_below", "held_durability_below")) {
            conditions.put(type, List.of(number("fraction", MIN_HEALTH_FRACTION, 1)));
        }
        conditions.put("time_of_day", List.of(choice("time", Condition.TIMES_OF_DAY)));
        conditions.put("standing_still", List.of(number("seconds", 0, MAX_STILL_SECONDS)));
        conditions.put("beneficial_effects_at_least", List.of(number("amount", 1, MAX_BENEFICIAL_EFFECTS)));
        conditions.put("shot_distance_over", List.of(number("blocks", 0, MAX_SHOT_DISTANCE)));
        conditions.put("shot_distance_under", List.of(number("blocks", 0, MAX_SHOT_DISTANCE)));
        for (String type : new TreeSet<>(Condition.TYPES)) {
            conditions.putIfAbsent(type, List.of());
        }
        return conditions;
    }

    private static void amounts(Map<String, List<Field>> actions, double max, String... types) {
        for (String type : types) {
            actions.put(type, List.of(positive("amount", max)));
        }
    }

    private static List<Field> mobEffect() {
        return List.of(of("effect", Kind.MOB_EFFECT), duration(), amplifier());
    }

    private static Field amplifier() {
        return integer("amplifier", 0, MAX_AMPLIFIER).asOptional();
    }

    private static Field duration() {
        return integer("duration_ticks", 1, MAX_DURATION_TICKS);
    }

    static List<Field> with(List<Field> base, Field... extra) {
        List<Field> fields = new ArrayList<>(base);
        fields.addAll(List.of(extra));
        return List.copyOf(fields);
    }

    static Field of(String name, Kind kind) {
        return new Field(name, kind, 0, 0, false, List.of(), false);
    }

    static Field number(String name, double min, double max) {
        return new Field(name, Kind.NUMBER, min, max, false, List.of(), false);
    }

    static Field positive(String name, double max) {
        return new Field(name, Kind.NUMBER, 0, max, true, List.of(), false);
    }

    static Field integer(String name, double min, double max) {
        return new Field(name, Kind.INTEGER, min, max, false, List.of(), false);
    }

    static Field choice(String name, Collection<String> choices) {
        return new Field(name, Kind.CHOICE, 0, 0, false, List.copyOf(new TreeSet<>(choices)), false);
    }

    static Field suggested(String name, Collection<String> choices) {
        return new Field(name, Kind.TEXT, 0, 0, false, List.copyOf(new TreeSet<>(choices)), false);
    }
}
