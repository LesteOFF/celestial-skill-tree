package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonElement;
import dev.lesteoff.celestialskilltree.client.screen.SkillTexts;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.Optional;

final class EffectSentence {
    private static final EffectParser PARSER = new EffectParser(KnownIds.PERMISSIVE);
    private static final String SOURCE = "editor";

    private JsonElement described;
    private Optional<SkillTexts.EffectLine> line = Optional.empty();

    Optional<SkillTexts.EffectLine> of(JsonElement effect) {
        if (!effect.equals(described)) {
            described = effect.deepCopy();
            line = parse(effect);
        }
        return line;
    }

    private static Optional<SkillTexts.EffectLine> parse(JsonElement effect) {
        if (!effect.isJsonObject()) {
            return Optional.empty();
        }
        try {
            ValidationReport report = new ValidationReport();
            Optional<SkillTexts.EffectLine> parsed = PARSER.parse(new JsonFields(effect.getAsJsonObject(), SOURCE, "", report))
                    .map(SkillTexts::effectLine);
            return report.hasErrors() ? Optional.empty() : parsed;
        } catch (RuntimeException incomplete) {
            return Optional.empty();
        }
    }
}
