package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.editor.EffectSchema.Field;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.generation.CatalogEntryParser;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.generation.NotableDefinition;
import dev.lesteoff.celestialskilltree.generation.TreeRules;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.ModRequirement;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TraitsParser;

import java.util.List;

import static dev.lesteoff.celestialskilltree.editor.EffectSchema.choice;
import static dev.lesteoff.celestialskilltree.editor.EffectSchema.integer;
import static dev.lesteoff.celestialskilltree.editor.EffectSchema.number;
import static dev.lesteoff.celestialskilltree.editor.EffectSchema.of;

public enum EntrySchema {
    CLASS(false, of("name", Kind.TEXT), of("icon", Kind.ICON),
            integer("priority", -CatalogEntryParser.MAX_PRIORITY, CatalogEntryParser.MAX_PRIORITY).asOptional(),
            integer("nodes", TreeRules.MIN_NODES_PER_CLASS, TreeRules.MAX_NODES_PER_CLASS).asOptional(),
            of("fallback_class", Kind.CLASS).asOptional(), mod(ModRequirement.FIELD), mod(ModRequirement.UNLESS_FIELD)),
    HUB(true, of("name", Kind.TEXT).asOptional(), of("icon", Kind.ICON).asOptional(), of("text", Kind.TEXT).asOptional()),
    TRUNK(true, of("name", Kind.TEXT), of("icon", Kind.ICON).asOptional(), of("text", Kind.TEXT).asOptional()),
    GATE(true, of("name", Kind.TEXT).asOptional(), of("icon", Kind.ICON).asOptional(), of("text", Kind.TEXT).asOptional()),
    THEME(false, of("class", Kind.CLASS), of("name", Kind.TEXT), of("icon", Kind.ICON),
            integer("weight", 1, CatalogEntryParser.MAX_WEIGHT).asOptional(), mod(ModRequirement.FIELD), mod(ModRequirement.UNLESS_FIELD)),
    MINOR(true, of("name", Kind.TEXT).asOptional(), of("icon", Kind.ICON).asOptional(), of("text", Kind.TEXT).asOptional()),
    NOTABLE(true, of("id", Kind.READ_ONLY), of("name", Kind.TEXT), of("icon", Kind.ICON).asOptional(),
            choice("kind", List.of("notable", "major")).asOptional(), integer("tier", 1, NotableDefinition.MAX_TIER).asOptional(),
            maxRank(), multiplier(), of("text", Kind.TEXT).asOptional(), mod(ModRequirement.FIELD), mod(ModRequirement.UNLESS_FIELD)),
    KEYSTONE(true, of("class", Kind.CLASS), of("name", Kind.TEXT), of("icon", Kind.ICON).asOptional(), of("text", Kind.TEXT),
            integer("weight", 1, CatalogEntryParser.MAX_WEIGHT).asOptional(), of("exclusive_with", Kind.ID).asOptional(),
            of("toggleable", Kind.BOOLEAN).asOptional(), of("hidden_until", Kind.ID).asOptional(), multiplier(),
            mod(ModRequirement.FIELD), mod(ModRequirement.UNLESS_FIELD)),
    LOOSE(true, of("id", Kind.READ_ONLY), of("sector", Kind.CLASS), choice("kind", LayoutParser.LOOSE_KINDS.keySet()),
            of("name", Kind.TEXT), of("icon", Kind.ICON), integer("cost", 0, GraphParser.MAX_COST).asOptional(), maxRank(),
            of("text", Kind.TEXT).asOptional()),
    RULES(false, integer("nodes_per_class", TreeRules.MIN_NODES_PER_CLASS, TreeRules.MAX_NODES_PER_CLASS),
            integer("max_classes", 1, TreeRules.MAX_CLASSES), integer("min_themes_for_own_class", 1, TreeRules.MAX_THEMES_FOR_OWN_CLASS),
            integer("max_copies_per_skill", 1, TreeRules.MAX_COPIES_PER_SKILL), of("vary_by_seed", Kind.BOOLEAN),
            of("portals", Kind.BOOLEAN));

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

    private static Field mod(String name) {
        return of(name, Kind.MOD).asOptional();
    }

    private static Field maxRank() {
        return integer("max_rank", SkillNodeDefinition.SINGLE_RANK, SkillNodeDefinition.MAX_RANK).asOptional();
    }

    private static Field multiplier() {
        return number("neighbour_multiplier", 1, TraitsParser.MAX_NEIGHBOUR_MULTIPLIER).asOptional();
    }
}
