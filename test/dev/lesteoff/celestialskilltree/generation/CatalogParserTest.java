package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.KnownIds;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static dev.lesteoff.celestialskilltree.generation.CatalogFixtures.MAGE;
import static dev.lesteoff.celestialskilltree.generation.CatalogFixtures.MAGIC_MOD;
import static dev.lesteoff.celestialskilltree.generation.CatalogFixtures.WARRIOR;
import static dev.lesteoff.celestialskilltree.generation.CatalogFixtures.notableJson;
import static dev.lesteoff.celestialskilltree.generation.CatalogFixtures.themeJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogParserTest {
    private static final String ICON = "test:textures/icon.png";

    private static Catalog valid(CatalogParser.Outcome outcome) {
        assertTrue(outcome.catalog().isPresent(), () -> outcome.report().errors().toString());
        return outcome.catalog().get();
    }

    @Test
    void readsClassesWithTheirHubAndTrunk() {
        Catalog catalog = valid(CatalogFixtures.standard().parseWithMods(MAGIC_MOD));
        ClassDefinition mage = catalog.classes().get(MAGE);
        assertEquals(Set.of(WARRIOR, MAGE), catalog.classes().keySet());
        assertEquals("Mage", mage.name());
        assertEquals(5, mage.priority());
        assertEquals(Optional.of(WARRIOR), mage.fallbackClass());
        assertEquals(Optional.empty(), mage.skills());
        assertEquals(new SkillTemplate("Mage", ICON, mage.hub().effects(), Optional.empty()), mage.hub());
        assertEquals("Mage Training", mage.trunk().name());
        assertEquals(ICON, mage.trunk().icon());
        assertEquals(1, mage.trunk().effects().size());
        assertEquals(0, catalog.classes().get(WARRIOR).priority());
    }

    @Test
    void anEntryNeedingAnAttributeItsModNoLongerRegistersIsLeftOutWithoutBreakingTheTree() {
        String gone = "{'type':'attribute','attribute':'othermod:gone','operation':'add_value','amount':1}";
        CatalogParser.Outcome outcome = CatalogFixtures.standard()
                .theme("test:warrior/old", themeJson(WARRIOR, "Old", "'notables':[" + notableJson("relic", gone) + "],"))
                .parse(withoutAttribute("othermod:gone"));
        Catalog catalog = valid(outcome);
        assertTrue(catalog.themes().containsKey("test:warrior/might"));
        assertFalse(catalog.themes().containsKey("test:warrior/old"));
        assertTrue(outcome.report().warnings().stream().anyMatch(issue -> issue.message().contains("othermod:gone")));
    }

    @Test
    void anUnknownVanillaAttributeIsStillAnAuthoringError() {
        String typo = "{'type':'attribute','attribute':'minecraft:generic.max_helth','operation':'add_value','amount':1}";
        CatalogParser.Outcome outcome = CatalogFixtures.standard()
                .theme("test:warrior/typo", themeJson(WARRIOR, "Typo", "'notables':[" + notableJson("oops", typo) + "],"))
                .parse(withoutAttribute("minecraft:generic.max_helth"));
        assertTrue(outcome.catalog().isEmpty());
        assertTrue(outcome.report().hasErrors());
    }

    private static KnownIds withoutAttribute(String missing) {
        return new KnownIds() {
            @Override
            public boolean isAttribute(String id) {
                return !id.equals(missing);
            }

            @Override
            public boolean isMobEffect(String id) {
                return true;
            }
        };
    }

    @Test
    void contentOfAClassWithoutItsModsIsDroppedQuietly() {
        CatalogParser.Outcome outcome = CatalogFixtures.standard().parseWithMods();
        Catalog catalog = valid(outcome);
        assertTrue(outcome.report().issues().isEmpty(), () -> outcome.report().issues().toString());
        assertEquals(Set.of(WARRIOR), catalog.classes().keySet());
        assertEquals(Set.of("test:warrior/might"), catalog.themes().keySet());
        assertEquals(Set.of("test:warrior/titan"), catalog.keystones().keySet());
    }
}
