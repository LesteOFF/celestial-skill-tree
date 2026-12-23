package dev.lesteoff.celestialskilltree.generation;

import com.google.gson.JsonElement;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class SpecializationParser {
    private SpecializationParser() {
    }

    public static Map<String, SpecializationProfile> parse(Map<String, JsonElement> files, ValidationReport report) {
        Map<String, SpecializationProfile> profiles = new TreeMap<>();
        new TreeMap<>(files).forEach((id, json) -> {
            String source = "skill_specializations/" + id;
            ValidationReport local = new ValidationReport();
            try {
                JsonFields fields = new JsonFields(json.getAsJsonObject(), source, "", local);
                if (flag(fields, "disabled")) return;
                fields.checkSchemaVersion();
                var profile = new SpecializationProfile(id, fields.id("class"), fields.text("name"), fields.text("description"),
                        ids(json.getAsJsonObject().get("themes")), Optional.ofNullable(json.getAsJsonObject().get("notables"))
                        .map(SpecializationParser::ids), flag(fields, "requires_notable"));
                if (local.hasErrors() || !Ids.isValid(id)) {
                    throw new IllegalArgumentException("invalid profile " + local.errors());
                }
                profiles.put(id, profile);
            } catch (RuntimeException invalid) {
                report.warn(source, "", "ignored specialization: " + invalid.getMessage());
            }
        });
        return Map.copyOf(profiles);
    }

    private static boolean flag(JsonFields fields, String key) {
        if (!fields.has(key)) return false;
        JsonElement value = fields.json().get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(key + " must be boolean");
        }
        return value.getAsBoolean();
    }

    static List<String> ids(JsonElement array) {
        List<String> result = new ArrayList<>();
        if (array == null || !array.isJsonArray()) throw new IllegalArgumentException("expected ID list");
        for (JsonElement value : array.getAsJsonArray()) {
            if (!value.isJsonPrimitive() || !Ids.isValid(value.getAsString())) {
                throw new IllegalArgumentException("invalid ID " + value);
            }
            result.add(value.getAsString());
        }
        return List.copyOf(result);
    }
}
