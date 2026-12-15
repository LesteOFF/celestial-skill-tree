package dev.lesteoff.celestialskilltree.editor;

import java.util.Locale;

public final class ReadableIds {
    private static final String PNG = ".png";

    private ReadableIds() {
    }

    public static String of(String raw) {
        String path = raw.substring(raw.indexOf(':') + 1);
        String last = path.substring(path.lastIndexOf('/') + 1);
        String bare = last.endsWith(PNG) ? last.substring(0, last.length() - PNG.length()) : last;
        String spaced = bare.replace('_', ' ').trim();
        return spaced.isEmpty() ? raw : spaced.substring(0, 1).toUpperCase(Locale.ROOT) + spaced.substring(1);
    }
}
