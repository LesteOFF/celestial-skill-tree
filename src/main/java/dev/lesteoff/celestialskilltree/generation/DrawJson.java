package dev.lesteoff.celestialskilltree.generation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DrawJson {
    public static final int VERSION = 2;
    private static final String VERSION_KEY = "version";
    private static final String CLASSES = "classes";
    private static final String CLASS = "class";
    private static final String PLACEMENTS = "placements";
    private static final String KEYSTONES = "keystones";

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
            return new Read(new TreeDraw(List.copyOf(classes)), false);
        } catch (RuntimeException unreadable) {
            return new Read(TreeDraw.EMPTY, true);
        }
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
        return json;
    }

    private static ClassDraw readClass(JsonObject json) {
        Map<String, Placement> placements = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject(PLACEMENTS).entrySet()) {
            Placement.read(entry.getValue().getAsString()).ifPresent(placement -> placements.put(entry.getKey(), placement));
        }
        List<String> keystones = new ArrayList<>();
        json.getAsJsonArray(KEYSTONES).forEach(keystone -> keystones.add(keystone.getAsString()));
        return new ClassDraw(json.get(CLASS).getAsString(), Map.copyOf(placements), List.copyOf(keystones));
    }
}
