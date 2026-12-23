package dev.lesteoff.celestialskilltree.generation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.generation.StarDraw.StarBonus;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class DrawJson {
    public static final int VERSION = 2;
    private static final String VERSION_KEY = "version";
    private static final String CLASSES = "classes";
    private static final String CLASS = "class";
    private static final String PLACEMENTS = "placements";
    private static final String KEYSTONES = "keystones";
    private static final String LEGENDARIES = "legendaries";
    private static final String SHORTCUT_CLASS = "shortcut_class";
    private static final String STAR = "star";
    private static final String SPECIALIZATIONS = "specializations";
    private static final String ATTRIBUTE = "attribute";
    private static final String PERCENT = "percent";

    public record Read(TreeDraw draw, boolean discarded) {
    }

    private DrawJson() {
    }

    public static String write(TreeDraw draw) {
        JsonArray classes = new JsonArray();
        draw.classes().forEach(drawn -> classes.add(write(drawn)));
        JsonObject json = new JsonObject();
        json.addProperty(VERSION_KEY, VERSION);
        json.add(CLASSES, classes);
        draw.shortcutClass().ifPresent(shortcut -> json.addProperty(SHORTCUT_CLASS, shortcut));
        draw.star().ifPresent(star -> json.add(STAR, writeStar(star)));
        if (!draw.specializations().isEmpty()) {
            JsonObject profiles = new JsonObject();
            new java.util.TreeMap<>(draw.specializations()).forEach((id, profile) -> {
                JsonObject entry = new JsonObject();
                entry.addProperty("profile", profile.profileId());
                entry.add("themes", ids(profile.themes()));
                entry.add("notables", ids(profile.notables()));
                profiles.add(id, entry);
            });
            json.add(SPECIALIZATIONS, profiles);
        }
        return json.toString();
    }

    public static Read read(String text) {
        if (text.isEmpty()) {
            return new Read(TreeDraw.EMPTY, false);
        }
        try {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.get(VERSION_KEY).getAsInt() != VERSION) {
                return new Read(TreeDraw.EMPTY, true);
            }
            List<ClassDraw> classes = new ArrayList<>();
            json.getAsJsonArray(CLASSES).forEach(drawn -> classes.add(readClass(drawn.getAsJsonObject())));
            Optional<String> shortcut = json.has(SHORTCUT_CLASS) && json.get(SHORTCUT_CLASS).isJsonPrimitive()
                    ? Optional.of(json.get(SHORTCUT_CLASS).getAsString()) : Optional.empty();
            Optional<StarDraw> star = json.has(STAR) && json.get(STAR).isJsonArray()
                    ? Optional.of(readStar(json.getAsJsonArray(STAR))) : Optional.empty();
            return new Read(new TreeDraw(List.copyOf(classes), shortcut, star, profiles(json)), false);
        } catch (RuntimeException unreadable) {
            return new Read(TreeDraw.EMPTY, true);
        }
    }

    private static JsonArray ids(List<String> ids) {
        JsonArray array = new JsonArray();
        ids.forEach(array::add);
        return array;
    }

    private static Map<String, SpecializationDraw> profiles(JsonObject json) {
        if (!json.has(SPECIALIZATIONS) || !json.get(SPECIALIZATIONS).isJsonObject()) return Map.of();
        Map<String, SpecializationDraw> result = new LinkedHashMap<>();
        json.getAsJsonObject(SPECIALIZATIONS).entrySet().forEach(entry -> {
            try {
                JsonObject value = entry.getValue().getAsJsonObject();
                String id = value.get("profile").getAsString();
                var themes = SpecializationParser.ids(value.get("themes"));
                var notables = SpecializationParser.ids(value.get("notables"));
                if (Ids.isValid(entry.getKey()) && Ids.isValid(id) && themes.stream().distinct().count() >= 3) {
                    result.put(entry.getKey(), new SpecializationDraw(id, themes, notables));
                }
            } catch (RuntimeException invalid) {
                return;
            }
        });
        return Map.copyOf(result);
    }

    private static JsonObject write(ClassDraw drawn) {
        JsonObject placements = new JsonObject();
        drawn.placements().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> placements.addProperty(entry.getKey(), entry.getValue().write()));
        JsonArray keystones = new JsonArray();
        drawn.keystones().forEach(keystones::add);
        JsonObject json = new JsonObject();
        json.addProperty(CLASS, drawn.classId());
        json.add(PLACEMENTS, placements);
        json.add(KEYSTONES, keystones);
        if (!drawn.legendaries().isEmpty()) {
            JsonArray legendaries = new JsonArray();
            drawn.legendaries().forEach(legendaries::add);
            json.add(LEGENDARIES, legendaries);
        }
        return json;
    }

    private static ClassDraw readClass(JsonObject json) {
        Map<String, Placement> placements = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject(PLACEMENTS).entrySet()) {
            Placement.read(entry.getValue().getAsString()).ifPresent(placement -> placements.put(entry.getKey(), placement));
        }
        List<String> keystones = new ArrayList<>();
        json.getAsJsonArray(KEYSTONES).forEach(keystone -> keystones.add(keystone.getAsString()));
        List<String> legendaries = new ArrayList<>();
        if (json.has(LEGENDARIES) && json.get(LEGENDARIES).isJsonArray()) {
            json.getAsJsonArray(LEGENDARIES).forEach(legendary -> legendaries.add(legendary.getAsString()));
        }
        return new ClassDraw(json.get(CLASS).getAsString(), Map.copyOf(placements), List.copyOf(keystones), List.copyOf(legendaries));
    }

    private static JsonArray writeStar(StarDraw star) {
        JsonArray bonuses = new JsonArray();
        for (StarBonus bonus : star.bonuses()) {
            JsonObject entry = new JsonObject();
            entry.addProperty(ATTRIBUTE, bonus.attribute());
            entry.addProperty(PERCENT, bonus.percent());
            bonuses.add(entry);
        }
        return bonuses;
    }

    private static StarDraw readStar(JsonArray array) {
        List<StarBonus> bonuses = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            bonuses.add(new StarBonus(entry.get(ATTRIBUTE).getAsString(), entry.get(PERCENT).getAsDouble()));
        }
        return new StarDraw(List.copyOf(bonuses));
    }
}
