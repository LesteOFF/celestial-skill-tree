package dev.lesteoff.celestialskilltree.text;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.Condition;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectPhrasesTest {
    private static final String ATTACK_SPEED = "minecraft:generic.attack_speed";
    private static final String MAX_HEALTH = "minecraft:generic.max_health";
    private static final String ARMOR = "minecraft:generic.armor";
    private static final Map<String, String> VANILLA_EN = Map.of(ATTACK_SPEED, "Attack Speed", MAX_HEALTH, "Max Health",
            ARMOR, "Armor", "minecraft:strength", "Strength");
    private static final Map<String, String> VANILLA_PT = Map.of(ATTACK_SPEED, "Velocidade de Ataque", MAX_HEALTH, "Vida Máxima",
            ARMOR, "Armadura", "minecraft:strength", "Força");

    private static String describe(String language, Map<String, String> vanilla, SkillEffect... effects) {
        JsonObject translations = translations(language);
        PhraseRenderer renderer = new PhraseRenderer(new PhraseRenderer.Lookup() {
            @Override
            public String translate(String key, String fallback) {
                return translations.has(key) ? translations.get(key).getAsString() : fallback;
            }

            @Override
            public String attributeName(String id) {
                return vanilla.getOrDefault(id, translate("attribute.name." + id.replace(':', '.'), id));
            }

            @Override
            public String mobEffectName(String id) {
                return vanilla.getOrDefault(id, id);
            }
        });
        return renderer.sentence(EffectPhrases.describe(List.of(effects), id -> id.startsWith("celestialskilltree:")));
    }

    private static JsonObject translations(String language) {
        Path file = Path.of("src/main/resources/assets/celestialskilltree/lang/" + language + ".json");
        try {
            return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException unreadable) {
            throw new IllegalStateException(unreadable);
        }
    }

    private static String english(SkillEffect... effects) {
        return describe("en_us", VANILLA_EN, effects);
    }

    private static String portuguese(SkillEffect... effects) {
        return describe("pt_br", VANILLA_PT, effects);
    }

    private static Condition condition(String type, Map<String, Object> parameters) {
        return new Condition(type, parameters);
    }

    @Test
    void summonerTriggersAndActionsHaveTheirOwnPhrases() {
        SkillEffect.Action consume = new SkillEffect.Action("consume_allies", 0, "minecraft:strength", 200, 2);
        SkillEffect.Action exchange = new SkillEffect.Action("shadow_exchange", 0, "", 0, 0);
        SkillEffect.Action sacrifice = new SkillEffect.Action("sacrifice_ally", 6, "", 0, 0);
        for (String trigger : List.of("on_ally_kill", "on_ally_hurt", "on_extract", "on_summon")) {
            for (SkillEffect.Action action : List.of(consume, exchange, sacrifice)) {
                SkillEffect effect = new SkillEffect.Trigger("celestialskilltree:" + trigger, action, 40);
                assertFalse(english(effect).contains("effect.") || english(effect).contains("celestialskilltree:"),
                        () -> "en_us lacks " + trigger + " or " + action.type() + ": " + english(effect));
                assertFalse(portuguese(effect).contains("effect.") || portuguese(effect).contains("celestialskilltree:"),
                        () -> "pt_br lacks " + trigger + " or " + action.type() + ": " + portuguese(effect));
            }
        }
        String consumeText = english(new SkillEffect.Trigger("celestialskilltree:on_ally_kill", consume, 40));
        assertTrue(consumeText.contains("Strength") && consumeText.contains("III"), consumeText);
        assertTrue(portuguese(new SkillEffect.Trigger("celestialskilltree:on_summon", sacrifice, 40)).contains("3 corações"));
    }

    @Test
    void everyConditionHasAPhraseInBothLanguages() {
        List<Condition> conditions = List.of(
                condition("holding", Map.of("tag", "celestialskilltree:bows")), condition("wearing", Map.of("tag", "othermod:robes")),
                condition("has_curio", Map.of("tag", "curios:ring")), condition("dual_wielding", Map.of()),
                condition("sprinting", Map.of()), condition("sneaking", Map.of()), condition("blocking", Map.of()),
                condition("below_y", Map.of("y", 0.0)), condition("health_below", Map.of("fraction", 0.5)),
                condition("target_health_above", Map.of("fraction", 0.8)), condition("shot_distance_over", Map.of("blocks", 12.0)),
                condition("shot_distance_under", Map.of("blocks", 6.0)), condition("in_dimension", Map.of("dimension", "aether:the_aether")),
                condition("in_biome_tag", Map.of("tag", "c:is_cold")), condition("sky_event", Map.of("event", "eclipse")),
                condition("sky_event", Map.of("event", "star_shower")),
                condition("attribute_at_least", Map.of("attribute", ARMOR, "value", 10.0)),
                condition("target_type", Map.of("tag", "celestialskilltree:dragons")), condition("wet", Map.of()),
                condition("astral_attuned", Map.of("constellation", "astralsorcery:discidia")),
                condition("astral_discovered", Map.of("constellation", "astralsorcery:armara")),
                condition("astral_attuned", Map.of()), condition("astral_tier", Map.of("tier", "luminance")),
                condition("food_level_at_least", Map.of("amount", 16.0)), condition("target_health_below", Map.of("fraction", 0.3)),
                condition("time_of_day", Map.of("time", "day")), condition("time_of_day", Map.of("time", "night")),
                condition("standing_still", Map.of("seconds", 2.0)), condition("raining", Map.of()),
                condition("beneficial_effects_at_least", Map.of("amount", 3.0)),
                condition("held_durability_below", Map.of("fraction", 0.1)));
        assertEquals(Condition.TYPES.size() + 3, conditions.size());
        for (Condition condition : conditions) {
            SkillEffect effect = new SkillEffect.ConditionalAttribute(ARMOR, "add_value", 1, condition);
            assertFalse(english(effect).contains("effect."), () -> "en_us lacks " + condition.type());
            assertFalse(portuguese(effect).contains("effect."), () -> "pt_br lacks " + condition.type());
        }
        SkillEffect dragonSlaying = new SkillEffect.DamageModifier(true, "all", 0.15, Optional.of(conditions.get(17)));
        assertEquals("+15% dano causado contra dragões.", portuguese(dragonSlaying));
        assertEquals("+1 Armor while below 50% health.", english(new SkillEffect.ConditionalAttribute(ARMOR, "add_value", 1, conditions.get(8))));
        assertEquals("+1 Armor with astralsorcery:armara discovered.",
                english(new SkillEffect.ConditionalAttribute(ARMOR, "add_value", 1, conditions.get(20))));
        assertEquals("+1 Armor while attuned to a constellation.",
                english(new SkillEffect.ConditionalAttribute(ARMOR, "add_value", 1, conditions.get(21))));
        assertEquals("+1 Armadura após alcançar luminance no Astral Sorcery.",
                portuguese(new SkillEffect.ConditionalAttribute(ARMOR, "add_value", 1, conditions.get(22))));
    }

    private static SkillEffect armorWhile(String type, String parameter, String value) {
        return new SkillEffect.ConditionalAttribute(ARMOR, "add_value", 1, condition(type, Map.of(parameter, value)));
    }

    @Test
    void biomesDimensionsAndCreaturesAreNamedInsteadOfShowingTheirIds() {
        assertEquals("+1 Armor while in a cold biome.", english(armorWhile("in_biome_tag", "tag", "c:is_cold")));
        assertEquals("+1 Armadura enquanto num bioma de deserto.", portuguese(armorWhile("in_biome_tag", "tag", "c:is_desert")));
        assertEquals("+1 Armor while in a Swamp biome.", english(armorWhile("in_biome_tag", "tag", "othermod:is_swamp")));
        assertEquals("+1 Armor while in The aether.", english(armorWhile("in_dimension", "dimension", "aether:the_aether")));
        SkillEffect ally = new SkillEffect.Trigger("on_kill", new SkillEffect.Action("raise_ally", 0, "minecraft:zombie", 200, 0), 100);
        assertTrue(english(ally).contains("raise a Zombie that"), () -> english(ally));
        SkillEffect cold = new SkillEffect.DamageModifier(false, "#minecraft:is_freezing", -0.1, Optional.empty());
        assertTrue(portuguese(cold).contains("dano de congelamento"), () -> portuguese(cold));
    }

    @Test
    void aSkillWithoutAWaitOfItsOwnShowsTheWaitTheGameApplies() {
        SkillEffect heal = new SkillEffect.Trigger("on_kill", new SkillEffect.Action("heal", 4, "", 0, 0), 0);
        SkillEffect meal = new SkillEffect.Trigger("on_kill", new SkillEffect.Action("self_effect", 0, "minecraft:saturation", 20, 0), 0);
        SkillEffect gust = new SkillEffect.Trigger("on_kill", new SkillEffect.Action("gust", 4, "", 0, 0), 0);
        assertTrue(english(heal).contains("4s"), () -> english(heal));
        assertTrue(english(meal).contains("10s"), () -> english(meal));
        assertFalse(english(gust).matches(".*\\ds.*"), () -> english(gust));
    }

    @Test
    void everyEffectHasATextInBothLanguages() {
        List<SkillEffect> effects = new ArrayList<>();
        SkillEffect.Special.KINDS.forEach(kind -> effects.add(new SkillEffect.Special(kind, 1, 1, 20)));
        SkillEffect.Action.TYPES.forEach(type ->
                effects.add(new SkillEffect.Trigger("on_kill", new SkillEffect.Action(type, 0.25, "minecraft:strength", 20, 0), 20)));
        effects.add(new SkillEffect.ConditionalEffect("minecraft:strength", 0, condition("sneaking", Map.of())));
        for (SkillEffect effect : effects) {
            for (String text : List.of(english(effect), portuguese(effect))) {
                assertFalse(text.contains("effect."), text);
                assertFalse(text.contains("%%"), text);
            }
        }
        assertEquals("+4% attack speed per missing heart.", english(new SkillEffect.Special("missing_health_attack_speed", 0.04, 1, 20)));
        assertEquals("hostile mobs within 25 blocks target you.", english(new SkillEffect.Special("taunt", 25, 0, 0)));
    }

    @Test
    void noTwoSkillsShareAName() {
        for (String language : List.of("en_us", "pt_br")) {
            Map<String, String> owners = new HashMap<>();
            translations(language).entrySet().stream()
                    .filter(entry -> entry.getKey().startsWith("theme.") || entry.getKey().startsWith("skill.") && entry.getKey().endsWith(".name"))
                    .forEach(entry -> {
                        String other = owners.put(entry.getValue().getAsString().toLowerCase(Locale.ROOT), entry.getKey());
                        assertNull(other, () -> language + ": " + other + " and " + entry.getKey() + " are both " + entry.getValue());
                    });
        }
    }

    @Test
    void aSeasoningNamesTheLevelOfItsEffect() {
        SkillEffect strongSpicy = new SkillEffect.Seasoning("spicy", "minecraft:strength", 400, 1, Optional.empty());
        assertEquals("food you cook gets the Spicy seasoning: Strength II for 20s.", english(strongSpicy));
        assertEquals("sua comida ganha o tempero Apimentado: Força II por 20s.", portuguese(strongSpicy));
    }
}
