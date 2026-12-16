package dev.lesteoff.celestialskilltree.graph;

import java.util.List;
import java.util.Optional;

public record SkillConnection(String id, String a, String b, boolean directed, String style, List<Vec2> points,
                              boolean bridge, Optional<String> corridor, boolean hidden) {
    public static final String PORTAL_STYLE = "portal";
    public static final String RING_STYLE = "ring";

    public SkillConnection(String id, String a, String b, boolean directed, String style, List<Vec2> points,
                           boolean bridge, Optional<String> corridor) {
        this(id, a, b, directed, style, points, bridge, corridor, false);
    }

    public boolean isRing() {
        return RING_STYLE.equals(style);
    }

    public boolean isPortal() {
        return PORTAL_STYLE.equals(style);
    }

    public Optional<String> otherEnd(String nodeId) {
        if (a.equals(nodeId)) {
            return Optional.of(b);
        }
        return b.equals(nodeId) ? Optional.of(a) : Optional.empty();
    }
}
