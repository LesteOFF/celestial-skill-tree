package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoulBookTest {
    private static final SoulRules RULES = new SoulRules(List.of(1, 5, 10, 15, 20, 25, 30), 100, 1.5, 0.02, 0.30, 0.80, 3);
    private static final String ZOMBIE = "minecraft:zombie";
    private static final String SKELETON = "minecraft:skeleton";
    private static final String WITHER = "minecraft:wither";
    private static final double PLENTY = 1e9;

    private static SoulBook bookWith(String... species) {
        SoulBook book = new SoulBook();
        for (String each : species) {
            book.learn(each);
        }
        return book;
    }

    @Test
    void learnAddsLevelOne() {
        SoulBook book = new SoulBook();
        assertTrue(book.learn(ZOMBIE));
        assertEquals(1, book.soul(ZOMBIE).orElseThrow().level());
        assertFalse(book.learn(ZOMBIE));
    }

    @Test
    void xpCrossesGrades() {
        SoulBook book = bookWith(ZOMBIE);
        SoulBook.XpGain gain = book.addXp(ZOMBIE, 1703, false, RULES);
        assertEquals(1, gain.fromLevel());
        assertEquals(5, gain.toLevel());
        assertEquals(List.of(1), gain.gradesEntered());
    }

    @Test
    void xpForAnUnknownSoulChangesNothing() {
        SoulBook book = new SoulBook();
        assertEquals(List.of(), book.addXp(ZOMBIE, PLENTY, false, RULES).gradesEntered());
        assertTrue(book.souls().isEmpty());
    }

    @Test
    void bossStopsForApproval() {
        SoulBook book = bookWith(WITHER);
        book.addXp(WITHER, PLENTY, true, RULES);
        Soul waiting = book.soul(WITHER).orElseThrow();
        assertEquals(4, waiting.level());
        assertTrue(waiting.awaitingApproval());
        assertEquals(4, book.addXp(WITHER, PLENTY, true, RULES).toLevel());
        assertTrue(book.approve(WITHER, RULES));
        assertEquals(5, book.soul(WITHER).orElseThrow().level());
        assertFalse(book.soul(WITHER).orElseThrow().awaitingApproval());
        assertFalse(book.approve(WITHER, RULES));
    }

    @Test
    void onlyOneGrandMarshal() {
        SoulBook book = bookWith(ZOMBIE, SKELETON);
        book.addXp(ZOMBIE, PLENTY, false, RULES);
        assertEquals(30, book.soul(ZOMBIE).orElseThrow().level());
        book.addXp(SKELETON, PLENTY, false, RULES);
        assertEquals(29, book.soul(SKELETON).orElseThrow().level());
        assertEquals(0, book.soul(SKELETON).orElseThrow().xp());
    }

    @Test
    void cooldownBlocksUntilTime() {
        SoulBook book = bookWith(ZOMBIE);
        book.startCooldown(ZOMBIE, 100);
        assertFalse(book.ready(ZOMBIE, 99));
        assertTrue(book.ready(ZOMBIE, 100));
        assertFalse(book.ready(SKELETON, 100));
    }

    @Test
    void onlyAKnownSoulCanBeSelectedOrRenamed() {
        SoulBook book = bookWith(ZOMBIE);
        book.select(SKELETON);
        assertEquals(Optional.empty(), book.selected());
        book.select(ZOMBIE);
        book.rename(ZOMBIE, "Igris");
        assertEquals(Optional.of("Igris"), book.soul(ZOMBIE).orElseThrow().name());
        book.rename(ZOMBIE, "");
        assertEquals(Optional.empty(), book.soul(ZOMBIE).orElseThrow().name());
    }

    @Test
    void nodesAreKeptInOrder() {
        SoulBook book = bookWith(ZOMBIE);
        book.addNode(ZOMBIE, "b");
        book.addNode(ZOMBIE, "a");
        assertEquals(List.of("b", "a"), book.soul(ZOMBIE).orElseThrow().nodes());
    }

    @Test
    void aCopyIsIndependent() {
        SoulBook book = bookWith(ZOMBIE);
        book.select(ZOMBIE);
        SoulBook copy = book.copy();
        book.learn(SKELETON);
        book.color(0x010203);
        assertEquals(1, copy.souls().size());
        assertEquals(Optional.of(ZOMBIE), copy.selected());
        assertEquals(SoulBook.DEFAULT_COLOR, copy.color());
    }

    @Test
    void colorIsMasked() {
        SoulBook book = new SoulBook();
        assertEquals(SoulBook.DEFAULT_COLOR, book.color());
        book.color(0xFF123456);
        assertEquals(0x123456, book.color());
    }

    @Test
    void modesCycle() {
        assertEquals(AllyMode.GUARD, AllyMode.FOLLOW.next());
        assertEquals(AllyMode.PASSIVE, AllyMode.GUARD.next());
        assertEquals(AllyMode.FOLLOW, AllyMode.PASSIVE.next());
    }

    @Test
    void markSummonedTriggersOnlyOnce() {
        SoulBook book = bookWith(WITHER);
        assertFalse(book.soul(WITHER).orElseThrow().summoned());
        assertTrue(book.markSummoned(WITHER));
        assertTrue(book.soul(WITHER).orElseThrow().summoned());
        assertFalse(book.markSummoned(WITHER));
        assertFalse(book.markSummoned(SKELETON));
        book.rename(WITHER, "Ash");
        book.addNode(WITHER, "a");
        book.startCooldown(WITHER, 50);
        book.addXp(WITHER, 10, true, RULES);
        assertTrue(book.soul(WITHER).orElseThrow().summoned());
    }
}
