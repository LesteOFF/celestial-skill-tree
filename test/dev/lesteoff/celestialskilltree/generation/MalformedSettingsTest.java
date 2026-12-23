package dev.lesteoff.celestialskilltree.generation;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MalformedSettingsTest {
    @Test
    void tooFewRingsBecomeTheSmallestTree() {
        for (int rings = 1; rings <= TreeLimits.MIN_RINGS; rings++) {
            assertEquals(OptionalInt.of(TreeLimits.MIN_RINGS), new TreeLimits(OptionalInt.empty(), OptionalInt.of(rings)).rings());
        }
        assertTrue(TreeLimits.NONE.isNone());
    }

    @Test
    void wrongNotablesAreReportedWithTheirFile() {
        for (String notables : new String[]{"{}", "'relic'", "[1]", "['relic']"}) {
            CatalogParser.Outcome outcome = CatalogFixtures.standard()
                    .theme("test:warrior/broken", CatalogFixtures.themeJson("test:warrior", "Broken", "'notables':" + notables + ","))
                    .parseWithMods();
            assertTrue(outcome.report().errors().stream().anyMatch(issue -> issue.source().contains("broken")), notables);
        }
    }
}
