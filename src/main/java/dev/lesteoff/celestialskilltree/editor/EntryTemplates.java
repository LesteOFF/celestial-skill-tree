package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public final class EntryTemplates {
    public static final String DEFAULT_EFFECT = "{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":1}";
    private static final String DEFAULT_ICON = "minecraft:nether_star";
    private static final String BLACK_HOLE_ICON = "celestialskilltree:textures/skill_icons/black_hole.png";
    private static final double BLACK_HOLE_MULTIPLIER = 1.5;

    private EntryTemplates() {
    }

    public static JsonObject effect() {
        return JsonParser.parseString(DEFAULT_EFFECT).getAsJsonObject();
    }

    public static JsonObject withEffect(JsonObject entry) {
        JsonArray effects = new JsonArray();
        effects.add(effect());
        entry.add("effects", effects);
        return entry;
    }

    public static String uniqueId(String base, Predicate<String> taken) {
        String candidate = base;
        for (int number = 2; taken.test(candidate); number++) {
            candidate = base + "_" + number;
        }
        return candidate;
    }

    public static String classPath(String classId) {
        return classId.substring(classId.indexOf(':') + 1);
    }

    public static HandTree.HandNode emptyNode(HandTree tree, Optional<String> classId, Vec2 position, String name) {
        String id = HandTreeOperations.nextId(tree, base(classId, "skill"));
        return node(id, NodeType.MINOR, classId, position, name, "", DEFAULT_ICON, new JsonArray(), NodeTraits.NO_MULTIPLIER);
    }

    public static HandTree.HandNode nodeWithEffect(HandTree tree, Optional<String> classId, Vec2 position, String name, JsonObject effect) {
        String id = HandTreeOperations.nextId(tree, base(classId, "skill"));
        JsonArray effects = new JsonArray();
        if (effect != null) {
            effects.add(effect.deepCopy());
        }
        return node(id, NodeType.MINOR, classId, position, name, "", EffectSchema.iconOf(effect), effects, NodeTraits.NO_MULTIPLIER);
    }

    public static HandTree.HandNode keystoneNode(HandTree tree, Optional<String> classId, Vec2 position, String name, String text) {
        String id = HandTreeOperations.nextId(tree, base(classId, "keystone"));
        JsonArray effects = new JsonArray();
        effects.add(effect());
        return node(id, NodeType.KEYSTONE, classId, position, name, text, DEFAULT_ICON, effects, NodeTraits.NO_MULTIPLIER);
    }

    public static HandTree.HandNode blackHoleNode(HandTree tree, Optional<String> classId, Vec2 position, String name) {
        String id = HandTreeOperations.nextId(tree, base(classId, "black_hole"));
        return node(id, NodeType.NOTABLE, classId, position, name, "", BLACK_HOLE_ICON, new JsonArray(), BLACK_HOLE_MULTIPLIER);
    }

    public static HandTree.HandNode rootNode(HandTree tree, Optional<String> classId, Vec2 position, String name) {
        String id = HandTreeOperations.nextId(tree, base(classId, "hub"));
        return node(id, NodeType.ROOT, classId, position, name, "", DEFAULT_ICON, new JsonArray(), NodeTraits.NO_MULTIPLIER);
    }

    public static HandTree.HandClass newClass(HandTree tree, String name) {
        Set<String> used = new HashSet<>();
        if (tree != null) {
            for (HandTree.HandClass handClass : tree.classes()) {
                used.add(handClass.id());
            }
        }
        String id = uniqueId(EditorDocument.NAMESPACE + ":new_class", used::contains);
        int color = HandTreeConversion.CLASS_COLORS.get(used.size() % HandTreeConversion.CLASS_COLORS.size());
        return new HandTree.HandClass(id, name, color, DEFAULT_ICON);
    }

    public static HandTree.HandImage newImage(HandTree tree, String texture, Vec2 position) {
        String id = numberedImageId(tree, "image");
        Vec2 rounded = new Vec2(Math.round(position.x()), Math.round(position.y()));
        return new HandTree.HandImage(id, texture == null ? "" : texture, "", rounded, 48.0, 48.0, 0.0, "center", false);
    }

    public static HandTree.HandImage newText(HandTree tree, String initialText, Vec2 position) {
        String id = numberedImageId(tree, "text");
        Vec2 rounded = new Vec2(Math.round(position.x()), Math.round(position.y()));
        return new HandTree.HandImage(id, "", initialText == null ? "" : initialText, rounded, 110.0, 18.0, 0.0, "center", false);
    }

    private static String numberedImageId(HandTree tree, String prefix) {
        Set<String> used = new HashSet<>();
        if (tree != null) {
            for (HandTree.HandImage image : tree.images()) {
                used.add(image.id());
            }
        }
        int number = 1;
        while (used.contains(prefix + "_" + number)) {
            number++;
        }
        return prefix + "_" + number;
    }

    private static String base(Optional<String> classId, String suffix) {
        return classId.filter(id -> !id.isEmpty()).map(id -> id + "/" + suffix).orElse(EditorDocument.NAMESPACE + ":" + suffix);
    }

    private static HandTree.HandNode node(String id, NodeType type, Optional<String> classId, Vec2 position, String name, String text,
                                          String icon, JsonArray effects, double neighbourMultiplier) {
        Vec2 rounded = new Vec2(Math.round(position.x()), Math.round(position.y()));
        return new HandTree.HandNode(
                id,
                type.serializedName(),
                classId.filter(value -> !value.isEmpty()),
                rounded,
                name,
                text,
                icon,
                type.defaultCost(),
                SkillNodeDefinition.SINGLE_RANK,
                effects,
                1.0,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                neighbourMultiplier,
                new JsonObject(),
                Optional.empty()
        );
    }
}
