package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.graph.Condition;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static dev.lesteoff.celestialskilltree.graph.EffectParser.*;
import static dev.lesteoff.celestialskilltree.graph.JsonFields.MAX_MAGNITUDE;

public final class EffectSchema {
    public enum Kind { NUMBER, INTEGER, TEXT, CHOICE, BOOLEAN, ATTRIBUTE, MOB_EFFECT, ITEM_TAG, BIOME_TAG, ENTITY_TAG, DIMENSION, ENTITY, ID, ACTION, CONDITION, ICON, CLASS, MOD, READ_ONLY }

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

    public static final Map<String, List<Field>> EFFECTS = effects();
    public static final Map<String, List<Field>> ACTIONS = actions();
    public static final Map<String, List<Field>> CONDITIONS = conditions();

    private EffectSchema() {
    }

    private static Map<String, List<Field>> effects() {
        Map<String, List<Field>> effects = new LinkedHashMap<>();
        List<Field> attribute = List.of(of("attribute", Kind.ATTRIBUTE), choice("operation", SkillEffect.OPERATIONS),
                number("amount", -MAX_MAGNITUDE, MAX_MAGNITUDE));
        effects.put("attribute", attribute);
        effects.put("conditional_attribute", with(attribute, of("condition", Kind.CONDITION)));
        effects.put("damage_modifier", List.of(choice("direction", List.of("dealt", "taken")),
                suggested("scope", SkillEffect.DAMAGE_SCOPES), number("amount", MIN_DAMAGE_MODIFIER, MAX_DAMAGE_MODIFIER),
                of("condition", Kind.CONDITION).asOptional()));
        effects.put("trigger", List.of(suggested("trigger", SkillEffect.TRIGGERS), of("action", Kind.ACTION),
                integer("cooldown_ticks", 0, MAX_COOLDOWN_TICKS).asOptional(), of("condition", Kind.CONDITION).asOptional()));
        effects.put("seasoning", with(mobEffect(), of("id", Kind.TEXT), of("item_tag", Kind.ITEM_TAG).asOptional()));
        return effects;
    }

    private static Map<String, List<Field>> actions() {
        Map<String, List<Field>> actions = new LinkedHashMap<>();
        amounts(actions, MAX_HEAL, "heal", "cheat_death", "burst", "smite_target", "chaos_target");
        amounts(actions, MAX_MANA_RESTORE, "restore_mana", "blood_for_mana");
        amounts(actions, MAX_GUST_RADIUS, "gust", "pull");
        amounts(actions, MAX_LAUNCH_SPEED, "launch_target", "lunge");
        amounts(actions, MAX_SUNSTRIKE_RANGE, "sunstrike");
        amounts(actions, MAX_GROW_RADIUS, "grow_area");
        amounts(actions, MAX_GRANTED_EXPERIENCE, "grant_experience");
        actions.put("blink_behind_target", List.of());
        actions.put("web_target", List.of());
        actions.put("area_effect", with(mobEffect(), positive("amount", MAX_GUST_RADIUS)));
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
        conditions.put("health_below", List.of(number("fraction", MIN_HEALTH_FRACTION, 1)));
        conditions.put("target_health_above", List.of(number("fraction", MIN_HEALTH_FRACTION, 1)));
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
        return List.of(of("effect", Kind.MOB_EFFECT), duration(), integer("amplifier", 0, MAX_AMPLIFIER).asOptional());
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
