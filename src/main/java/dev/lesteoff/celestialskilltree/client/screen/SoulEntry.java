package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

record SoulEntry(String species, Optional<Soul> soul, Component name, String sortName, String origin, boolean boss) {
    static List<SoulEntry> all(SoulBook book, List<String> bestiary) {
        return Stream.concat(book.souls().keySet().stream(), bestiary.stream()).distinct().map(species -> of(species, book.soul(species)))
                .sorted(Comparator.comparing(SoulEntry::missing).thenComparing(SoulEntry::sortName).thenComparing(SoulEntry::species)).toList();
    }

    private static SoulEntry of(String species, Optional<Soul> soul) {
        Component name = soul.map(known -> SoulLook.name(species, known)).orElseGet(() -> SoulLook.name(species));
        String origin = SoulLook.namespace(species) + ' ' + GuiText.fold(SoulLook.origin(species));
        return new SoulEntry(species, soul, name, GuiText.fold(name.getString()), origin, SoulLook.boss(species));
    }

    boolean missing() {
        return soul.isEmpty();
    }

    boolean matches(SoulFilter filter, String needle) {
        return filter.accepts(!missing(), boss) && (sortName.contains(needle) || origin.contains(needle));
    }
}
