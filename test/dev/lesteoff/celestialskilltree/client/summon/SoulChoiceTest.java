package dev.lesteoff.celestialskilltree.client.summon;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SoulChoiceTest {
    private static final Optional<String> SERVER_HAS_A = Optional.of("a");
    private final SoulChoice choice = new SoulChoice();

    @Test
    void turningBackBeforeTheAnswerStillReachesTheServer() {
        choice.choose("b", 0);
        assertEquals(Optional.of("b"), choice.due(SoulChoice.SETTLE_MILLIS, false));
        choice.choose("a", 200);
        assertEquals(SERVER_HAS_A, choice.current(SERVER_HAS_A));
        assertEquals(Optional.of("a"), choice.due(200 + SoulChoice.SETTLE_MILLIS, false));
    }

    @Test
    void aFastTurnSendsOnlyWhereItStops() {
        choice.choose("b", 0);
        choice.choose("c", 40);
        assertEquals(Optional.empty(), choice.due(100, false));
        assertEquals(Optional.of("c"), choice.due(40 + SoulChoice.SETTLE_MILLIS, false));
        assertEquals(Optional.empty(), choice.due(1000, false));
    }

    @Test
    void lettingGoSendsAtOnce() {
        choice.choose("b", 0);
        assertEquals(Optional.of("b"), choice.due(1, true));
    }

    @Test
    void theChoiceIsShownUntilTheServerAgrees() {
        choice.choose("b", 0);
        choice.due(1, true);
        assertEquals(Optional.of("b"), choice.current(SERVER_HAS_A));
        assertEquals(Optional.of("b"), choice.current(Optional.of("b")));
        assertEquals(Optional.of("d"), choice.current(Optional.of("d")));
    }
}
