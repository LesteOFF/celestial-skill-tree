package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeTraits;

public record LegendaryDefinition(String id, String classId, int weight, int cost, SkillTemplate skill, NodeTraits traits,
                                  String frame) {
    public static final int DEFAULT_COST = 5;
}
