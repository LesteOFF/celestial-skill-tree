package dev.lesteoff.celestialskilltree.handtree;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record HandTree(
        int version,
        List<HandClass> classes,
        List<HandNode> nodes,
        List<HandLink> links,
        List<HandImage> images,
        Optional<String> startView) {
    public static final int VERSION = 1;
    static final List<String> REQUIRED_SKILL_RULES = List.of("all_of", "any_of");
    public static final HandTree EMPTY = new HandTree(VERSION, List.of(), List.of(), List.of(), List.of(), Optional.empty());

    public HandTree {
        classes = classes == null ? List.of() : List.copyOf(classes);
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        links = links == null ? List.of() : List.copyOf(links);
        images = images == null ? List.of() : List.copyOf(images);
        startView = startView == null ? Optional.empty() : startView;
    }

    public record HandClass(String id, String name, int color, String icon) {
    }

    public record HandNode(
            String id,
            String kind,
            Optional<String> classId,
            Vec2 position,
            String name,
            String text,
            String icon,
            int cost,
            int maxRank,
            JsonArray effects,
            double size,
            Optional<String> shape,
            Optional<Integer> color,
            Optional<String> exclusiveWith,
            Optional<String> hiddenUntil,
            boolean toggleable,
            double neighbourMultiplier,
            JsonObject requires,
            Optional<String> mirrorOf) {
        public HandNode {
            classId = classId == null ? Optional.empty() : classId;
            text = text == null ? "" : text;
            effects = effects == null ? new JsonArray() : effects.deepCopy();
            shape = shape == null ? Optional.empty() : shape;
            color = color == null ? Optional.empty() : color;
            exclusiveWith = exclusiveWith == null ? Optional.empty() : exclusiveWith;
            hiddenUntil = hiddenUntil == null ? Optional.empty() : hiddenUntil;
            requires = requires == null ? new JsonObject() : requires.deepCopy();
            mirrorOf = mirrorOf == null ? Optional.empty() : mirrorOf;
        }

        public HandNode mirrored(String newId, Optional<String> newClassId, Vec2 newPosition) {
            return new HandNode(newId, kind, newClassId, newPosition, name, text, icon, cost, maxRank, new JsonArray(), size, shape,
                    color, Optional.empty(), Optional.empty(), false, NodeTraits.NO_MULTIPLIER, new JsonObject(),
                    Optional.of(mirrorOf.orElse(id)));
        }

        public HandNode placed(String newId, Optional<String> newClassId, Vec2 newPosition) {
            return new HandNode(newId, kind, newClassId, newPosition, name, text, icon, cost, maxRank, effects, size, shape, color,
                    exclusiveWith, hiddenUntil, toggleable, neighbourMultiplier, requires, mirrorOf);
        }

        public HandNode relinked(Map<String, String> newIds, Map<String, String> newGroups) {
            JsonObject newRequires = requires.deepCopy();
            for (String rule : REQUIRED_SKILL_RULES) {
                if (newRequires.get(rule) instanceof JsonArray required) {
                    required.asList().replaceAll(term -> term instanceof JsonPrimitive primitive && newIds.containsKey(primitive.getAsString())
                            ? new JsonPrimitive(newIds.get(primitive.getAsString())) : term);
                }
            }
            return new HandNode(id, kind, classId, position, name, text, icon, cost, maxRank, effects, size, shape, color,
                    exclusiveWith.map(group -> newGroups.getOrDefault(group, group)), hiddenUntil, toggleable, neighbourMultiplier,
                    newRequires, mirrorOf.map(original -> newIds.getOrDefault(original, original)));
        }

        public HandNode(String id, String kind, Optional<String> classId, Vec2 position, String name, String text, String icon,
                        int cost, int maxRank, JsonArray effects, double size, Optional<String> shape,
                        Optional<String> exclusiveWith, Optional<String> hiddenUntil, boolean toggleable,
                        double neighbourMultiplier, JsonObject requires, Optional<String> mirrorOf) {
            this(id, kind, classId, position, name, text, icon, cost, maxRank, effects, size, shape, Optional.empty(),
                    exclusiveWith, hiddenUntil, toggleable, neighbourMultiplier, requires, mirrorOf);
        }
    }

    public record HandLink(String a, String b, String style, List<Vec2> curve, boolean hidden) {
        public HandLink {
            curve = curve == null ? List.of() : List.copyOf(curve);
        }
    }

    public record HandImage(
            String id,
            String texture,
            String text,
            Vec2 position,
            double width,
            double height,
            double rotation,
            String align,
            boolean locked) {
        public HandImage {
            texture = texture == null ? "" : texture;
            text = text == null ? "" : text;
            align = align == null ? "center" : align;
        }
    }
}
