package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class NewSectorKeepsBuildsTest {
    private static final String TREE = "celestialskilltree:main";
    private static final String NEW_SECTOR = "celestialskilltree:mage";
    private static final int WORLDS = 4;
    private static final int BUILD_SIZE = 40;
    private static final double MIN_KEPT_SHARE = 0.6;

    @Test
    void addingAMagicModKeepsMostOfEveryBuild() {
        Catalog before = BundledCatalogTest.catalogWith(mod -> false);
        Catalog after = BundledCatalogTest.catalogWith("irons_spellbooks"::equals);
        for (long seed = 0; seed < WORLDS; seed++) {
            TreeGenerator.Result created = TreeGenerator.generate(TREE, before, seed, TreeDraw.EMPTY);
            TreeDraw saved = DrawJson.read(DrawJson.write(created.draw())).draw();
            TreeGenerator.Result grown = TreeGenerator.generate(TREE, after, seed, saved);
            SkillGraphSnapshot grownGraph = grown.graph().orElseThrow();
            assertTrue(grownGraph.roots().stream().anyMatch(root -> root.startsWith(NEW_SECTOR)));
            int bought = 0;
            int kept = 0;
            for (String root : created.graph().orElseThrow().roots()) {
                PlayerSkillState state = build(created.graph().orElseThrow(), root);
                bought += state.allocations().size();
                Reconciler.reconcile(state, grownGraph, Map.of());
                kept += state.allocations().size();
            }
            String summary = "seed " + seed + ": kept " + kept + " of " + bought;
            assertTrue(kept >= bought * MIN_KEPT_SHARE, summary);
            TreeDraw savedAgain = DrawJson.read(DrawJson.write(grown.draw())).draw();
            assertTrue(TreeGenerator.generate(TREE, after, seed, savedAgain).graph().orElseThrow().ids().containsAll(grownGraph.ids()),
                    "seed " + seed + " loses no skill on the next start");
        }
    }

    private static PlayerSkillState build(SkillGraphSnapshot graph, String root) {
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, 1000, 1000, false);
        Deque<String> open = new ArrayDeque<>(List.of(root));
        Set<String> seen = new HashSet<>(open);
        while (!open.isEmpty() && state.allocations().size() < BUILD_SIZE) {
            String id = open.poll();
            boolean sameSector = graph.node(id).orElseThrow().type() != NodeType.PORTAL
                    && graph.node(id).orElseThrow().sector().equals(graph.node(root).orElseThrow().sector());
            if (sameSector && AllocationService.confirm(graph, state, List.of(id)).ok()) {
                graph.neighbours(id).stream().filter(seen::add).forEach(open::add);
            }
        }
        return state;
    }
}
