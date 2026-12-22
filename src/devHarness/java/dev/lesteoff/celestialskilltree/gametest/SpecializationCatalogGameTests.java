package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.*;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import com.google.gson.JsonObject;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.*;

@PrefixGameTestTemplate(false)
public final class SpecializationCatalogGameTests {
    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void filtersUnavailableThemes(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            for (var mods : List.<java.util.function.Predicate<String>>of(RealTree.NO_MODS, RealTree.EVERY_MOD,
                    "malum"::equals, "ars_nouveau"::equals, "irons_spellbooks"::equals)) {
                var catalog = RealTree.catalog(scenario.server(), mods);
                scenario.same(26, catalog.specializations().size(), "profiles");
                for (var pool : ClassPool.select(catalog)) {
                    var candidates = SpecializationPicker.eligible(pool, catalog);
                    for (var candidate : candidates) {
                        scenario.check(candidate.themes().size() >= 3 && candidate.themes().stream().allMatch(id -> pool.theme(id).isPresent()), "filtered");
                    }
                    if (pool.definition().id().endsWith(":colonist")) {
                        scenario.same(4, candidates.size(), "Farmer activities");
                    for (var candidate : candidates) {
                        boolean filtered = candidate.id().endsWith("/chef") && !mods.test("solcarrot")
                                || candidate.id().endsWith("/angler") && mods.test("starcatcher");
                        scenario.same(filtered ? 1 : 2, candidate.notables().orElseThrow().size(), candidate.id());
                    }
                    }
                }
            }
            var report = new ValidationReport();
            var invalid = new JsonObject();
            invalid.addProperty("class", "pack:custom");
            invalid.addProperty("name", "pack.custom");
            invalid.addProperty("description", "pack.description");
            invalid.add("themes", com.google.gson.JsonParser.parseString("[\"pack:a\",\"pack:b\",\"pack:c\"]"));
            invalid.addProperty("requires_notable", "yes");
            scenario.check(SpecializationParser.parse(Map.of("pack:custom", invalid), report).isEmpty(), "reject malformed flag");
            invalid.remove("requires_notable");
            var parsed = SpecializationParser.parse(Map.of("pack:custom", invalid), report).get("pack:custom");
            scenario.check(parsed.notables().isEmpty(), "implicit notables");
            invalid.add("notables", new com.google.gson.JsonArray());
            scenario.same(Optional.of(List.of()), SpecializationParser.parse(Map.of("pack:custom", invalid), report)
                    .get("pack:custom").notables(), "explicit empty notables");
            scenario.check(SpecializationParser.parse(Map.of("pack:bad", new JsonObject()), report).isEmpty()
                    && !report.hasErrors() && !report.warnings().isEmpty(), "isolated invalid profile");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void selectionIsLocalAndStable(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var pool = ClassPool.select(catalog).getFirst();
            var profiles = new TreeMap<String, SpecializationProfile>(Comparator.reverseOrder());
            catalog.specializations().forEach((id, p) -> {
                if (p.classId().equals(pool.definition().id())) profiles.put(id, p);
            });
            var local = new Catalog(catalog.classes(), catalog.themes(), catalog.keystones(), catalog.legendaries(), catalog.rules(), profiles);
            scenario.same(SpecializationPicker.pick(pool, catalog, 42), SpecializationPicker.pick(pool, local, 42), "local order");
            profiles.clear();
            var themes = pool.themes().stream().map(ThemeDefinition::id).limit(3).toList();
            for (int count : List.of(2, 3)) {
                var ids = new ArrayList<>(themes.subList(0, count));
                ids.add(themes.getFirst());
                ids.add("celestialskilltree:guardian/plating");
                profiles.put("pack:custom", new SpecializationProfile("pack:custom", pool.definition().id(), "k", "d", ids, Optional.empty(), false));
                scenario.same(count == 3, SpecializationPicker.pick(pool, local, 42).isPresent(), "distinct themes");
            }
            profiles.put("pack:custom", new SpecializationProfile("pack:custom", pool.definition().id(), "k", "d", themes, Optional.of(List.of("pack:missing")), true));
            scenario.check(SpecializationPicker.pick(pool, local, 42).isEmpty(), "missing notable");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void respectsPackLimits(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.same(7, TreeRules.DEFAULT.maxSpecializedCopies(), "default");
            var rules = new JsonObject();
            rules.addProperty("max_copies_per_skill", 3);
            for (int cap : List.of(0, 4, 2, 21)) {
                if (cap != 0) rules.addProperty("max_specialized_copies", cap);
                var report = new ValidationReport();
                var result = RulesParser.parse(rules, report);
                scenario.same(cap == 2 || cap == 21, report.hasErrors(), "cap validation");
                if (!report.hasErrors()) scenario.same(cap == 0 ? 3 : cap, result.maxSpecializedCopies(), "pack cap");
            }
        });
    }
}
