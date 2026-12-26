package dev.lesteoff.celestialskilltree.client.summon;

import java.util.Optional;

final class SoulChoice {
    static final long SETTLE_MILLIS = 150;
    private Optional<String> shown = Optional.empty();
    private Optional<String> unsent = Optional.empty();
    private long chosenAt;

    void choose(String species, long now) {
        shown = Optional.of(species);
        unsent = shown;
        chosenAt = now;
    }

    Optional<String> due(long now, boolean atOnce) {
        if (!atOnce && now - chosenAt < SETTLE_MILLIS) {
            return Optional.empty();
        }
        Optional<String> sending = unsent;
        unsent = Optional.empty();
        return sending;
    }

    Optional<String> current(Optional<String> confirmed) {
        if (unsent.isEmpty() && shown.equals(confirmed)) {
            shown = Optional.empty();
        }
        return shown.or(() -> confirmed);
    }

    void clear() {
        shown = Optional.empty();
        unsent = Optional.empty();
    }
}
