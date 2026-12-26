package dev.lesteoff.celestialskilltree.graph;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class EffectParser {
    public static final List<String> EFFECT_TYPES = List.of("attribute", "conditional_attribute", "conditional_effect", "damage_modifier",
            "trigger", "seasoning");
    public static final double MIN_DAMAGE_MODIFIER = -0.95;
    public static final double MAX_DAMAGE_MODIFIER = 10;
    public static final int MAX_COOLDOWN_TICKS = 72_000;
    public static final int MIN_RISKY_COOLDOWN_TICKS = 20;
    public static final Set<String> RISKY_ACTIONS = Set.of("cheat_death", "burst", "smite_target", "chaos_target", "raise_ally");
    public static final double MAX_HEAL = 100;
    public static final double MAX_HEAL_SHARE = 1;
    public static final double MAX_MANA_RESTORE = 10_000;
    public static final int MAX_DURATION_TICKS = 12_000;
    public static final double MAX_GUST_RADIUS = 16;
    public static final double MAX_SUNSTRIKE_RANGE = 64;
    public static final double MAX_LAUNCH_SPEED = 3;
    public static final int MAX_AMPLIFIER = 4;
    public static final double MAX_GROW_RADIUS = 8;
    public static final double MAX_GRANTED_EXPERIENCE = 50;
    public static final double MAX_FOOD_LEVEL = 20;
    public static final double MAX_ATTRIBUTE_THRESHOLD = 1_000_000;
    public static final double MAX_Y = 2048;
    public static final double MIN_HEALTH_FRACTION = 0.01;
    public static final double MAX_SHOT_DISTANCE = 512;
    public static final double MAX_STILL_SECONDS = 60;
    public static final double MAX_BENEFICIAL_EFFECTS = 20;
    public static final String SEASONING_ID = "[a-z_]+";
    private static final Set<String> AUTHORED_NAMESPACES = Set.of("minecraft", "neoforge", "celestialskilltree");

    private final KnownIds known;
    private final boolean dropsEntryWithoutMod;

    public EffectParser(KnownIds known) {
        this(known, true);
    }

    private EffectParser(KnownIds known, boolean dropsEntryWithoutMod) {
        this.known = known;
        this.dropsEntryWithoutMod = dropsEntryWithoutMod;
    }

    public static EffectParser keepingEntries(KnownIds known) {
        return new EffectParser(known, false);
    }

    public List<SkillEffect> parseAll(JsonFields owner) {
        Optional<JsonArray> array = owner.array("effects");
        if (array.isEmpty()) {
            return List.of();
        }
        if (array.get().size() > GraphParser.MAX_EFFECTS) {
            owner.error("effects", "at most " + GraphParser.MAX_EFFECTS + " effects");
        }
        List<SkillEffect> effects = new ArrayList<>();
        for (int i = 0; i < array.get().size(); i++) {
            if (!array.get().get(i).isJsonObject()) {
                owner.error("effects[" + i + "]", "must be an object");
                continue;
            }
            JsonFields effect = owner.child(array.get().get(i).getAsJsonObject(), "effects[" + i + "].");
            parse(effect).ifPresent(effects::add);
        }
        return List.copyOf(effects);
    }

    public Optional<SkillEffect> parse(JsonFields effect) {
        String type = effect.text("type");
        if (type == null) {
            return Optional.empty();
        }
        return switch (type) {
            case "attribute" -> attribute(effect, false);
            case "conditional_attribute" -> attribute(effect, true);
            case "conditional_effect" -> conditionalEffect(effect);
            case "damage_modifier" -> Optional.of(damageModifier(effect));
            case "trigger" -> trigger(effect);
            case "seasoning" -> Optional.of(seasoning(effect));
            default -> SkillEffect.Special.KINDS.contains(type)
                    ? Optional.of(special(type, effect))
                    : unknownType(effect, type);
        };
    }

    private Optional<SkillEffect> unknownType(JsonFields effect, String type) {
        effect.error("type", "unknown effect type '" + type + "'");
        return Optional.empty();
    }

    private Optional<SkillEffect> conditionalEffect(JsonFields effect) {
        String mobEffect = effect.id("effect");
        if (mobEffect != null) {
            requireRegistered(effect, "effect", "mob effect", mobEffect, known.isMobEffect(mobEffect));
        }
        int amplifier = effect.integerWithin("amplifier", 0, 0, MAX_AMPLIFIER);
        return condition(effect).map(condition -> new SkillEffect.ConditionalEffect(mobEffect, amplifier, condition));
    }

    private SkillEffect special(String kind, JsonFields effect) {
        double amount = effect.has("amount") ? effect.number("amount") : 0.0;
        double cap = effect.has("cap") ? effect.number("cap") : 0.0;
        int duration = effect.has("duration_ticks") ? duration(effect) : 0;
        effect.requireBounded("amount", amount);
        effect.requireBounded("cap", cap);
        return new SkillEffect.Special(kind, amount, cap, duration);
    }

    private Optional<SkillEffect> attribute(JsonFields effect, boolean conditional) {
        String attribute = effect.id("attribute");
        String operation = effect.text("operation");
        double amount = effect.number("amount");
        if (attribute != null) {
            requireRegistered(effect, "attribute", "attribute", attribute, known.isAttribute(attribute));
        }
        if (operation != null && !SkillEffect.OPERATIONS.contains(operation)) {
            effect.error("operation", "unsupported operation '" + operation + "' (use one of "
                    + new TreeSet<>(SkillEffect.OPERATIONS) + ")");
        }
        effect.requireBounded("amount", amount);
        if (!conditional) {
            return Optional.of(new SkillEffect.Attribute(attribute, operation, amount));
        }
        return condition(effect).map(condition -> new SkillEffect.ConditionalAttribute(attribute, operation, amount, condition));
    }

    private SkillEffect damageModifier(JsonFields effect) {
        String direction = effect.text("direction");
        if (direction != null && !direction.equals("dealt") && !direction.equals("taken")) {
            effect.error("direction", "must be 'dealt' or 'taken'");
        }
        String scope = effect.text("scope");
        if (scope != null && !SkillEffect.isKnownScope(scope)) {
            effect.error("scope", "unknown scope '" + scope + "' (use one of " + new TreeSet<>(SkillEffect.DAMAGE_SCOPES)
                    + " or #<damage type tag id>)");
        }
        double amount = effect.number("amount");
        effect.requireBounded("amount", amount);
        if (amount < MIN_DAMAGE_MODIFIER || amount > MAX_DAMAGE_MODIFIER) {
            effect.error("amount", "must be within -0.95..10");
        }
        Optional<Condition> condition = effect.has("condition") ? condition(effect) : Optional.empty();
        return new SkillEffect.DamageModifier("dealt".equals(direction), scope, amount, condition);
    }

    private Optional<SkillEffect> trigger(JsonFields effect) {
        String trigger = effect.text("trigger");
        if (trigger != null && !SkillEffect.isKnownTrigger(trigger)) {
            effect.error("trigger", "unknown trigger '" + trigger + "' (use one of " + new TreeSet<>(SkillEffect.TRIGGERS)
                    + " or a namespaced id fired by another mod)");
        }
        Optional<SkillEffect.Action> action = effect.object("action").flatMap(this::action);
        int minimumCooldown = action.filter(parsed -> RISKY_ACTIONS.contains(parsed.type())).isPresent() ? MIN_RISKY_COOLDOWN_TICKS : 0;
        int cooldown = effect.integerWithin("cooldown_ticks", 0, minimumCooldown, MAX_COOLDOWN_TICKS);
        Optional<Condition> condition = effect.has("condition") ? condition(effect) : Optional.empty();
        return action.map(parsed -> new SkillEffect.Trigger(trigger, parsed, cooldown, condition));
    }

    private SkillEffect seasoning(JsonFields effect) {
        String id = effect.text("id");
        if (id != null && !id.matches(SEASONING_ID)) {
            effect.error("id", "seasoning id must match " + SEASONING_ID);
        }
        SkillEffect.Action applied = mobEffectAction(effect, "seasoning");
        Optional<String> itemTag = effect.optionalId("item_tag");
        return new SkillEffect.Seasoning(id, applied.effect(), applied.durationTicks(), applied.amplifier(), itemTag);
    }

    private Optional<SkillEffect.Action> action(JsonFields action) {
        String type = action.text("type");
        if (type == null || !SkillEffect.Action.TYPES.contains(type)) {
            action.error("type", "unknown action '" + type + "'");
            return Optional.empty();
        }
        return Optional.of(switch (type) {
            case "heal" -> amountAction(action, type, MAX_HEAL);
            case "heal_percent" -> amountAction(action, type, MAX_HEAL_SHARE);
            case "restore_mana", "blood_for_mana" -> amountAction(action, type, MAX_MANA_RESTORE);
            case "gust", "pull" -> amountAction(action, type, MAX_GUST_RADIUS);
            case "cheat_death", "burst", "smite_target", "chaos_target", "sacrifice_ally" -> amountAction(action, type, MAX_HEAL);
            case "launch_target", "lunge" -> amountAction(action, type, MAX_LAUNCH_SPEED);
            case "blink_behind_target", "web_target", "shadow_exchange" -> new SkillEffect.Action(type, 0, "", 0, 0);
            case "area_effect", "ally_effect" -> areaEffectAction(action, type);
            case "sunstrike" -> amountAction(action, type, MAX_SUNSTRIKE_RANGE);
            case "grow_area" -> amountAction(action, type, MAX_GROW_RADIUS);
            case "grant_experience" -> amountAction(action, type, MAX_GRANTED_EXPERIENCE);
            case "ignite_target" -> new SkillEffect.Action(type, 0, "", duration(action), 0);
            case "raise_ally" -> new SkillEffect.Action(type, 0, action.id("entity"), duration(action), 0);
            default -> mobEffectAction(action, type);
        });
    }

    private static SkillEffect.Action amountAction(JsonFields action, String type, double max) {
        double amount = action.number("amount");
        if (!(amount > 0 && amount <= max)) {
            action.error("amount", type + " amount must be within (0, " + max + "]");
        }
        return new SkillEffect.Action(type, amount, "", 0, 0);
    }

    private SkillEffect.Action mobEffectAction(JsonFields action, String type) {
        String mobEffect = action.id("effect");
        if (mobEffect != null) {
            requireRegistered(action, "effect", "mob effect", mobEffect, known.isMobEffect(mobEffect));
        }
        int amplifier = action.integerWithin("amplifier", 0, 0, MAX_AMPLIFIER);
        return new SkillEffect.Action(type, 0, mobEffect, duration(action), amplifier);
    }

    private SkillEffect.Action areaEffectAction(JsonFields action, String type) {
        SkillEffect.Action onEach = mobEffectAction(action, type);
        double radius = amountAction(action, type, MAX_GUST_RADIUS).amount();
        return new SkillEffect.Action(type, radius, onEach.effect(), onEach.durationTicks(), onEach.amplifier());
    }

    private static int duration(JsonFields action) {
        return action.integerWithin("duration_ticks", 0, 1, MAX_DURATION_TICKS);
    }

    private Optional<Condition> condition(JsonFields owner) {
        JsonElement element = owner.has("condition") ? owner.json().get("condition") : null;
        if (element == null || !element.isJsonObject()) {
            owner.error("condition", "missing condition object");
            return Optional.empty();
        }
        JsonObject json = element.getAsJsonObject();
        JsonFields condition = owner.child(json, "condition.").expect(json.keySet().toArray(String[]::new));
        String type = condition.rawText("type", null);
        if (type == null || !Condition.TYPES.contains(type)) {
            condition.error("type", "unknown condition '" + type + "'");
            return Optional.empty();
        }
        Map<String, Object> parameters = parameters(condition);
        requireValidParameters(condition, type, parameters);
        return Optional.of(new Condition(type, Collections.unmodifiableMap(parameters)));
    }

    private static Map<String, Object> parameters(JsonFields condition) {
        Map<String, Object> parameters = new TreeMap<>();
        for (Map.Entry<String, JsonElement> entry : condition.json().entrySet()) {
            if (!entry.getValue().isJsonPrimitive()) {
                condition.error(entry.getKey(), "must be a text or a number");
            } else if (!entry.getKey().equals("type")) {
                JsonPrimitive value = entry.getValue().getAsJsonPrimitive();
                parameters.put(entry.getKey(), value.isNumber() ? (Object) value.getAsDouble() : value.getAsString());
            }
        }
        return parameters;
    }

    private void requireValidParameters(JsonFields condition, String type, Map<String, Object> parameters) {
        switch (type) {
            case "holding", "wearing", "has_curio" -> requireId(condition, parameters, "tag", "an item tag id");
            case "in_biome_tag" -> requireId(condition, parameters, "tag", "a biome tag id");
            case "target_type" -> requireId(condition, parameters, "tag", "an entity type tag id");
            case "in_dimension" -> requireId(condition, parameters, "dimension", "a dimension id");
            case "astral_discovered" -> requireId(condition, parameters, "constellation", "an Astral Sorcery constellation id");
            case "astral_attuned" -> {
                if (parameters.containsKey("constellation")) {
                    requireId(condition, parameters, "constellation", "an Astral Sorcery constellation id");
                }
            }
            case "astral_tier" -> {
                if (!(parameters.get("tier") instanceof String tier) || !Condition.ASTRAL_TIERS.contains(tier)) {
                    condition.error("tier", "must be one of " + Condition.ASTRAL_TIERS);
                }
            }
            case "sky_event" -> {
                if (!(parameters.get("event") instanceof String event) || !Condition.SKY_EVENTS.contains(event)) {
                    condition.error("event", "must be one of " + new TreeSet<>(Condition.SKY_EVENTS));
                }
            }
            case "attribute_at_least" -> {
                if (parameters.get("attribute") instanceof String attribute && Ids.isValid(attribute)) {
                    requireRegistered(condition, "attribute", "attribute", attribute, known.isAttribute(attribute));
                } else {
                    condition.error("attribute", "unknown attribute '" + parameters.get("attribute") + "'");
                }
                requireNumber(condition, parameters, "value", -MAX_ATTRIBUTE_THRESHOLD, MAX_ATTRIBUTE_THRESHOLD);
            }
            case "below_y" -> requireNumber(condition, parameters, "y", -MAX_Y, MAX_Y);
            case "food_level_at_least" -> requireNumber(condition, parameters, "amount", 0, MAX_FOOD_LEVEL);
            case "time_of_day" -> {
                if (!(parameters.get("time") instanceof String time) || !Condition.TIMES_OF_DAY.contains(time)) {
                    condition.error("time", "must be one of " + new TreeSet<>(Condition.TIMES_OF_DAY));
                }
            }
            case "standing_still" -> requireNumber(condition, parameters, "seconds", 0, MAX_STILL_SECONDS);
            case "beneficial_effects_at_least" -> requireNumber(condition, parameters, "amount", 1, MAX_BENEFICIAL_EFFECTS);
            case "health_below", "target_health_above", "target_health_below", "held_durability_below" -> requireNumber(condition, parameters, "fraction", MIN_HEALTH_FRACTION, 1.0);
            case "shot_distance_over", "shot_distance_under" -> requireNumber(condition, parameters, "blocks", 0, MAX_SHOT_DISTANCE);
            default -> {
            }
        }
    }

    private void requireRegistered(JsonFields fields, String key, String kind, String id, boolean registered) {
        if (registered) {
            return;
        }
        if (AUTHORED_NAMESPACES.contains(Ids.namespace(id))) {
            fields.error(key, "unknown " + kind + " '" + id + "'");
        } else if (dropsEntryWithoutMod) {
            fields.missing(key, "the installed " + Ids.namespace(id) + " does not register the " + kind + " '" + id
                    + "', so this entry is left out");
        } else {
            fields.missing(key, "the " + kind + " '" + id + "' is not registered: the mod '" + Ids.namespace(id)
                    + "' is missing or does not have it, so this effect does nothing");
        }
    }

    private static void requireId(JsonFields condition, Map<String, Object> parameters, String key, String expected) {
        if (!(parameters.get(key) instanceof String id) || !Ids.isValid(id)) {
            condition.error(key, "needs " + expected);
        }
    }

    private static void requireNumber(JsonFields condition, Map<String, Object> parameters, String key, double min,
                                      double max) {
        if (!(parameters.get(key) instanceof Double value) || !Double.isFinite(value) || value < min || value > max) {
            condition.error(key, "must be a number within " + min + ".." + max);
        }
    }
}
