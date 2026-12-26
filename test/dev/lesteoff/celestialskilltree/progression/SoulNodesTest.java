package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SoulNodesTest {
    private static final List<String> IDS = List.of("a", "b", "c");

    @Test
    void theSameSeedDrawsTheSameNode() {
        assertEquals(SoulNodes.draw(IDS, 7, Set.of()), SoulNodes.draw(IDS, 7, Set.of()));
    }

    @Test
    void anOwnedNodeIsNeverDrawn() {
        assertEquals(Optional.of("b"), SoulNodes.draw(IDS, 7, Set.of("a", "c")));
        assertEquals(Optional.empty(), SoulNodes.draw(IDS, 7, Set.of("a", "b", "c")));
    }
}
