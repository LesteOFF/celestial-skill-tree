package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;

import java.util.Map;
import java.util.Optional;

final class CatalogFixtures {
    static final String CLASS = "celestialskilltree:testers";
    static final String THEME = "celestialskilltree:testers/sample";
    private static final String ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";

    private CatalogFixtures() {
    }

    static CatalogParser.Outcome parse(JsonObject classFile, JsonObject theme) {
        return new CatalogParser(McKnownIds.INSTANCE).parse(
                new CatalogSources(Map.of(CLASS, classFile), Map.of(THEME, theme), Map.<String, JsonElement>of(), Optional.empty()));
    }

    static CatalogParser.Outcome parseMany(JsonObject classFile, Map<String, JsonElement> themes) {
        return new CatalogParser(McKnownIds.INSTANCE).parse(
                new CatalogSources(Map.of(CLASS, classFile), themes, Map.<String, JsonElement>of(), Optional.empty()));
    }

    static Map<String, JsonElement> sampleThemes(int count, String... blackHoleThemes) {
        Map<String, JsonElement> themes = new java.util.TreeMap<>();
        for (int index = 0; index < count; index++) {
            themes.put(THEME + index, themeWith(conditionalNotable("plain_" + index), attributeNotable("strong_" + index)));
        }
        for (String name : blackHoleThemes) {
            themes.put("celestialskilltree:testers/" + name, themeWith(blackHoleNotable(name)));
        }
        return themes;
    }

    static JsonObject blackHoleNotable(String id) {
        return with(conditionalNotable(id), "neighbour_multiplier", new com.google.gson.JsonPrimitive(2.0));
    }

    static JsonObject classFile() {
        return json("""
                {"name": "sector.testers", "icon": "%s",
                 "hub": {"effects": [%s]},
                 "trunk": {"name": "trunk.testers", "effects": [%s]}}""".formatted(ICON, attribute(), attribute()));
    }

    static JsonObject classWithGate() {
        JsonObject file = classFile();
        file.add("gate", json("""
                {"name": "gate.testers", "effects": [%s]}""".formatted(attribute())));
        return file;
    }

    static JsonObject themeWith(JsonObject... notables) {
        JsonObject theme = json("""
                {"class": "%s", "name": "theme.testers.sample", "icon": "%s",
                 "minor": {"effects": [%s]}}""".formatted(CLASS, ICON, attribute()));
        JsonArray array = new JsonArray();
        for (JsonObject notable : notables) {
            array.add(notable);
        }
        theme.add("notables", array);
        return theme;
    }

    static JsonObject attributeNotable(String id) {
        return json("""
                {"id": "%s", "name": "skill.testers.%s", "effects": [%s]}""".formatted(id, id, attribute()));
    }

    static JsonObject attributeNotable(String id, String attribute) {
        return json("""
                {"id": "%s", "name": "skill.testers.%s", "effects": [
                  {"type": "attribute", "attribute": "%s", "operation": "add_value", "amount": 1.0}]}""".formatted(id, id, attribute));
    }

    static JsonObject conditionalNotable(String id) {
        return json("""
                {"id": "%s", "name": "skill.testers.%s", "effects": [
                  {"type": "conditional_attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value",
                   "amount": 1.0, "condition": {"type": "sky_event", "event": "eclipse"}}]}""".formatted(id, id));
    }

    static JsonObject with(JsonObject notable, String key, JsonElement value) {
        notable.add(key, value);
        return notable;
    }

    private static String attribute() {
        return """
                {"type": "attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value", "amount": 1.0}""";
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }
}
