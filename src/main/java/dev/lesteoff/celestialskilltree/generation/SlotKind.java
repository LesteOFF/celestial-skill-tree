package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeType;

public enum SlotKind {
    HUB(NodeType.ROOT),
    ARC(NodeType.MINOR),
    STAIR(NodeType.MINOR),
    GATE(NodeType.NOTABLE),
    MOON(NodeType.MINOR),
    MOON_TIP(NodeType.NOTABLE),
    KEYSTONE(NodeType.KEYSTONE),
    PORTAL(NodeType.PORTAL);

    private final NodeType nodeType;

    SlotKind(NodeType nodeType) {
        this.nodeType = nodeType;
    }

    public NodeType nodeType() {
        return nodeType;
    }
}
