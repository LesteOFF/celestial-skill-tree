package dev.lesteoff.celestialskilltree.client.summon;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NewSoulsTest {
    private final NewSouls souls = new NewSouls();

    @Test
    void soulsAreAnnouncedOneAtATimeAfterLanding() {
        souls.learned(Set.of("a"), Set.of("a", "b"), 0);
        souls.learned(Set.of("a", "b"), Set.of("a", "b", "c"), 100);
        assertEquals(Optional.empty(), souls.next(200, false));
        souls.landed();
        assertEquals(Optional.of("b"), souls.next(300, false));
        assertEquals(Optional.empty(), souls.next(4899, false));
        assertEquals(Optional.empty(), souls.next(4900, true));
        assertEquals(Optional.of("c"), souls.next(4900, false));
    }

    @Test
    void aSoulThatNeverFliesIsAnnouncedLater() {
        souls.learned(Set.of(), Set.of("a"), 0);
        assertEquals(Optional.empty(), souls.next(3999, false));
        assertEquals(Optional.of("a"), souls.next(4000, false));
    }

    @Test
    void soulsGivenInBulkAreNotAnnounced() {
        souls.learned(Set.of(), Set.of("a", "b", "c"), 0);
        assertEquals(Optional.empty(), souls.next(60_000, false));
    }

    @Test
    void aFlightOfAKnownSpeciesAnnouncesNothing() {
        souls.landed();
        souls.learned(Set.of(), Set.of("a"), 0);
        assertEquals(Optional.empty(), souls.next(100, false));
    }
}
