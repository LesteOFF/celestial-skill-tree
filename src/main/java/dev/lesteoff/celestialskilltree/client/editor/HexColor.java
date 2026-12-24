package dev.lesteoff.celestialskilltree.client.editor;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

final class HexColor {
    private static final Pattern HEX = Pattern.compile("#?[0-9a-fA-F]{6}");
    private static final int RGB = 0xFFFFFF;
    private static final int OPAQUE = 0xFF000000;
    private static final int OUTLINE = 0xFF0B0D14;

    private HexColor() {
    }

    static Optional<Integer> parse(String text) {
        String trimmed = text.trim();
        if (!HEX.matcher(trimmed).matches()) {
            return Optional.empty();
        }
        return Optional.of(Integer.parseInt(trimmed.startsWith("#") ? trimmed.substring(1) : trimmed, 16));
    }

    static String format(int color) {
        return String.format(Locale.ROOT, "#%06X", color & RGB);
    }

    static boolean swatch(GuiGraphics graphics, String raw, int x, int y) {
        return parse(raw).map(color -> {
            graphics.fill(x + 1, y + 1, x + EditorIcons.SIZE - 1, y + EditorIcons.SIZE - 1, OUTLINE);
            graphics.fill(x + 2, y + 2, x + EditorIcons.SIZE - 2, y + EditorIcons.SIZE - 2, OPAQUE | color);
            return true;
        }).orElse(false);
    }
}
