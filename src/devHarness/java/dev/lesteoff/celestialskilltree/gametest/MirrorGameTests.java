package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class MirrorGameTests {
    private static final String CLASS_A = "celestialskilltree:a";
    private static final String ROOT = "celestialskilltree:a_root";
    private static final String ORIGINAL = "celestialskilltree:a_original";
    private static final String MIRROR = "celestialskilltree:a_mirror";
    private static final String BEYOND = "celestialskilltree:a_beyond";
    private static final int ROOT_COST = 1;
    private static final int ORIGINAL_COST = 2;
    private static final int BEYOND_COST = 3;

    private MirrorGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void buyingAMirrorOwnsTheOriginal(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = assembled(scenario, mirrorOf(ORIGINAL));
            PlayerSkillState state = richPlayer();
            scenario.check(AllocationService.confirm(graph, state, List.of(ROOT, MIRROR)).ok(), "root and mirror allocate");
            scenario.check(state.isAllocated(ORIGINAL), "the original is owned");
            scenario.check(!state.isAllocated(MIRROR), "the mirror id is never stored");
        });
    }

    private static SkillGraphSnapshot assembled(Scenario scenario, HandTree.HandNode mirror) {
        ValidationReport report = new ValidationReport();
        Optional<SkillGraphSnapshot> graph = HandTreeAssembler.assemble(tree(mirror), KnownIds.PERMISSIVE, report);
        scenario.check(!report.hasErrors(), "the mirror tree assembles: " + report.errors());
        return graph.orElseThrow();
    }

    private static HandTree tree(HandTree.HandNode mirror, HandTree.HandNode... extra) {
        List<HandTree.HandNode> nodes = new ArrayList<>(List.of(
                node(ROOT, "root", new Vec2(0, 0), ROOT_COST, Optional.empty()),
                node(ORIGINAL, "minor", new Vec2(40, 0), ORIGINAL_COST, Optional.empty()),
                node(BEYOND, "minor", new Vec2(200, 40), BEYOND_COST, Optional.empty()),
                mirror));
        nodes.addAll(List.of(extra));
        List<HandTree.HandLink> links = new ArrayList<>(List.of(
                link(ROOT, ORIGINAL),
                link(MIRROR, BEYOND)));
        for (HandTree.HandNode added : extra) {
            links.add(link(BEYOND, added.id()));
        }
        return new HandTree(HandTree.VERSION, List.of(new HandTree.HandClass(CLASS_A, "Class A", 0x336699,
                "celestialskilltree:textures/skill_icons/a.png")), nodes, links, List.of(), Optional.empty());
    }

    private static HandTree.HandNode mirrorOf(String original) {
        return node(MIRROR, "minor", new Vec2(160, 0), 0, Optional.of(original));
    }

    private static HandTree.HandNode node(String id, String kind, Vec2 position, int cost, Optional<String> mirrorOf) {
        return new HandTree.HandNode(id, kind, Optional.of(CLASS_A), position, id, "", "celestialskilltree:textures/skill_icons/a.png",
                cost, 1, new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0, new JsonObject(),
                mirrorOf);
    }

    private static HandTree.HandLink link(String a, String b) {
        return new HandTree.HandLink(a, b, "path", List.of(), false);
    }

    private static PlayerSkillState richPlayer() {
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, 10, 100, true);
        return state;
    }
}
