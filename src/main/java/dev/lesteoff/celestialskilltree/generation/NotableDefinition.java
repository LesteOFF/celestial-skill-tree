package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;

public record NotableDefinition(String id, SkillTemplate skill, int maxRank, NodeTraits traits, NodeType kind, int tier) {
    public static final int DEFAULT_TIER = 2;
    public static final int MAX_TIER = 3;
}
