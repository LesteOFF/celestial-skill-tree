package dev.lesteoff.celestialskilltree.generation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

public final class LayoutParser {
    public static final String SOURCE = "skill_layout/celestialskilltree:main";
    public static final String PINS = "pins";
    public static final String ADDED_LINKS = "added_links";
    public static final String REMOVED_LINKS = "removed_links";
    public static final String LOOSE_NODES = "loose_nodes";
    public static final Map<String, NodeType> LOOSE_KINDS = Map.of("minor", NodeType.MINOR, "notable", NodeType.NOTABLE,
            "major", NodeType.MAJOR, "keystone", NodeType.KEYSTONE);
    private static final Set<String> LINK_STYLES = Set.of("path", SkillConnection.RING_STYLE);

    private final EffectParser effects;
    private final String treeId;
    private final ValidationReport report;

    private LayoutParser(KnownIds known, String treeId, ValidationReport report) {
        this.effects = new EffectParser(known);
        this.treeId = treeId;
        this.report = report;
    }

    public static LayoutOverrides parse(JsonObject layout, KnownIds known, String treeId, ValidationReport report) {
        LayoutParser parser = new LayoutParser(known, treeId, report);
        JsonFields fields = new JsonFields(layout, SOURCE, "", report);
        return new LayoutOverrides(parser.pins(fields), parser.list(fields, ADDED_LINKS, GraphParser.MAX_CONNECTIONS, parser::link),
                parser.list(fields, REMOVED_LINKS, GraphParser.MAX_CONNECTIONS, parser::pair),
                parser.list(fields, LOOSE_NODES, GraphParser.MAX_NODES, parser::looseNode));
    }

    private Map<String, Vec2> pins(JsonFields layout) {
        Map<String, Vec2> pins = new LinkedHashMap<>();
        if (!layout.has(PINS)) {
            return pins;
        }
        Optional<JsonFields> object = layout.object(PINS);
        object.ifPresent(found -> found.json().entrySet().forEach(entry -> {
            if (!Ids.isValid(entry.getKey())) {
                found.error(entry.getKey(), "invalid node id");
                return;
            }
            position(found, entry.getKey(), entry.getValue()).ifPresent(position -> pins.put(entry.getKey(), position));
        }));
        if (pins.size() > GraphParser.MAX_NODES) {
            layout.error(PINS, "at most " + GraphParser.MAX_NODES + " pins");
        }
        return pins;
    }

    private <T> List<T> list(JsonFields layout, String key, int max, Function<JsonFields, Optional<T>> reader) {
        List<T> entries = new ArrayList<>();
        if (!layout.has(key)) {
            return entries;
        }
        JsonArray array = layout.array(key).orElseGet(JsonArray::new);
        if (array.size() > max) {
            layout.error(key, "at most " + max + " entries");
            return entries;
        }
        for (int index = 0; index < array.size(); index++) {
            String prefix = key + "[" + index + "].";
            if (!array.get(index).isJsonObject()) {
                layout.error(key + "[" + index + "]", "must be an object");
                continue;
            }
            JsonFields entry = layout.child(array.get(index).getAsJsonObject(), prefix);
            try {
                reader.apply(entry).ifPresent(entries::add);
            } catch (RuntimeException unreadable) {
                entry.error("", "unreadable: " + unreadable.getMessage());
            }
        }
        return entries;
    }

    private Optional<LayoutOverrides.Link> link(JsonFields entry) {
        String style = entry.has("style") ? entry.text("style") : "path";
        if (style != null && !LINK_STYLES.contains(style)) {
            entry.error("style", "use one of " + new TreeSet<>(LINK_STYLES));
            return Optional.empty();
        }
        return pair(entry).map(pair -> new LayoutOverrides.Link(pair.a(), pair.b(), style));
    }

    private Optional<LayoutOverrides.Pair> pair(JsonFields entry) {
        String a = entry.id("a");
        String b = entry.id("b");
        if (a == null || b == null) {
            return Optional.empty();
        }
        if (a.equals(b)) {
            entry.error("b", "a link needs two different nodes");
            return Optional.empty();
        }
        return Optional.of(new LayoutOverrides.Pair(a, b));
    }

    private Optional<SkillNodeDefinition> looseNode(JsonFields entry) {
        int problemsBefore = report.entryProblems();
        String id = entry.id("id");
        if (id != null && id.length() > GraphParser.MAX_NODE_ID) {
            entry.error("id", "at most " + GraphParser.MAX_NODE_ID + " characters");
        }
        String sector = entry.id("sector");
        String kind = entry.text("kind");
        NodeType type = kind == null ? null : LOOSE_KINDS.get(kind);
        if (kind != null && type == null) {
            entry.error("kind", "use one of " + new TreeSet<>(LOOSE_KINDS.keySet()));
        }
        Optional<Vec2> position = entry.has("position") ? position(entry, "position", entry.json().get("position")) : Optional.empty();
        if (!entry.has("position")) {
            entry.error("position", "missing [x, y]");
        }
        String name = entry.text("name");
        String icon = entry.id("icon");
        List<SkillEffect> parsed = effects.parseAll(entry);
        int maxRank = entry.integerWithin("max_rank", SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.MAX_RANK);
        int cost = type == null ? 0 : entry.integerWithin("cost", type.defaultCost(), 0, GraphParser.MAX_COST);
        String text = entry.has("text") ? entry.text("text") : "";
        if (report.entryProblems() != problemsBefore || position.isEmpty()) {
            return Optional.empty();
        }
        Set<String> tags = new TreeSet<>(List.of(type.serializedName(), Ids.path(sector)));
        return Optional.of(new SkillNodeDefinition(id, treeId, sector, type, position.get(), name, text, icon, TreeAssembler.FRAMES.get(type),
                cost, maxRank, Requirements.NONE, parsed, tags, sector, Optional.empty(), NodeTraits.NONE));
    }

    private static Optional<Vec2> position(JsonFields owner, String key, JsonElement value) {
        boolean pair = value.isJsonArray() && value.getAsJsonArray().size() == 2
                && value.getAsJsonArray().get(0).isJsonPrimitive() && value.getAsJsonArray().get(0).getAsJsonPrimitive().isNumber()
                && value.getAsJsonArray().get(1).isJsonPrimitive() && value.getAsJsonArray().get(1).getAsJsonPrimitive().isNumber();
        if (!pair) {
            owner.error(key, "must be [x, y]");
            return Optional.empty();
        }
        Vec2 position = new Vec2(value.getAsJsonArray().get(0).getAsDouble(), value.getAsJsonArray().get(1).getAsDouble());
        if (!position.isFinite() || Math.abs(position.x()) > GraphParser.MAX_COORDINATE || Math.abs(position.y()) > GraphParser.MAX_COORDINATE) {
            owner.error(key, "must be finite and within +/-" + GraphParser.MAX_COORDINATE);
            return Optional.empty();
        }
        return Optional.of(position);
    }
}
