package dev.lesteoff.celestialskilltree.graph;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public record SkillNodeDefinition(
        String id,
        String tree,
        String sector,
        NodeType type,
        Vec2 position,
        String nameKey,
        String descriptionKey,
        String icon,
        String frame,
        int cost,
        int maxRank,
        Requirements requirements,
        List<SkillEffect> effects,
        Set<String> tags,
        String cluster,
        Optional<String> exclusiveGroup,
        NodeTraits traits,
        double size,
        Optional<Integer> color,
        Optional<String> mirrorOf) {
    public static final int SINGLE_RANK = 1;
    public static final int MAX_RANK = 5;

    public SkillNodeDefinition {
        color = color == null ? Optional.empty() : color;
        mirrorOf = mirrorOf == null ? Optional.empty() : mirrorOf;
    }

    public SkillNodeDefinition(
            String id,
            String tree,
            String sector,
            NodeType type,
            Vec2 position,
            String nameKey,
            String descriptionKey,
            String icon,
            String frame,
            int cost,
            int maxRank,
            Requirements requirements,
            List<SkillEffect> effects,
            Set<String> tags,
            String cluster,
            Optional<String> exclusiveGroup,
            NodeTraits traits) {
        this(id, tree, sector, type, position, nameKey, descriptionKey, icon, frame, cost, maxRank,
                requirements, effects, tags, cluster, exclusiveGroup, traits, 1.0, Optional.empty(), Optional.empty());
    }

    public boolean isRoot() {
        return type == NodeType.ROOT;
    }

    public boolean ranked() {
        return maxRank > SINGLE_RANK;
    }

    public SkillNodeDefinition withLook(String newIcon, String newFrame) {
        return new SkillNodeDefinition(id, tree, sector, type, position, nameKey, descriptionKey, newIcon, newFrame, cost, maxRank,
                requirements, effects, tags, cluster, exclusiveGroup, traits);
    }

    public SkillNodeDefinition withCost(int newCost) {
        return new SkillNodeDefinition(id, tree, sector, type, position, nameKey, descriptionKey, icon, frame, newCost, maxRank,
                requirements, effects, tags, cluster, exclusiveGroup, traits, size, color, mirrorOf);
    }

    public SkillNodeDefinition withIcon(String newIcon) {
        return new SkillNodeDefinition(id, tree, sector, type, position, nameKey, descriptionKey, newIcon, frame, cost, maxRank,
                requirements, effects, tags, cluster, exclusiveGroup, traits, size, color, mirrorOf);
    }

    public SkillNodeDefinition withPosition(Vec2 newPosition) {
        return new SkillNodeDefinition(id, tree, sector, type, newPosition, nameKey, descriptionKey, icon, frame, cost, maxRank,
                requirements, effects, tags, cluster, exclusiveGroup, traits, size, color, mirrorOf);
    }
}
