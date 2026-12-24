package dev.lesteoff.celestialskilltree.graph;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public final class JsonFields {
    public static final double MAX_MAGNITUDE = 1_000;
    private static final String NOTE_PREFIX = "_";
    private static final int LETTERS_PER_TYPO = 3;

    private final JsonObject json;
    private final String source;
    private final String prefix;
    private final ValidationReport report;
    private final Set<String> knownKeys = new TreeSet<>();
    private final List<JsonFields> children = new ArrayList<>();
    private boolean broken;

    public JsonFields(JsonObject json, String source, String prefix, ValidationReport report) {
        this.json = json;
        this.source = source;
        this.prefix = prefix;
        this.report = report;
    }

    public JsonObject json() {
        return json;
    }

    public boolean has(String key) {
        knownKeys.add(key);
        return json.has(key);
    }

    public JsonFields expect(String... keys) {
        knownKeys.addAll(List.of(keys));
        return this;
    }

    public void error(String key, String message) {
        broken = true;
        report.error(source, prefix + key, message);
    }

    public void missing(String key, String message) {
        report.missing(source, prefix + key, message);
    }

    public JsonFields child(JsonObject child, String childPrefix) {
        JsonFields fields = new JsonFields(child, source, prefix + childPrefix, report);
        children.add(fields);
        return fields;
    }

    public void warnUnknown() {
        if (!broken) {
            json.keySet().stream().filter(key -> !knownKeys.contains(key) && !key.startsWith(NOTE_PREFIX))
                    .forEach(key -> warn(key, "unknown field '" + key + "' is ignored"
                            + closestKnown(key).map(guess -> ", did you mean '" + guess + "'?").orElse("")));
        }
        children.forEach(JsonFields::warnUnknown);
    }

    private Optional<String> closestKnown(String written) {
        return knownKeys.stream().filter(key -> !json.has(key))
                .filter(key -> key.startsWith(written) || typos(key, written) <= Math.max(1, written.length() / LETTERS_PER_TYPO))
                .min(Comparator.comparingInt(key -> typos(key, written)));
    }

    private static int typos(String key, String written) {
        return StringUtils.getLevenshteinDistance(key, written);
    }

    public String text(String key) {
        if (!has(key) || !json.get(key).isJsonPrimitive()) {
            error(key, "missing string");
            return null;
        }
        String value = json.get(key).getAsString();
        if (value.isEmpty() || value.length() > GraphParser.MAX_TEXT) {
            error(key, "length must be 1.." + GraphParser.MAX_TEXT);
            return null;
        }
        return value;
    }

    public String id(String key) {
        String value = text(key);
        if (value != null && !Ids.isValid(value)) {
            error(key, "invalid namespaced id '" + value + "'");
            return null;
        }
        return value;
    }

    public Optional<String> optionalText(String key) {
        return has(key) ? Optional.ofNullable(text(key)) : Optional.empty();
    }

    public Optional<String> optionalId(String key) {
        return has(key) ? Optional.ofNullable(id(key)) : Optional.empty();
    }

    public void warn(String key, String message) {
        report.warn(source, prefix + key, message);
    }

    public double number(String key) {
        if (!has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isNumber()) {
            error(key, "missing number");
            return Double.NaN;
        }
        return json.get(key).getAsDouble();
    }

    public void requireBounded(String key, double value) {
        if (!Double.isFinite(value) || Math.abs(value) > MAX_MAGNITUDE) {
            error(key, "must be finite and within +/-1000");
        }
    }

    public int integer(String key, int fallback) {
        if (!has(key)) {
            return fallback;
        }
        if (!json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isNumber()) {
            error(key, "must be a number");
            return fallback;
        }
        double written = json.get(key).getAsDouble();
        int value = (int) written;
        if (value != written) {
            warn(key, "must be a whole number: " + json.get(key) + " is read as " + value);
        }
        return value;
    }

    public int integerWithin(String key, int fallback, int min, int max) {
        int value = integer(key, fallback);
        if (value < min || value > max) {
            error(key, "must be within " + min + ".." + max);
        }
        return value;
    }

    public boolean flag(String key) {
        return flag(key, false);
    }

    public boolean flag(String key, boolean fallback) {
        if (!isPrimitive(key)) {
            return fallback;
        }
        boolean value = json.get(key).getAsBoolean();
        if (!json.getAsJsonPrimitive(key).isBoolean()) {
            warn(key, "must be true or false: " + json.get(key) + " is read as " + value);
        }
        return value;
    }

    public String rawText(String key, String fallback) {
        return isPrimitive(key) ? json.get(key).getAsString() : fallback;
    }

    public Optional<String> optionalRawText(String key) {
        return Optional.ofNullable(rawText(key, null));
    }

    private boolean isPrimitive(String key) {
        if (has(key) && !json.get(key).isJsonPrimitive()) {
            error(key, "must be a single value");
        }
        return json.has(key) && json.get(key).isJsonPrimitive();
    }

    public Optional<JsonArray> array(String key) {
        if (!has(key) || !json.get(key).isJsonArray()) {
            error(key, "missing array");
            return Optional.empty();
        }
        return Optional.of(json.getAsJsonArray(key));
    }

    public Optional<JsonFields> object(String key) {
        if (!has(key) || !json.get(key).isJsonObject()) {
            error(key, "missing object");
            return Optional.empty();
        }
        return Optional.of(child(json.getAsJsonObject(key), key + "."));
    }

    public void checkSchemaVersion() {
        if (has("schema_version") && json.get("schema_version").getAsInt() != GraphParser.SUPPORTED_SCHEMA) {
            error("schema_version", "unsupported version " + json.get("schema_version") + " (supported: "
                    + GraphParser.SUPPORTED_SCHEMA + ")");
        }
    }
}
