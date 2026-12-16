package dev.lesteoff.celestialskilltree.handtree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.NodeSources;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class HandTreeConversion {
    public static final List<Integer> CLASS_COLORS = List.of(
            0xFF7B9CFF,
            0xFFFFB454,
            0xFFFF6E6E,
            0xFF6BE59C,
            0xFF5CE1E6,
            0xFFD88CFF,
            0xFFFF8EC6,
            0xFFFFE066,
            0xFF7AD7FF,
            0xFFFF9861,
            0xFFA5E868,
            0xFF9E8CFF,
            0xFFFF75A0,
            0xFF66D1B8,
            0xFFF2C97D,
            0xFF8FB8FF
    );

    private static final String HIDDEN_SECTOR = "celestialskilltree:hidden";
    private static final int HIDDEN_COLOR = 0xFFBE96FF;
    private static final String FALLBACK_ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";
    private static final String SCRATCH_CLASS_ID = "celestialskilltree:new_class";
    private static final String SCRATCH_NODE_ID = "celestialskilltree:new_class/hub";
    private static final String SCRATCH_CLASS_NAME = "New class";
    private static final String SCRATCH_CLASS_NAME_PT = "Nova classe";

    private HandTreeConversion() {
    }

    public static HandTree fromGraph(SkillGraphSnapshot graph, EditorDocument catalog) {
        return fromGraph(graph, catalog == null ? Map.of() : catalog.files());
    }

    public static HandTree fromGraph(SkillGraphSnapshot graph, Map<String, JsonObject> catalogFiles) {
        Map<String, JsonObject> files = catalogFiles == null ? Map.of() : catalogFiles;
        List<HandTree.HandClass> classes = convertClasses(graph, files);
        List<HandTree.HandNode> nodes = convertNodes(graph, files);
        List<HandTree.HandLink> links = convertLinks(graph);
        List<HandTree.HandImage> images = convertImages(graph);
        return new HandTree(HandTree.VERSION, classes, nodes, links, images, graph.startView());
    }

    public static HandTree fromScratch() {
        return fromScratch(SCRATCH_CLASS_NAME);
    }

    public static String scratchClassName(String language) {
        return language.startsWith("pt_") ? SCRATCH_CLASS_NAME_PT : SCRATCH_CLASS_NAME;
    }

    public static HandTree fromScratch(String className) {
        HandTree.HandClass starterClass = new HandTree.HandClass(
                SCRATCH_CLASS_ID,
                className,
                CLASS_COLORS.get(0),
                FALLBACK_ICON
        );
        HandTree.HandNode starterHub = new HandTree.HandNode(
                SCRATCH_NODE_ID,
                NodeType.ROOT.serializedName(),
                Optional.of(SCRATCH_CLASS_ID),
                new Vec2(0.0, 0.0),
                className,
                "",
                FALLBACK_ICON,
                NodeType.ROOT.defaultCost(),
                SkillNodeDefinition.SINGLE_RANK,
                new JsonArray(),
                1.0,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                NodeTraits.NO_MULTIPLIER,
                new JsonObject(),
                Optional.empty()
        );
        return new HandTree(HandTree.VERSION, List.of(starterClass), List.of(starterHub), List.of(), List.of(), Optional.empty());
    }

    private static List<HandTree.HandClass> convertClasses(SkillGraphSnapshot graph, Map<String, JsonObject> files) {
        List<HandTree.HandClass> classes = new ArrayList<>();
        int colorIndex = 0;
        for (Sector sector : graph.sectors()) {
            if (HandTreeAssembler.NO_CLASS.equals(sector.id())) {
                continue;
            }
            JsonObject classJson = files.get(NodeSources.classPath(sector.id()));
            String name = className(sector, classJson);
            String icon = classIcon(graph, sector, classJson);
            int color = classColor(sector.id(), classJson, colorIndex);
            colorIndex++;
            classes.add(new HandTree.HandClass(sector.id(), name, color, icon));
        }
        return classes;
    }

    private static String className(Sector sector, JsonObject classJson) {
        Optional<String> fromJson = nonEmptyString(classJson, "name");
        if (fromJson.isPresent()) {
            return fromJson.get();
        }
        if (sector.nameKey() != null && !sector.nameKey().isEmpty()) {
            return sector.nameKey();
        }
        return sector.id();
    }

    private static String classIcon(SkillGraphSnapshot graph, Sector sector, JsonObject classJson) {
        Optional<String> fromJson = nonEmptyString(classJson, "icon").filter(Ids::isValid);
        if (fromJson.isPresent()) {
            return fromJson.get();
        }
        if (!sector.isRootless()) {
            Optional<String> rootIcon = graph.node(sector.root()).map(SkillNodeDefinition::icon).filter(Ids::isValid);
            if (rootIcon.isPresent()) {
                return rootIcon.get();
            }
        }
        for (SkillNodeDefinition node : graph.nodes().values()) {
            if (sector.id().equals(node.sector()) && Ids.isValid(node.icon())) {
                return node.icon();
            }
        }
        return FALLBACK_ICON;
    }

    private static int classColor(String sectorId, JsonObject classJson, int colorIndex) {
        Optional<Integer> fromJson = integerField(classJson, "color");
        if (fromJson.isPresent()) {
            return fromJson.get();
        }
        if (HIDDEN_SECTOR.equals(sectorId)) {
            return HIDDEN_COLOR;
        }
        return CLASS_COLORS.get(colorIndex % CLASS_COLORS.size());
    }

    private static Optional<String> customFrame(SkillNodeDefinition node) {
        boolean custom = !node.frame().equals(HandTreeAssembler.defaultFrame(node.type())) && HandTreeJson.SHAPES.contains(node.frame());
        return custom ? Optional.of(node.frame()) : Optional.empty();
    }

    private static List<HandTree.HandNode> convertNodes(SkillGraphSnapshot graph, Map<String, JsonObject> files) {
        List<HandTree.HandNode> nodes = new ArrayList<>();
        for (SkillNodeDefinition node : graph.nodes().values()) {
            Optional<String> classId = HandTreeAssembler.NO_CLASS.equals(node.sector())
                    ? Optional.empty()
                    : Optional.of(node.sector());
            nodes.add(new HandTree.HandNode(
                    node.id(),
                    node.type().serializedName(),
                    classId,
                    node.position(),
                    node.nameKey(),
                    node.descriptionKey(),
                    node.icon(),
                    node.cost(),
                    node.maxRank(),
                    NodeSources.effectsOf(files, node),
                    node.size(),
                    customFrame(node),
                    node.color(),
                    node.exclusiveGroup(),
                    node.traits().hiddenUntil(),
                    node.traits().toggleable(),
                    node.traits().neighbourMultiplier(),
                    serializeRequirements(node.requirements()),
                    Optional.empty()
            ));
        }
        return nodes;
    }

    private static JsonObject serializeRequirements(Requirements requirements) {
        JsonObject json = new JsonObject();
        if (requirements == null || requirements.isEmpty()) {
            return json;
        }
        if (!requirements.allOf().isEmpty()) {
            json.add("all_of", stringArray(requirements.allOf()));
        }
        if (!requirements.anyOf().isEmpty()) {
            json.add("any_of", stringArray(requirements.anyOf()));
        }
        if (requirements.minimumSectorPoints() > 0) {
            json.addProperty("class_points", requirements.minimumSectorPoints());
        }
        return json;
    }

    private static JsonArray stringArray(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    private static List<HandTree.HandLink> convertLinks(SkillGraphSnapshot graph) {
        List<HandTree.HandLink> links = new ArrayList<>();
        for (SkillConnection conn : graph.connections()) {
            links.add(new HandTree.HandLink(conn.a(), conn.b(), conn.style(), conn.points(), conn.hidden()));
        }
        return links;
    }

    private static List<HandTree.HandImage> convertImages(SkillGraphSnapshot graph) {
        List<HandTree.HandImage> images = new ArrayList<>();
        for (TreeImage image : graph.images()) {
            images.add(new HandTree.HandImage(image.id(), image.texture(), image.text(), image.position(),
                    image.width(), image.height(), image.rotation(), image.align()));
        }
        return images;
    }

    private static Optional<String> nonEmptyString(JsonObject json, String key) {
        if (json == null || !json.has(key)) {
            return Optional.empty();
        }
        JsonElement element = json.get(key);
        if (!element.isJsonPrimitive()) {
            return Optional.empty();
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isString()) {
            return Optional.empty();
        }
        String value = primitive.getAsString();
        return value.isEmpty() ? Optional.empty() : Optional.of(value);
    }

    private static Optional<Integer> integerField(JsonObject json, String key) {
        if (json == null || !json.has(key)) {
            return Optional.empty();
        }
        JsonElement element = json.get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BigDecimal(element.getAsString()).intValueExact());
        } catch (NumberFormatException | ArithmeticException invalid) {
            return Optional.empty();
        }
    }
}
