package dev.lesteoff.celestialskilltree.handtree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TraitsParser;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class HandTreeJson {
    public static final String TREE_FILE = "tree.json";
    public static final String CLASSES_DIR = "classes/";
    public static final String NO_CLASS_FILE = "classes/_none.json";
    public static final Set<String> KINDS = Set.of("root", "minor", "notable", "major", "keystone", "legendary", "star", "portal");
    public static final List<String> SHAPES = List.of("lesser", "notable", "major", "keystone", "class", "gateway");
    private static final Pattern LEGENDARY_SHAPE = Pattern.compile("legendary_[a-z0-9_]+");
    public static final int MAX_COLOR = 0xFFFFFF;
    public static final double MIN_NODE_SIZE = 0.01;
    public static final double MAX_NODE_SIZE = 100;
    private static final String FRAGMENT_SOURCE = "clipboard";
    public static final Set<String> LINK_STYLES = Set.of("path", SkillConnection.RING_STYLE, SkillConnection.PORTAL_STYLE);
    private static final String DEFAULT_LINK_STYLE = "path";
    private static final String FALLBACK_ICON = "minecraft:nether_star";
    private static final String FALLBACK_ALIGN = "center";
    private static final Vec2 ORIGIN = new Vec2(0.0, 0.0);

    private HandTreeJson() {
    }

    public static String classFile(String classId) {
        String namespace = Ids.namespace(classId);
        String path = Ids.path(classId);
        return namespace.equals(CelestialSkillTree.MODID)
                ? CLASSES_DIR + path + ".json"
                : CLASSES_DIR + namespace + "/" + path + ".json";
    }

    public static boolean isShape(String shape) {
        return SHAPES.contains(shape) || LEGENDARY_SHAPE.matcher(shape).matches();
    }

    public static Optional<HandTree> read(Path folder, ValidationReport report) {
        if (folder == null || !Files.isDirectory(folder) || !Files.isRegularFile(folder.resolve(TREE_FILE))) {
            return Optional.empty();
        }
        Map<String, JsonObject> files = new TreeMap<>();
        readObject(folder.resolve(TREE_FILE), TREE_FILE, files, report);
        Path classesDir = folder.resolve("classes");
        if (Files.isDirectory(classesDir)) {
            try (Stream<Path> walk = Files.walk(classesDir)) {
                List<Path> jsonFiles = walk
                        .filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(".json"))
                        .sorted(Comparator.comparing(path -> folder.relativize(path).toString().replace('\\', '/')))
                        .toList();
                for (Path file : jsonFiles) {
                    String relative = folder.relativize(file).toString().replace('\\', '/');
                    readObject(file, relative, files, report);
                }
            } catch (IOException failure) {
                report.error(CLASSES_DIR, "", "could not read classes folder: " + failure.getMessage());
            }
        }
        return parse(files, report);
    }

    private static void readObject(Path file, String relativePath, Map<String, JsonObject> files, ValidationReport report) {
        try {
            JsonElement element = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!element.isJsonObject()) {
                report.error(relativePath, "", "must be a JSON object");
                return;
            }
            files.put(relativePath, element.getAsJsonObject());
        } catch (IOException | RuntimeException failure) {
            report.error(relativePath, "", "unreadable JSON: " + failure.getMessage());
        }
    }

    public static Map<String, JsonObject> files(HandTree tree) {
        Map<String, JsonObject> result = new TreeMap<>();
        result.put(TREE_FILE, serializeTree(tree));

        for (HandTree.HandClass handClass : tree.classes()) {
            result.put(classFile(handClass.id()), emptyClassFile());
        }

        Map<String, String> nodeFiles = new HashMap<>();
        for (HandTree.HandNode node : tree.nodes()) {
            String target = node.classId().map(HandTreeJson::classFile).orElse(NO_CLASS_FILE);
            nodeFiles.put(node.id(), target);
            result.computeIfAbsent(target, key -> emptyClassFile())
                    .getAsJsonArray("nodes")
                    .add(serializeNode(node));
        }

        for (HandTree.HandLink link : tree.links()) {
            String fileA = nodeFiles.getOrDefault(link.a(), NO_CLASS_FILE);
            String fileB = nodeFiles.getOrDefault(link.b(), NO_CLASS_FILE);
            String target;
            if (fileA.equals(fileB)) {
                target = fileA;
            } else {
                String smaller = link.a().compareTo(link.b()) <= 0 ? link.a() : link.b();
                target = nodeFiles.getOrDefault(smaller, NO_CLASS_FILE);
            }
            result.computeIfAbsent(target, key -> emptyClassFile())
                    .getAsJsonArray("links")
                    .add(serializeLink(link));
        }

        return result;
    }

    public record Fragment(List<HandTree.HandNode> nodes, List<HandTree.HandLink> links) {
    }

    public static JsonObject fragmentJson(Fragment fragment) {
        JsonArray nodes = new JsonArray();
        fragment.nodes().forEach(node -> nodes.add(serializeNode(node)));
        JsonArray links = new JsonArray();
        fragment.links().forEach(link -> links.add(serializeLink(link)));
        JsonObject json = new JsonObject();
        json.add("nodes", nodes);
        json.add("links", links);
        return json;
    }

    public static Optional<Fragment> parseFragment(JsonObject json) {
        ValidationReport report = new ValidationReport();
        JsonFields fields = new JsonFields(json, FRAGMENT_SOURCE, "", report);
        List<HandTree.HandNode> nodes = new ArrayList<>();
        List<HandTree.HandLink> links = new ArrayList<>();
        parseNodes(fields, mentionedClasses(json), new HashSet<>(), nodes);
        parseLinks(fields, links);
        Set<String> ids = new HashSet<>();
        nodes.forEach(node -> ids.add(node.id()));
        boolean linksInside = links.stream().allMatch(link -> ids.contains(link.a()) && ids.contains(link.b()));
        if (report.hasErrors() || nodes.isEmpty() || !linksInside) {
            return Optional.empty();
        }
        return Optional.of(new Fragment(nodes, links));
    }

    private static Set<String> mentionedClasses(JsonObject json) {
        Set<String> classes = new HashSet<>();
        if (json.has("nodes") && json.get("nodes").isJsonArray()) {
            for (JsonElement node : json.getAsJsonArray("nodes")) {
                if (node.isJsonObject() && node.getAsJsonObject().has("class") && node.getAsJsonObject().get("class").isJsonPrimitive()) {
                    classes.add(node.getAsJsonObject().get("class").getAsString());
                }
            }
        }
        return classes;
    }

    public static Optional<HandTree> parse(Map<String, JsonObject> files, ValidationReport report) {
        return parseLenient(files, report).filter(tree -> !report.hasErrors());
    }

    public static Optional<HandTree> parseLenient(Map<String, JsonObject> files, ValidationReport report) {
        if (files == null || !files.containsKey(TREE_FILE)) {
            return Optional.empty();
        }
        JsonObject treeObject = files.get(TREE_FILE);
        if (treeObject == null) {
            report.error(TREE_FILE, "", "missing object");
            return Optional.empty();
        }

        JsonFields treeFields = new JsonFields(treeObject, TREE_FILE, "", report);
        Optional<Integer> version = requireInt(treeFields, "version");
        if (version.isPresent() && version.get() != HandTree.VERSION) {
            treeFields.error("version", "unsupported version " + version.get() + " (supported: " + HandTree.VERSION + ")");
        }

        List<HandTree.HandClass> classes = parseClasses(treeFields);
        Set<String> declaredClasses = new HashSet<>();
        for (HandTree.HandClass handClass : classes) {
            declaredClasses.add(handClass.id());
        }

        Optional<String> startView = optionalString(treeFields, "start_view", GraphParser.MAX_TEXT);
        List<HandTree.HandImage> images = parseImages(treeFields);

        List<String> classFiles = orderedClassFiles(files, classes);
        List<HandTree.HandNode> nodes = new ArrayList<>();
        List<HandTree.HandLink> links = new ArrayList<>();
        Set<String> seenNodeIds = new HashSet<>();

        for (String path : classFiles) {
            JsonObject classJson = files.get(path);
            if (classJson == null) {
                report.error(path, "", "missing object");
                continue;
            }
            JsonFields fileFields = new JsonFields(classJson, path, "", report);
            parseNodes(fileFields, declaredClasses, seenNodeIds, nodes);
            parseLinks(fileFields, links);
            fileFields.warnUnknown();
        }
        treeFields.warnUnknown();

        if (nodes.size() > GraphParser.MAX_NODES) {
            report.error(TREE_FILE, "nodes", "at most " + GraphParser.MAX_NODES + " nodes");
        }
        if (links.size() > GraphParser.MAX_CONNECTIONS) {
            report.error(TREE_FILE, "links", "at most " + GraphParser.MAX_CONNECTIONS + " links");
        }
        if (classes.size() > GraphCodec.MAX_CLASSES) {
            report.error(TREE_FILE, "classes", "at most " + GraphCodec.MAX_CLASSES + " classes");
        }
        if (images.size() > GraphCodec.MAX_IMAGES) {
            report.error(TREE_FILE, "images", "at most " + GraphCodec.MAX_IMAGES + " images");
        }
        if (nodes.stream().flatMap(node -> node.exclusiveWith().stream()).distinct().count() > GraphCodec.MAX_GROUPS) {
            report.error(TREE_FILE, "exclusive_with", "at most " + GraphCodec.MAX_GROUPS + " groups");
        }

        return Optional.of(new HandTree(version.orElse(HandTree.VERSION), classes, nodes, links, images, startView));
    }

    private static List<String> orderedClassFiles(Map<String, JsonObject> files, List<HandTree.HandClass> classes) {
        Set<String> visited = new HashSet<>();
        List<String> ordered = new ArrayList<>();
        for (HandTree.HandClass handClass : classes) {
            String path = classFile(handClass.id());
            if (files.containsKey(path) && visited.add(path)) {
                ordered.add(path);
            }
        }
        if (files.containsKey(NO_CLASS_FILE) && visited.add(NO_CLASS_FILE)) {
            ordered.add(NO_CLASS_FILE);
        }
        for (String path : new TreeSet<>(files.keySet())) {
            if (path.startsWith(CLASSES_DIR) && visited.add(path)) {
                ordered.add(path);
            }
        }
        return ordered;
    }

    private static List<HandTree.HandClass> parseClasses(JsonFields treeFields) {
        Optional<JsonArray> array = treeFields.array("classes");
        if (array.isEmpty()) {
            return List.of();
        }
        List<HandTree.HandClass> classes = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        Set<String> takenFiles = new HashSet<>(Set.of(NO_CLASS_FILE));
        JsonArray entries = array.get();
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).isJsonObject()) {
                treeFields.error("classes[" + i + "]", "must be an object");
                continue;
            }
            JsonFields entry = treeFields.child(entries.get(i).getAsJsonObject(), "classes[" + i + "].");
            String id = requireId(entry, "id", Ids.MAX_LENGTH);
            boolean usableId = id != null && seenIds.add(id);
            if (id != null && !usableId) {
                entry.error("id", "duplicate class '" + id + "'");
            }
            if (usableId && !takenFiles.add(classFile(id))) {
                entry.error("id", "class file '" + classFile(id) + "' already belongs to another class");
            }
            String name = requireString(entry, "name", GraphParser.MAX_TEXT);
            Optional<Integer> color = requireInt(entry, "color");
            String icon = requireId(entry, "icon", Ids.MAX_LENGTH);
            if (usableId) {
                classes.add(new HandTree.HandClass(id, Objects.requireNonNullElse(name, id), color.orElse(MAX_COLOR),
                        Objects.requireNonNullElse(icon, FALLBACK_ICON)));
            }
        }
        return classes;
    }

    private static List<HandTree.HandImage> parseImages(JsonFields treeFields) {
        if (!treeFields.has("images")) {
            return List.of();
        }
        Optional<JsonArray> array = treeFields.array("images");
        if (array.isEmpty()) {
            return List.of();
        }
        List<HandTree.HandImage> images = new ArrayList<>();
        JsonArray entries = array.get();
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).isJsonObject()) {
                treeFields.error("images[" + i + "]", "must be an object");
                continue;
            }
            JsonFields entry = treeFields.child(entries.get(i).getAsJsonObject(), "images[" + i + "].");
            String id = requireString(entry, "id", GraphParser.MAX_TEXT);
            String texture = optionalStringAllowEmpty(entry, "texture", "", GraphParser.MAX_TEXT);
            String text = optionalStringAllowEmpty(entry, "text", "", GraphParser.MAX_TEXT);
            Optional<Vec2> position = requirePosition(entry, "position");
            double width = requireDouble(entry, "width");
            if (Double.isFinite(width) && (width < 0.0 || width > GraphParser.MAX_COORDINATE)) {
                entry.error("width", "must be within 0.." + GraphParser.MAX_COORDINATE);
            }
            double height = requireDouble(entry, "height");
            if (Double.isFinite(height) && (height < 0.0 || height > GraphParser.MAX_COORDINATE)) {
                entry.error("height", "must be within 0.." + GraphParser.MAX_COORDINATE);
            }
            double rotation = requireDouble(entry, "rotation");
            String align = requireString(entry, "align", GraphParser.MAX_TEXT);
            boolean locked = optionalBoolean(entry, "locked", false);
            if (id != null) {
                images.add(new HandTree.HandImage(id, texture, text, position.orElse(ORIGIN), finiteOr(width, 0.0), finiteOr(height, 0.0),
                        finiteOr(rotation, 0.0), Objects.requireNonNullElse(align, FALLBACK_ALIGN), locked));
            }
        }
        return images;
    }

    private static void parseNodes(JsonFields fileFields, Set<String> declaredClasses, Set<String> seenIds,
                                   List<HandTree.HandNode> out) {
        if (!fileFields.has("nodes")) {
            return;
        }
        Optional<JsonArray> array = fileFields.array("nodes");
        if (array.isEmpty()) {
            return;
        }
        JsonArray entries = array.get();
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).isJsonObject()) {
                fileFields.error("nodes[" + i + "]", "must be an object");
                continue;
            }
            JsonFields entry = fileFields.child(entries.get(i).getAsJsonObject(), "nodes[" + i + "].");
            parseNode(entry, declaredClasses, seenIds).ifPresent(out::add);
        }
    }

    private static Optional<HandTree.HandNode> parseNode(JsonFields entry, Set<String> declaredClasses, Set<String> seenIds) {
        String id = requireId(entry, "id", GraphParser.MAX_NODE_ID);
        boolean usableId = id != null && seenIds.add(id);
        if (id != null && !usableId) {
            entry.error("id", "duplicate node id '" + id + "'");
        }

        String kind = requireString(entry, "kind", GraphParser.MAX_TEXT);
        NodeType nodeType = null;
        if (kind != null) {
            if (!KINDS.contains(kind)) {
                entry.error("kind", "use one of " + new TreeSet<>(KINDS));
            } else {
                nodeType = NodeType.parse(kind);
            }
        }

        Optional<String> classId = optionalId(entry, "class", Ids.MAX_LENGTH);
        if (classId.isPresent() && !declaredClasses.contains(classId.get())) {
            entry.error("class", "unknown class '" + classId.get() + "'");
        }

        Optional<Vec2> position = requirePosition(entry, "position");
        String name = requireString(entry, "name", GraphParser.MAX_TEXT);
        String text = optionalStringAllowEmpty(entry, "text", "", GraphParser.MAX_TEXT);
        String icon = requireId(entry, "icon", Ids.MAX_LENGTH);
        int defaultCost = nodeType != null ? nodeType.defaultCost() : 0;
        int cost = optionalIntWithin(entry, "cost", defaultCost, 0, GraphParser.MAX_COST);
        int maxRank = optionalIntWithin(entry, "max_rank", SkillNodeDefinition.SINGLE_RANK,
                SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.MAX_RANK);
        JsonArray effects = optionalArray(entry, "effects");

        double size = optionalDouble(entry, "size", 1.0);
        if (Double.isFinite(size) && !isNodeSize(size)) {
            entry.error("size", "must be within " + MIN_NODE_SIZE + ".." + MAX_NODE_SIZE);
        }

        Optional<String> shape = optionalString(entry, "shape", GraphParser.MAX_TEXT);
        if (shape.isPresent() && !isShape(shape.get())) {
            entry.error("shape", "use one of " + SHAPES);
        }
        Optional<Integer> color = entry.has("color") ? requireInt(entry, "color") : Optional.empty();
        if (color.isPresent() && !isColor(color.get())) {
            entry.error("color", "must be an RGB color from 0 to " + MAX_COLOR);
        }
        Optional<String> exclusiveWith = optionalString(entry, "exclusive_with", GraphParser.MAX_TEXT);
        Optional<String> hiddenUntil = optionalId(entry, "hidden_until", Ids.MAX_LENGTH);
        boolean toggleable = optionalBoolean(entry, "toggleable", false);

        double neighbourMultiplier = optionalDouble(entry, "neighbour_multiplier", NodeTraits.NO_MULTIPLIER);
        if (Double.isFinite(neighbourMultiplier) && !isNeighbourMultiplier(neighbourMultiplier)) {
            entry.error("neighbour_multiplier", "must be within 1.." + TraitsParser.MAX_NEIGHBOUR_MULTIPLIER);
        }

        JsonObject requires = optionalObject(entry, "requires");
        Optional<String> mirrorOf = optionalId(entry, "mirror_of", Ids.MAX_LENGTH);

        if (!usableId) {
            return Optional.empty();
        }

        return Optional.of(new HandTree.HandNode(
                id,
                nodeType == null ? NodeType.MINOR.serializedName() : kind,
                classId.filter(declaredClasses::contains),
                position.orElse(ORIGIN),
                Objects.requireNonNullElse(name, id),
                text,
                Objects.requireNonNullElse(icon, FALLBACK_ICON),
                Math.clamp(cost, 0, GraphParser.MAX_COST),
                Math.clamp(maxRank, SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.MAX_RANK),
                effects,
                isNodeSize(size) ? size : 1.0,
                shape.filter(HandTreeJson::isShape),
                color.filter(HandTreeJson::isColor),
                exclusiveWith,
                hiddenUntil,
                toggleable,
                isNeighbourMultiplier(neighbourMultiplier) ? neighbourMultiplier : NodeTraits.NO_MULTIPLIER,
                requires,
                mirrorOf
        ));
    }

    private static boolean isColor(int color) {
        return color >= 0 && color <= MAX_COLOR;
    }

    private static boolean isNodeSize(double size) {
        return size >= MIN_NODE_SIZE && size <= MAX_NODE_SIZE;
    }

    private static boolean isNeighbourMultiplier(double multiplier) {
        return multiplier >= NodeTraits.NO_MULTIPLIER && multiplier <= TraitsParser.MAX_NEIGHBOUR_MULTIPLIER;
    }

    private static double finiteOr(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static void parseLinks(JsonFields fileFields, List<HandTree.HandLink> out) {
        if (!fileFields.has("links")) {
            return;
        }
        Optional<JsonArray> array = fileFields.array("links");
        if (array.isEmpty()) {
            return;
        }
        JsonArray entries = array.get();
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).isJsonObject()) {
                fileFields.error("links[" + i + "]", "must be an object");
                continue;
            }
            JsonFields entry = fileFields.child(entries.get(i).getAsJsonObject(), "links[" + i + "].");
            parseLink(entry).ifPresent(out::add);
        }
    }

    private static Optional<HandTree.HandLink> parseLink(JsonFields entry) {
        String a = requireId(entry, "a", GraphParser.MAX_NODE_ID);
        String b = requireId(entry, "b", GraphParser.MAX_NODE_ID);
        if (a != null && a.equals(b)) {
            entry.error("b", "a link needs two different nodes");
            return Optional.empty();
        }
        String style = entry.has("style") ? requireString(entry, "style", GraphParser.MAX_TEXT) : DEFAULT_LINK_STYLE;
        if (style != null && !LINK_STYLES.contains(style)) {
            entry.error("style", "use one of " + new TreeSet<>(LINK_STYLES));
            return Optional.empty();
        }
        List<Vec2> curve = parseCurve(entry);
        boolean hidden = optionalBoolean(entry, "hidden", false);
        if (a == null || b == null || style == null || curve == null) {
            return Optional.empty();
        }
        return Optional.of(new HandTree.HandLink(a, b, style, curve, hidden));
    }

    private static List<Vec2> parseCurve(JsonFields entry) {
        if (!entry.has("curve")) {
            return List.of();
        }
        Optional<JsonArray> array = entry.array("curve");
        if (array.isEmpty()) {
            return null;
        }
        JsonArray points = array.get();
        if (points.size() > GraphParser.MAX_POINTS) {
            entry.error("curve", "at most " + GraphParser.MAX_POINTS + " points");
            return null;
        }
        List<Vec2> curve = new ArrayList<>();
        boolean valid = true;
        for (int i = 0; i < points.size(); i++) {
            Optional<Vec2> point = position(entry, "curve[" + i + "]", points.get(i));
            if (point.isPresent()) {
                curve.add(point.get());
            } else {
                valid = false;
            }
        }
        return valid ? curve : null;
    }

    private static JsonObject serializeTree(HandTree tree) {
        JsonObject root = new JsonObject();
        root.addProperty("version", tree.version());
        JsonArray classes = new JsonArray();
        for (HandTree.HandClass handClass : tree.classes()) {
            classes.add(serializeClass(handClass));
        }
        root.add("classes", classes);
        tree.startView().ifPresent(startView -> root.addProperty("start_view", startView));
        if (!tree.images().isEmpty()) {
            JsonArray images = new JsonArray();
            for (HandTree.HandImage image : tree.images()) {
                images.add(serializeImage(image));
            }
            root.add("images", images);
        }
        return root;
    }

    static JsonObject serializeClass(HandTree.HandClass handClass) {
        JsonObject entry = new JsonObject();
        entry.addProperty("id", handClass.id());
        entry.addProperty("name", handClass.name());
        entry.addProperty("color", handClass.color());
        entry.addProperty("icon", handClass.icon());
        return entry;
    }

    static JsonObject serializeImage(HandTree.HandImage image) {
        JsonObject entry = new JsonObject();
        entry.addProperty("id", image.id());
        entry.addProperty("texture", image.texture());
        entry.addProperty("text", image.text());
        entry.add("position", serializeVec2(image.position()));
        entry.addProperty("width", image.width());
        entry.addProperty("height", image.height());
        entry.addProperty("rotation", image.rotation());
        entry.addProperty("align", image.align());
        if (image.locked()) {
            entry.addProperty("locked", true);
        }
        return entry;
    }

    static JsonObject emptyClassFile() {
        JsonObject object = new JsonObject();
        object.add("nodes", new JsonArray());
        object.add("links", new JsonArray());
        return object;
    }

    static JsonObject serializeNode(HandTree.HandNode node) {
        JsonObject entry = new JsonObject();
        entry.addProperty("id", node.id());
        entry.addProperty("kind", node.kind());
        node.classId().ifPresent(classId -> entry.addProperty("class", classId));
        entry.add("position", serializeVec2(node.position()));
        entry.addProperty("name", node.name());
        if (!node.text().isEmpty()) {
            entry.addProperty("text", node.text());
        }
        entry.addProperty("icon", node.icon());
        int defaultCost = KINDS.contains(node.kind()) ? NodeType.parse(node.kind()).defaultCost() : 0;
        if (node.cost() != defaultCost) {
            entry.addProperty("cost", node.cost());
        }
        if (node.maxRank() != SkillNodeDefinition.SINGLE_RANK) {
            entry.addProperty("max_rank", node.maxRank());
        }
        if (!node.effects().isEmpty()) {
            entry.add("effects", node.effects().deepCopy());
        }
        if (node.size() != 1.0) {
            entry.addProperty("size", node.size());
        }
        node.shape().ifPresent(shape -> entry.addProperty("shape", shape));
        node.color().ifPresent(color -> entry.addProperty("color", color));
        node.exclusiveWith().ifPresent(exclusiveWith -> entry.addProperty("exclusive_with", exclusiveWith));
        node.hiddenUntil().ifPresent(hiddenUntil -> entry.addProperty("hidden_until", hiddenUntil));
        if (node.toggleable()) {
            entry.addProperty("toggleable", true);
        }
        if (node.neighbourMultiplier() != NodeTraits.NO_MULTIPLIER) {
            entry.addProperty("neighbour_multiplier", node.neighbourMultiplier());
        }
        if (!node.requires().isEmpty()) {
            entry.add("requires", node.requires().deepCopy());
        }
        node.mirrorOf().ifPresent(mirrorOf -> entry.addProperty("mirror_of", mirrorOf));
        return entry;
    }

    static JsonObject serializeLink(HandTree.HandLink link) {
        JsonObject entry = new JsonObject();
        entry.addProperty("a", link.a());
        entry.addProperty("b", link.b());
        if (!DEFAULT_LINK_STYLE.equals(link.style())) {
            entry.addProperty("style", link.style());
        }
        if (!link.curve().isEmpty()) {
            JsonArray curve = new JsonArray();
            for (Vec2 point : link.curve()) {
                curve.add(serializeVec2(point));
            }
            entry.add("curve", curve);
        }
        if (link.hidden()) {
            entry.addProperty("hidden", true);
        }
        return entry;
    }

    public static JsonArray serializeVec2(Vec2 point) {
        JsonArray pair = new JsonArray();
        pair.add(point.x());
        pair.add(point.y());
        return pair;
    }

    private static String requireString(JsonFields fields, String key, int maxLength) {
        if (!fields.has(key)) {
            fields.error(key, "missing string");
            return null;
        }
        JsonElement element = fields.json().get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            fields.error(key, "missing string");
            return null;
        }
        String value = element.getAsString();
        if (value.isEmpty() || value.length() > maxLength) {
            fields.error(key, "length must be 1.." + maxLength);
            return null;
        }
        return value;
    }

    private static Optional<String> optionalString(JsonFields fields, String key, int maxLength) {
        if (!fields.has(key)) {
            return Optional.empty();
        }
        return Optional.ofNullable(requireString(fields, key, maxLength));
    }

    private static String optionalStringAllowEmpty(JsonFields fields, String key, String fallback, int maxLength) {
        if (!fields.has(key)) {
            return fallback;
        }
        JsonElement element = fields.json().get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            fields.error(key, "must be a string");
            return fallback;
        }
        String value = element.getAsString();
        if (value.length() > maxLength) {
            fields.error(key, "length must be at most " + maxLength);
            return fallback;
        }
        return value;
    }

    private static String requireId(JsonFields fields, String key, int maxLength) {
        String value = requireString(fields, key, maxLength);
        if (value != null && !Ids.isValid(value)) {
            fields.error(key, "invalid namespaced id '" + value + "'");
            return null;
        }
        return value;
    }

    private static Optional<String> optionalId(JsonFields fields, String key, int maxLength) {
        if (!fields.has(key)) {
            return Optional.empty();
        }
        return Optional.ofNullable(requireId(fields, key, maxLength));
    }

    private static Optional<Integer> requireInt(JsonFields fields, String key) {
        if (!fields.has(key)) {
            fields.error(key, "missing integer");
            return Optional.empty();
        }
        JsonElement element = fields.json().get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            fields.error(key, "must be an integer");
            return Optional.empty();
        }
        try {
            BigDecimal decimal = element.getAsBigDecimal();
            return Optional.of(decimal.intValueExact());
        } catch (NumberFormatException | ArithmeticException invalid) {
            fields.error(key, "must be an integer");
            return Optional.empty();
        }
    }

    private static int optionalIntWithin(JsonFields fields, String key, int fallback, int min, int max) {
        if (!fields.has(key)) {
            return fallback;
        }
        Optional<Integer> value = requireInt(fields, key);
        if (value.isEmpty()) {
            return fallback;
        }
        if (value.get() < min || value.get() > max) {
            fields.error(key, "must be within " + min + ".." + max);
        }
        return value.get();
    }

    private static double requireDouble(JsonFields fields, String key) {
        if (!fields.has(key)) {
            fields.error(key, "missing number");
            return Double.NaN;
        }
        JsonElement element = fields.json().get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            fields.error(key, "missing number");
            return Double.NaN;
        }
        try {
            double value = element.getAsDouble();
            if (!Double.isFinite(value)) {
                fields.error(key, "must be finite");
                return Double.NaN;
            }
            return value;
        } catch (NumberFormatException invalid) {
            fields.error(key, "invalid number");
            return Double.NaN;
        }
    }

    private static double optionalDouble(JsonFields fields, String key, double fallback) {
        if (!fields.has(key)) {
            return fallback;
        }
        return requireDouble(fields, key);
    }

    private static boolean optionalBoolean(JsonFields fields, String key, boolean fallback) {
        if (!fields.has(key)) {
            return fallback;
        }
        JsonElement element = fields.json().get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
            fields.error(key, "must be a boolean");
            return fallback;
        }
        return element.getAsBoolean();
    }

    private static JsonArray optionalArray(JsonFields fields, String key) {
        if (!fields.has(key)) {
            return new JsonArray();
        }
        return fields.array(key).map(JsonArray::deepCopy).orElseGet(JsonArray::new);
    }

    private static JsonObject optionalObject(JsonFields fields, String key) {
        if (!fields.has(key)) {
            return new JsonObject();
        }
        JsonElement element = fields.json().get(key);
        if (element == null || !element.isJsonObject()) {
            fields.error(key, "missing object");
            return new JsonObject();
        }
        return element.getAsJsonObject().deepCopy();
    }

    private static Optional<Vec2> requirePosition(JsonFields fields, String key) {
        if (!fields.has(key)) {
            fields.error(key, "missing [x, y]");
            return Optional.empty();
        }
        return position(fields, key, fields.json().get(key));
    }

    private static Optional<Vec2> position(JsonFields owner, String key, JsonElement value) {
        if (value == null || !value.isJsonArray()) {
            owner.error(key, "must be [x, y]");
            return Optional.empty();
        }
        JsonArray array = value.getAsJsonArray();
        if (array.size() != 2 || !isNumber(array.get(0)) || !isNumber(array.get(1))) {
            owner.error(key, "must be [x, y]");
            return Optional.empty();
        }
        try {
            Vec2 position = new Vec2(array.get(0).getAsDouble(), array.get(1).getAsDouble());
            if (!position.isFinite() || Math.abs(position.x()) > GraphParser.MAX_COORDINATE
                    || Math.abs(position.y()) > GraphParser.MAX_COORDINATE) {
                owner.error(key, "must be finite and within +/-" + GraphParser.MAX_COORDINATE);
                return Optional.empty();
            }
            return Optional.of(position);
        } catch (NumberFormatException invalid) {
            owner.error(key, "must be [x, y]");
            return Optional.empty();
        }
    }

    private static boolean isNumber(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
    }
}
