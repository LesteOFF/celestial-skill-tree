package dev.lesteoff.celestialskilltree.generation;

import java.util.ArrayList;
import java.util.List;

public record ClassShape(int index, Slot hub, List<Slot> inner, List<List<Slot>> arcs, List<Slot> arrivals, List<Slot> gates, List<Integer> gateEdges,
                         List<Moon> moons,
                         List<Slot> stairs, List<Slot> keystones, List<Slot> portals) {
    public record Moon(int level, Slot anchor, List<Slot> branch) {
        public Slot tip() {
            return branch.get(branch.size() - 1);
        }
    }

    public int levels() {
        return arcs.size();
    }

    public List<Slot> slots() {
        List<Slot> all = new ArrayList<>();
        all.add(hub);
        all.addAll(inner);
        arcs.forEach(all::addAll);
        all.addAll(gates);
        all.addAll(stairs);
        moons.forEach(moon -> all.addAll(moon.branch()));
        all.addAll(keystones);
        all.addAll(portals);
        return all;
    }

    public List<Slot> gateNeighbours(int level) {
        int edge = gateEdges.get(level);
        return List.of(arcs.get(level).get(edge), arcs.get(level).get(edge + TreeShapeGenerator.GATE_SPAN));
    }

    public int skillCount() {
        return slots().size() - portals.size();
    }

    public static int levelOfTier(int tier, int levels, int order) {
        if (tier <= 1) {
            return 0;
        }
        if (tier >= NotableDefinition.MAX_TIER) {
            return levels - 1;
        }
        return 1 + Math.floorMod(order, levels - 2);
    }
}
