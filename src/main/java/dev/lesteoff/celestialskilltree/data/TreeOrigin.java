package dev.lesteoff.celestialskilltree.data;

import java.util.Locale;
import java.util.Optional;

public enum TreeOrigin {
    UNDECIDED,
    DRAWN,
    DEFAULT;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<TreeOrigin> byName(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        for (TreeOrigin origin : values()) {
            if (origin.serializedName().equalsIgnoreCase(raw)) {
                return Optional.of(origin);
            }
        }
        return Optional.empty();
    }
}
