package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.network.chat.Component;

import java.util.Locale;

enum SoulFilter {
    ALL, OWNED, MISSING, BOSSES;

    boolean accepts(boolean owned, boolean boss) {
        return switch (this) {
            case ALL -> true;
            case OWNED -> owned;
            case MISSING -> !owned;
            case BOSSES -> boss;
        };
    }

    Component label() {
        return GuiText.of("souls.filter." + name().toLowerCase(Locale.ROOT));
    }
}
