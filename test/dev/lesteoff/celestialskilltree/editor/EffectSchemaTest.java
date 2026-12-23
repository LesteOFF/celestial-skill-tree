package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.graph.Condition;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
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
    void schemaCoversEveryDeclaredType() {
        assertEquals(EffectParser.EFFECT_TYPES, List.copyOf(EffectSchema.EFFECTS.keySet()));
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
}
