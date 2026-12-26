package dev.lesteoff.celestialskilltree.client.summon;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class NewSouls {
    static final long SHOWN_MILLIS = 4600;
    private static final long FLIGHTLESS_MILLIS = 4000;
    private final Deque<Learned> waiting = new ArrayDeque<>();
    private long busyUntil = Long.MIN_VALUE;
    private boolean landed;

    private record Learned(String species, long at) {
    }

    void learned(Set<String> before, Set<String> after, long now) {
        List<String> fresh = after.stream().filter(species -> !before.contains(species)).toList();
        if (fresh.size() == 1) {
            waiting.add(new Learned(fresh.getFirst(), now));
        }
    }

    void landed() {
        landed = !waiting.isEmpty();
    }

    Optional<String> next(long now, boolean cinematic) {
        boolean arrived = !waiting.isEmpty() && (landed || now - waiting.peek().at() >= FLIGHTLESS_MILLIS);
        if (!arrived || cinematic || now < busyUntil) {
            return Optional.empty();
        }
        landed = false;
        busyUntil = now + SHOWN_MILLIS;
        return Optional.of(waiting.remove().species());
    }

    void clear() {
        waiting.clear();
        landed = false;
        busyUntil = Long.MIN_VALUE;
    }
}
