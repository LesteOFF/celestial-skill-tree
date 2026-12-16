package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class MiniGraph {
    static final String TREE = "celestialskilltree:mini";
    static final String HUB = "mini/hub";
    static final String LEFT = "mini/left";
    static final String HOLE = "mini/hole";
    static final String RIGHT = "mini/right";
    static final String STAIR = "mini/stair";
    static final String FIRST_MINOR = "mini/first_minor";
    static final String SECOND_MINOR = "mini/second_minor";
    private static final String SECTOR = "mini";
    private static final double MULTIPLIER = 1.5;

    private MiniGraph() {
    }

    static SkillGraphSnapshot blackHoleRow(String rowStyle) {
        List<SkillNodeDefinition> nodes = List.of(node(HUB, NodeType.ROOT, NodeTraits.NONE), node(LEFT, NodeType.NOTABLE, NodeTraits.NONE),
                node(HOLE, NodeType.NOTABLE, new NodeTraits(MULTIPLIER, Optional.empty(), false)),
                node(RIGHT, NodeType.NOTABLE, NodeTraits.NONE), node(STAIR, NodeType.MINOR, NodeTraits.NONE));
        List<SkillConnection> links = List.of(link(HUB, LEFT, "path"), link(LEFT, HOLE, rowStyle), link(HOLE, RIGHT, rowStyle),
                link(HOLE, STAIR, "path"));
        return new SkillGraphSnapshot(TREE, nodes, links, List.of(new Sector(SECTOR, HUB, "sector.mini")), List.of());
    }

    static SkillGraphSnapshot gateOverTwoMinors() {
        List<SkillNodeDefinition> nodes = List.of(node(HUB, NodeType.ROOT, NodeTraits.NONE), node(LEFT, NodeType.NOTABLE, NodeTraits.NONE),
                node(HOLE, NodeType.NOTABLE, new NodeTraits(MULTIPLIER, Optional.empty(), false)),
                node(RIGHT, NodeType.NOTABLE, NodeTraits.NONE), node(STAIR, NodeType.MINOR, NodeTraits.NONE),
                node(FIRST_MINOR, NodeType.MINOR, NodeTraits.NONE), node(SECOND_MINOR, NodeType.MINOR, NodeTraits.NONE));
        String ring = SkillConnection.RING_STYLE;
        List<SkillConnection> links = List.of(link(HUB, LEFT, "path"), link(LEFT, HOLE, ring), link(HOLE, RIGHT, ring), link(HOLE, STAIR, "path"),
                link(LEFT, FIRST_MINOR, ring), link(FIRST_MINOR, SECOND_MINOR, ring), link(SECOND_MINOR, RIGHT, ring));
        return new SkillGraphSnapshot(TREE, nodes, links, List.of(new Sector(SECTOR, HUB, "sector.mini")), List.of());
    }

    static PlayerSkillState holding(String... ids) {
        List<Allocation> allocations = new ArrayList<>();
        for (int index = 0; index < ids.length; index++) {
            allocations.add(new Allocation(ids[index], SkillNodeDefinition.SINGLE_RANK, 1, index));
        }
        return PlayerSkillState.restore(TREE, HUB, allocations, ids.length, 0, 0, 0, 0, 0, 0, "", List.of(), List.of());
    }

    private static SkillNodeDefinition node(String id, NodeType type, NodeTraits traits) {
        return new SkillNodeDefinition(id, TREE, SECTOR, type, new Vec2(id.length() * 100, 0), id, "", "minecraft:stone",
                "lesser", 1, SkillNodeDefinition.SINGLE_RANK, Requirements.NONE, List.of(), Set.of(), SECTOR, Optional.empty(), traits);
    }

    private static SkillConnection link(String a, String b, String style) {
        return new SkillConnection(a + "~" + b, a, b, false, style, List.of(), false, Optional.empty());
    }
}
