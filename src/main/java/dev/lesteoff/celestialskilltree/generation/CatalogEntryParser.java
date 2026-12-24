package dev.lesteoff.celestialskilltree.generation;

import com.google.gson.JsonArray;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ModRequirement;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TraitsParser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public final class CatalogEntryParser {
    static final String HUB_SUFFIX = "/hub";
    static final String PORTAL_SUFFIX = "/portal";
    static final String TRUNK_INFIX = "/trunk_";
    static final String MINOR_INFIX = "_";
    static final String LEGENDARY_PREFIX = "legendary/";
    private static final int LARGEST_INDEX_DIGITS = 3;
    private static final int MAX_CLASS_ID = GraphParser.MAX_NODE_ID - TRUNK_INFIX.length() - LARGEST_INDEX_DIGITS;
    private static final int MAX_THEME_ID = GraphParser.MAX_NODE_ID - MINOR_INFIX.length() - LARGEST_INDEX_DIGITS;
    private static final int MAX_LEGENDARY_ID = GraphParser.MAX_NODE_ID - LEGENDARY_PREFIX.length();
    private static final int MAX_NOTABLES = 32;
    public static final int MAX_PRIORITY = 1_000;
    private static final int DEFAULT_WEIGHT = 10;
    public static final int MAX_WEIGHT = 1_000;
    private static final Pattern LOCAL_ID = Pattern.compile("[a-z0-9_]+");
    private static final String GATE_NAME = "skill.celestialskilltree.gate.name";
    private static final String GATE_ICON = "celestialskilltree:textures/skill_icons/black_hole.png";
    private static final Map<String, NodeType> KINDS = Map.of("notable", NodeType.NOTABLE, "major", NodeType.MAJOR);

    private final EffectParser effects;

    CatalogEntryParser(KnownIds known) {
        this.effects = new EffectParser(known);
    }

    ClassDefinition classDefinition(String id, JsonFields file) {
        requireIdWithin(file, id, MAX_CLASS_ID);
        String name = file.text("name");
        String icon = file.id("icon");
        int priority = file.integerWithin("priority", 0, -MAX_PRIORITY, MAX_PRIORITY);
        Optional<Integer> skills = file.has("nodes") ? Optional.of(
                file.integerWithin("nodes", 0, TreeRules.MIN_NODES_PER_CLASS, TreeRules.MAX_NODES_PER_CLASS)) : Optional.empty();
        SkillTemplate hub = nested(file, "hub", name, icon);
        SkillTemplate trunk = nested(file, "trunk", null, icon);
        Optional<SkillTemplate> gate = file.has("gate") ? Optional.ofNullable(nested(file, "gate", GATE_NAME, GATE_ICON)) : Optional.empty();
        return new ClassDefinition(id, priority, file.optionalId("fallback_class"), skills, hub, trunk, gate);
    }

    ThemeDefinition theme(String id, JsonFields file) {
        requireIdWithin(file, id, MAX_THEME_ID);
        String classId = file.id("class");
        String name = file.text("name");
        String icon = file.id("icon");
        SkillTemplate minor = nested(file, "minor", name, icon);
        return new ThemeDefinition(id, classId, weight(file), minor, notables(file, id, icon));
    }

    KeystoneDefinition keystone(String id, JsonFields file, Map<String, ClassDefinition> classes) {
        requireIdWithin(file, id, GraphParser.MAX_NODE_ID);
        String classId = file.id("class");
        if (!file.has("text")) {
            file.error("text", "a keystone must describe itself in plain words");
        }
        String classIcon = Optional.ofNullable(classes.get(classId)).map(found -> found.hub().icon()).orElse(null);
        SkillTemplate skill = skill(file, file.text("name"), classIcon);
        return new KeystoneDefinition(id, classId, weight(file), skill, TraitsParser.parse(file), file.optionalId("exclusive_with"));
    }

    LegendaryDefinition legendary(String id, JsonFields file, Map<String, ClassDefinition> classes) {
        requireIdWithin(file, id, MAX_LEGENDARY_ID);
        String classId = file.id("class");
        if (!file.has("text")) {
            file.error("text", "a legendary must describe itself in plain words");
        }
        String classIcon = Optional.ofNullable(classes.get(classId)).map(found -> found.hub().icon()).orElse(null);
        SkillTemplate skill = skill(file, file.text("name"), classIcon);
        int cost = file.integerWithin("cost", LegendaryDefinition.DEFAULT_COST, 0, GraphParser.MAX_COST);
        return new LegendaryDefinition(id, classId, weight(file), cost, skill, TraitsParser.parse(file), legendaryFrame(file));
    }

    private static String legendaryFrame(JsonFields file) {
        String frame = file.rawText("frame", TreeAssembler.FRAMES.get(NodeType.LEGENDARY));
        if (!LOCAL_ID.matcher(frame).matches()) {
            file.error("frame", "a frame name uses only lowercase letters, digits and _");
        }
        return frame;
    }

    private List<NotableDefinition> notables(JsonFields theme, String themeId, String themeIcon) {
        if (!theme.has("notables")) {
            return List.of();
        }
        JsonArray array = theme.array("notables").orElseGet(JsonArray::new);
        if (array.size() > MAX_NOTABLES) {
            theme.error("notables", "at most " + MAX_NOTABLES + " notables");
        }
        List<NotableDefinition> notables = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            if (!array.get(i).isJsonObject()) {
                theme.error("notables[" + i + "]", "must be an object");
                continue;
            }
            JsonFields notable = ModRequirement.allowedIn(theme.child(array.get(i).getAsJsonObject(), "notables[" + i + "]."));
            String notableId = notableId(notable, themeId, seen);
            SkillTemplate skill = skill(notable, notable.text("name"), themeIcon);
            warnWhenHardToRead(notable, skill);
            int maxRank = notable.integerWithin("max_rank", SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.SINGLE_RANK,
                    SkillNodeDefinition.MAX_RANK);
            NodeTraits traits = TraitsParser.blackHoleOnly(notable);
            int tier = notable.integerWithin("tier", NotableDefinition.DEFAULT_TIER, 1, NotableDefinition.MAX_TIER);
            notables.add(new NotableDefinition(notableId, skill, maxRank, traits, kind(notable, skill, traits), tier));
        }
        return List.copyOf(notables);
    }

    private static String notableId(JsonFields notable, String themeId, Set<String> seen) {
        String id = notable.text("id");
        if (id == null) {
            return null;
        }
        if (!LOCAL_ID.matcher(id).matches()) {
            notable.error("id", "use only lowercase letters, digits and underscores, got '" + id + "'");
        } else if (!seen.add(id)) {
            notable.error("id", "duplicate notable '" + id + "' in this theme");
        } else if (notableNodeId(themeId, id).length() > GraphParser.MAX_NODE_ID) {
            notable.error("id", "the theme's folder plus the notable id must fit in " + GraphParser.MAX_NODE_ID + " characters");
        }
        return id;
    }

    private static NodeType kind(JsonFields notable, SkillTemplate skill, NodeTraits traits) {
        Optional<String> written = notable.optionalText("kind");
        if (written.isPresent() && !KINDS.containsKey(written.get())) {
            notable.error("kind", "use 'notable' or 'major', got '" + written.get() + "'");
        }
        if (written.map(KINDS::get).filter(NodeType.MAJOR::equals).isPresent() && traits.amplifiesNeighbours()) {
            notable.error("kind", "a black hole cannot be a major");
        }
        return written.map(KINDS::get).orElseGet(() -> detectedKind(skill, traits));
    }

    static NodeType detectedKind(SkillTemplate skill, NodeTraits traits) {
        boolean onlyAttributes = skill != null && !skill.effects().isEmpty()
                && skill.effects().stream().allMatch(effect -> effect instanceof SkillEffect.Attribute);
        return onlyAttributes && !traits.amplifiesNeighbours() && !traits.standsAlone() && !traits.toggleable()
                ? NodeType.MAJOR : NodeType.NOTABLE;
    }

    static String notableNodeId(String themeId, String notableId) {
        int folderEnd = Math.max(themeId.lastIndexOf('/'), themeId.indexOf(':'));
        return themeId.substring(0, folderEnd + 1) + notableId;
    }

    private SkillTemplate nested(JsonFields owner, String key, String inheritedName, String inheritedIcon) {
        Optional<JsonFields> fields = owner.object(key);
        if (fields.isEmpty()) {
            return null;
        }
        String name = inheritedName == null || fields.get().has("name") ? fields.get().text("name") : inheritedName;
        SkillTemplate skill = skill(fields.get(), name, inheritedIcon);
        warnWhenHardToRead(fields.get(), skill);
        return skill;
    }

    private SkillTemplate skill(JsonFields fields, String name, String inheritedIcon) {
        String icon = fields.has("icon") || inheritedIcon == null ? fields.id("icon") : inheritedIcon;
        boolean declaredEmpty = fields.has("effects") && fields.json().get("effects").isJsonArray()
                && fields.json().getAsJsonArray("effects").isEmpty();
        if (declaredEmpty) {
            fields.error("effects", "needs at least one effect");
        }
        List<SkillEffect> parsed = effects.parseAll(fields);
        return new SkillTemplate(name, icon, parsed, fields.optionalText("text"));
    }

    private static void warnWhenHardToRead(JsonFields fields, SkillTemplate skill) {
        if (skill.isHardToRead() && skill.text().isEmpty()) {
            fields.warn("text", "combines a trigger with other effects, or has three or more effects, but has no plain-language text");
        }
    }

    private static int weight(JsonFields file) {
        return file.integerWithin("weight", DEFAULT_WEIGHT, 1, MAX_WEIGHT);
    }

    private static void requireIdWithin(JsonFields file, String id, int maxLength) {
        if (id.length() > maxLength) {
            file.error("id", "the id from the file path may have at most " + maxLength + " characters: '" + id + "'");
        }
    }
}
