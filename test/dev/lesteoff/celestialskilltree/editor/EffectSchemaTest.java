package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.Condition;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectSchemaTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/celestialskilltree");
    private static final Path PARSER = Path.of("src/main/java/dev/lesteoff/celestialskilltree/graph/EffectParser.java");
    private static final Pattern CASE = Pattern.compile("case ([^>]+)->");
    private static final Pattern LABEL = Pattern.compile("\"([a-z_]+)\"");

    private static Set<String> parserCaseLabels() throws IOException {
        Set<String> labels = new TreeSet<>();
        Matcher cases = CASE.matcher(Files.readString(PARSER));
        while (cases.find()) {
            Matcher label = LABEL.matcher(cases.group(1));
            while (label.find()) {
                labels.add(label.group(1));
            }
        }
        return labels;
    }

    @Test
    void everyEffectParserTypeHasASchema() throws IOException {
        Set<String> known = new HashSet<>(EffectSchema.EFFECTS.keySet());
        known.addAll(EffectSchema.ACTIONS.keySet());
        known.addAll(EffectSchema.CONDITIONS.keySet());
        Set<String> missing = new TreeSet<>(parserCaseLabels());
        missing.removeAll(known);
        assertTrue(missing.isEmpty(), () -> "no schema for " + missing);
    }

    @Test
    void summonerActionsAskOnlyForTheFieldsTheParserReads() {
        assertEquals(EffectSchema.ACTIONS.get("heal"), EffectSchema.ACTIONS.get("sacrifice_ally"));
        assertEquals(List.of(), EffectSchema.ACTIONS.get("shadow_exchange"));
        assertEquals(EffectSchema.ACTIONS.get("self_effect"), EffectSchema.ACTIONS.get("consume_allies"));
    }

    @Test
    void schemaCoversEveryDeclaredType() {
        Set<String> effects = new TreeSet<>(EffectParser.EFFECT_TYPES);
        effects.addAll(SkillEffect.Special.KINDS);
        assertEquals(effects, new TreeSet<>(EffectSchema.EFFECTS.keySet()));
        assertEquals(new TreeSet<>(SkillEffect.Action.TYPES), new TreeSet<>(EffectSchema.ACTIONS.keySet()));
        assertEquals(new TreeSet<>(Condition.TYPES), new TreeSet<>(EffectSchema.CONDITIONS.keySet()));
    }

    @Test
    void everyEffectTypeStartsWithItsRequiredFields() {
        EffectSchema.EFFECTS.forEach((type, fields) -> {
            JsonObject effect = EffectSchema.defaultEffect(type);
            assertEquals(type, effect.get("type").getAsString());
            fields.stream().filter(field -> !field.optional())
                    .forEach(field -> assertTrue(effect.has(field.name()), () -> type + " starts without " + field.name()));
        });
    }

    @Test
    void healAmountUsesTheParserLimit() {
        EffectSchema.Field amount = EffectSchema.ACTIONS.get("heal").get(0);
        assertEquals("amount", amount.name());
        assertTrue(amount.accepts(100) && !amount.accepts(101) && !amount.accepts(0));
    }

    @Test
    void healPercentTakesAShareOfTheHealth() {
        List<EffectSchema.Field> fields = EffectSchema.ACTIONS.get("heal_percent");
        assertEquals(List.of("amount"), fields.stream().map(EffectSchema.Field::name).toList());
        EffectSchema.Field amount = fields.get(0);
        assertTrue(amount.accepts(1) && !amount.accepts(1.1) && !amount.accepts(0));
    }

    @Test
    void everyLegendaryEffectOfTheListIsValidAsItComes() {
        for (String kind : SkillEffect.Special.KINDS) {
            ValidationReport report = new ValidationReport();
            JsonObject effect = EffectSchema.defaultEffect(kind);
            assertTrue(new EffectParser(KnownIds.PERMISSIVE).parse(new JsonFields(effect, "effect", "", report)).isPresent(), kind);
            assertTrue(report.issues().isEmpty(), () -> kind + ": " + report.issues());
            assertTrue(Files.isRegularFile(ASSETS.resolve(EffectSchema.iconOf(effect).substring("celestialskilltree:".length()))), kind);
        }
    }

    @Test
    void changingTheTypeKeepsTheFieldsBothTypesHave() {
        JsonObject attribute = JsonParser.parseString(
                "{'type':'attribute','attribute':'minecraft:generic.luck','operation':'add_multiplied_base','amount':0.3}").getAsJsonObject();
        JsonObject conditional = EffectSchema.retyped(attribute, EffectSchema.EFFECTS, "conditional_attribute");
        assertEquals("conditional_attribute", conditional.get("type").getAsString());
        assertEquals("minecraft:generic.luck", conditional.get("attribute").getAsString());
        assertEquals("add_multiplied_base", conditional.get("operation").getAsString());
        assertEquals(0.3, conditional.get("amount").getAsDouble());
        assertTrue(conditional.has("condition"));
    }

    @Test
    void changingTheTypeDropsAValueWithAnotherMeaning() {
        JsonObject attribute = JsonParser.parseString(
                "{'type':'attribute','attribute':'minecraft:generic.luck','operation':'add_value','amount':40}").getAsJsonObject();
        assertEquals(EffectSchema.defaultEffect("damage_modifier"), EffectSchema.retyped(attribute, EffectSchema.EFFECTS, "damage_modifier"));
        assertEquals(EffectSchema.defaultEffect("taunt"), EffectSchema.retyped(attribute, EffectSchema.EFFECTS, "taunt"));
    }
}
