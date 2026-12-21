package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SeedLayoutGameTests {
    private static final long MEDIA_SEED = 20261205L;

    private SeedLayoutGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sameSeedSameTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            String first = RealTree.generate(catalog, MEDIA_SEED, TreeDraw.EMPTY, TreeLayout.SEEDED).graph().orElseThrow().fingerprint();
            String second = RealTree.generate(catalog, MEDIA_SEED, TreeDraw.EMPTY, TreeLayout.SEEDED).graph().orElseThrow().fingerprint();
            scenario.same(first, second, "same seed fingerprint");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void oldSaveLoadsAsLegacy(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("tree_draw", "{\"classes\":[]}");
            WorldSkillData loaded = WorldSkillData.loadFromTag(tag, scenario.server().registryAccess());
            scenario.same(WorldSkillData.LEGACY_LAYOUT, loaded.treeLayout(), "old save layout version");
        });
    }
}
