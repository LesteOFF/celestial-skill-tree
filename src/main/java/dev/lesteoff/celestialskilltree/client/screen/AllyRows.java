package dev.lesteoff.celestialskilltree.client.screen;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

final class AllyRows {
    private static final int ROOM = 4;

    record Choice(List<Integer> shown, int hidden) {
    }

    private AllyRows() {
    }

    static Choice choose(List<Double> life, boolean small) {
        int count = life.size();
        int kept = count <= ROOM ? count : small ? ROOM - 1 : ROOM;
        List<Integer> shown = IntStream.range(0, count).boxed().sorted(Comparator.comparing(life::get)).limit(kept).sorted().toList();
        return new Choice(shown, count - kept);
    }
}
