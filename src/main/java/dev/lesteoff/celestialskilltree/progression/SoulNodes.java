package dev.lesteoff.celestialskilltree.progression;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

public final class SoulNodes {
    private SoulNodes() {
    }

    public static Optional<String> draw(List<String> candidates, long seed, Set<String> owned) {
        List<String> open = candidates.stream().filter(id -> !owned.contains(id)).toList();
        return open.isEmpty() ? Optional.empty() : Optional.of(open.get(new Random(seed).nextInt(open.size())));
    }
}
