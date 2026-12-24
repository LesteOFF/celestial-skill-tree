package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.editor.EffectSchema.Field;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TraitsParser;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;

import java.util.List;

import static dev.lesteoff.celestialskilltree.editor.EffectSchema.choice;
import static dev.lesteoff.celestialskilltree.editor.EffectSchema.integer;
import static dev.lesteoff.celestialskilltree.editor.EffectSchema.number;
import static dev.lesteoff.celestialskilltree.editor.EffectSchema.of;

public enum EntrySchema {
    NODE(true,
            of("id", Kind.READ_ONLY),
            of("mirror_of", Kind.READ_ONLY).asOptional(),
            choice("kind", HandTreeJson.KINDS),
            of("class", Kind.CLASS).asOptional(),
            of("name", Kind.TEXT),
            of("text", Kind.TEXT).asOptional(),
            of("icon", Kind.ICON),
            integer("cost", 0, GraphParser.MAX_COST).asOptional(),
            integer("max_rank", SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.MAX_RANK).asOptional(),
            number("size", HandTreeJson.MIN_NODE_SIZE, HandTreeJson.MAX_NODE_SIZE).asOptional(),
            choice("shape", HandTreeJson.SHAPES).asOptional(),
            of("color", Kind.COLOR).asOptional(),
            of("exclusive_with", Kind.TEXT).asOptional(),
            of("hidden_until", Kind.ID).asOptional(),
            of("toggleable", Kind.BOOLEAN).asOptional(),
            number("neighbour_multiplier", NodeTraits.NO_MULTIPLIER, TraitsParser.MAX_NEIGHBOUR_MULTIPLIER).asOptional()),
    CLASS_ENTRY(false,
            of("id", Kind.READ_ONLY),
            of("name", Kind.TEXT),
            of("color", Kind.COLOR),
            of("icon", Kind.ICON)),
    IMAGE(false,
            of("id", Kind.READ_ONLY),
            of("texture", Kind.ICON).asOptional(),
            of("text", Kind.TEXT).asOptional(),
            number("width", 0, GraphParser.MAX_COORDINATE),
            number("height", 0, GraphParser.MAX_COORDINATE),
            number("rotation", -360, 360),
            choice("align", List.of("left", "center", "right")),
            of("locked", Kind.BOOLEAN).asOptional());

    private final boolean hasEffects;
    private final List<Field> fields;

    EntrySchema(boolean hasEffects, Field... fields) {
        this.hasEffects = hasEffects;
        this.fields = List.of(fields);
    }

    public boolean hasEffects() {
        return hasEffects;
    }

    public List<Field> fields() {
        return fields;
    }
}
