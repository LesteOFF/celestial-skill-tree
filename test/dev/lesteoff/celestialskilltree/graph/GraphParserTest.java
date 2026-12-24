package dev.lesteoff.celestialskilltree.graph;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphParserTest {
    private static boolean mentions(GraphParser.Outcome outcome, String text) {
        return outcome.report().errors().stream().anyMatch(i -> i.toString().contains(text));
    }

    private static GraphParser.Outcome withEffects(String... effects) {
        TestGraphs testGraphs = TestGraphs.standard();
        JsonArray array = new JsonArray();
        for (String effect : effects) {
            array.add(JsonParser.parseString(effect));
        }
        testGraphs.node("a/compat", "a", "minor", 1).add("effects", array);
        testGraphs.edge("a/m1", "a/compat");
        return testGraphs.parse();
    }

    @Test
    void acceptsDamageTagScopesNamespacedTriggersAndWorldConditions() {
        GraphParser.Outcome outcome = withEffects(
                "{'type':'damage_modifier','direction':'dealt','scope':'#othermod:spells','amount':0.1}",
                "{'type':'trigger','trigger':'othermod:on_spell_cast','action':{'type':'heal','amount':1}}",
                "{'type':'damage_modifier','direction':'taken','scope':'all','amount':-0.1,"
                        + "'condition':{'type':'in_dimension','dimension':'aether:the_aether'}}",
                "{'type':'damage_modifier','direction':'taken','scope':'all','amount':-0.1,"
                        + "'condition':{'type':'in_biome_tag','tag':'c:is_cold'}}",
                "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':0.1,"
                        + "'condition':{'type':'sky_event','event':'eclipse'}}",
                "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':0.1,"
                        + "'condition':{'type':'wearing','tag':'othermod:robes'}}",
                "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':0.1,"
                        + "'condition':{'type':'attribute_at_least','attribute':'othermod:max_mana','value':200}}");
        assertTrue(outcome.snapshot().isPresent(), () -> outcome.report().errors().toString());
    }

    @Test
    void rejectsMalformedScopesTriggersAndWorldConditions() {
        GraphParser.Outcome outcome = withEffects(
                "{'type':'damage_modifier','direction':'dealt','scope':'#not a tag','amount':0.1}",
                "{'type':'trigger','trigger':'on_spell_cast','action':{'type':'heal','amount':1}}",
                "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':0.1,"
                        + "'condition':{'type':'sky_event','event':'blood_moon'}}",
                "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':0.1,"
                        + "'condition':{'type':'attribute_at_least','attribute':'othermod:max_mana'}}");
        assertTrue(mentions(outcome, "unknown scope '#not a tag'"));
        assertTrue(mentions(outcome, "unknown trigger 'on_spell_cast'"));
        assertTrue(mentions(outcome, "must be one of [eclipse, star_shower]"));
        assertTrue(mentions(outcome, "must be a number within"));
    }

    @Test
    void acceptsTheSituationConditionsAndChecksTheirLimits() {
        String bonus = "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':0.1,'condition':%s}";
        GraphParser.Outcome valid = withEffects(
                bonus.formatted("{'type':'target_health_below','fraction':0.3}"), bonus.formatted("{'type':'time_of_day','time':'night'}"),
                bonus.formatted("{'type':'standing_still','seconds':2}"), bonus.formatted("{'type':'raining'}"),
                bonus.formatted("{'type':'beneficial_effects_at_least','amount':3}"),
                bonus.formatted("{'type':'held_durability_below','fraction':0.1}"));
        assertTrue(valid.snapshot().isPresent(), () -> valid.report().errors().toString());
        assertTrue(mentions(withEffects(bonus.formatted("{'type':'time_of_day','time':'dusk'}")), "must be one of [day, night]"));
        assertTrue(mentions(withEffects(bonus.formatted("{'type':'standing_still','seconds':61}")), "must be a number within 0.0..60.0"));
        assertTrue(mentions(withEffects(bonus.formatted("{'type':'target_health_below'}")), "must be a number within"));
    }

    @Test
    void acceptsTheFirstHitPerfectBlockAndAllyEffect() {
        GraphParser.Outcome outcome = withEffects(
                "{'type':'trigger','trigger':'on_first_hit','action':{'type':'heal','amount':1}}",
                "{'type':'trigger','trigger':'on_perfect_block','cooldown_ticks':100,'action':{'type':'ally_effect','amount':6,"
                        + "'effect':'minecraft:absorption','duration_ticks':100,'amplifier':0}}");
        assertTrue(outcome.snapshot().isPresent(), () -> outcome.report().errors().toString());
    }

    @Test
    void acceptsSeasoningsColonistActionsAndTheFoodCondition() {
        GraphParser.Outcome outcome = withEffects(
                "{'type':'seasoning','id':'spicy','effect':'minecraft:strength','duration_ticks':600,'amplifier':0}",
                "{'type':'seasoning','id':'sea','effect':'minecraft:water_breathing','duration_ticks':600,'amplifier':0,"
                        + "'item_tag':'minecraft:fishes'}",
                "{'type':'trigger','trigger':'celestialskilltree:on_harvest','cooldown_ticks':200,'action':{'type':'grow_area','amount':3}}",
                "{'type':'trigger','trigger':'celestialskilltree:on_fish','cooldown_ticks':60,'action':{'type':'grant_experience','amount':2}}",
                "{'type':'conditional_attribute','attribute':'minecraft:generic.attack_damage','operation':'add_multiplied_base',"
                        + "'amount':0.05,'condition':{'type':'food_level_at_least','amount':16}}");
        assertTrue(outcome.snapshot().isPresent(), () -> outcome.report().errors().toString());
    }

    @Test
    void seasoningsSurviveTheNetworkCodec() throws java.io.IOException {
        GraphParser.Outcome outcome = withEffects(
                "{'type':'seasoning','id':'sea','effect':'minecraft:water_breathing','duration_ticks':600,'amplifier':1,"
                        + "'item_tag':'minecraft:fishes'}",
                "{'type':'seasoning','id':'spicy','effect':'minecraft:strength','duration_ticks':600,'amplifier':0}");
        SkillGraphSnapshot graph = outcome.snapshot().orElseThrow();
        assertEquals(graph.nodes(), GraphCodec.decode(GraphCodec.encode(graph)).nodes());
    }

    @Test
    void rejectsOutOfRangeColonistValues() {
        assertTrue(mentions(withEffects("{'type':'trigger','trigger':'celestialskilltree:on_fish','cooldown_ticks':60,"
                + "'action':{'type':'grant_experience','amount':51}}"), "grant_experience amount must be within (0, 50.0]"));
        assertTrue(mentions(withEffects("{'type':'trigger','trigger':'celestialskilltree:on_harvest','cooldown_ticks':60,"
                + "'action':{'type':'grow_area','amount':9}}"), "grow_area amount must be within (0, 8.0]"));
        assertTrue(mentions(withEffects("{'type':'conditional_attribute','attribute':'minecraft:generic.luck','operation':'add_value',"
                + "'amount':1,'condition':{'type':'food_level_at_least','amount':21}}"), "must be a number within 0.0..20.0"));
        assertTrue(mentions(withEffects("{'type':'seasoning','id':'spicy','effect':'minecraft:strength','duration_ticks':0,"
                + "'amplifier':0}"), "duration_ticks"));
        assertTrue(mentions(withEffects("{'type':'seasoning','id':'Not Valid','effect':'minecraft:strength','duration_ticks':600,"
                + "'amplifier':0}"), "seasoning id"));
    }
}
