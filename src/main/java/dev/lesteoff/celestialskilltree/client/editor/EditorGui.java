package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.screen.GuiSprites;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;


final class EditorGui {
    static final int EDGE = 6;
    static final int GAP = 4;
    static final int ROW = 14;
    static final int TOOL = 22;
    static final int BG = 0xFF0F1115;
    static final int CANVAS_SCRIM = 0xA60F1115;
    static final int PANEL = 0xFF16181D;
    static final int RAISE = 0xFF1D2027;
    static final int FIELD_FILL = 0xFF0F1115;
    static final int LINE = 0xFF262A33;
    static final int LINE_STRONG = 0xFF333845;
    static final int FIELD_BORDER = 0xFF2B2F38;
    static final int FIELD_BORDER_HOVER = 0xFF3A404D;
    static final int FIELD_BORDER_ERROR = 0xFFE0524A;
    static final int TEXT = 0xFFE6E8EC;
    static final int DIM = 0xFFA3A9B6;
    static final int MUTED = 0xFF8D94A3;
    static final int FAINT = 0xFF7C8392;
    static final int DISABLED = 0xFF4A505C;
    static final int ACCENT = 0xFF4C8DFF;
    static final int ACCENT_SOFT = 0xFF1F2A3D;
    static final int ACCENT_INK = 0xFF9CC0FF;
    static final int CHOSEN = 0xFF2A3446;
    static final int HOVER = 0xFF232731;
    static final int WARN = 0xFFF2C14E;
    static final int OK = 0xFF7FD6A0;
    static final int ERROR = 0xFFFF8A8A;
    static final int SELECTED_ROW = ACCENT_SOFT;
    static final int HOVER_ROW = 0xFF1C1F26;
    static final float PANEL_LAYER = 300;

    private EditorGui() {
    }

    static MutableComponent text(String key, Object... arguments) {
        return Component.translatable("gui." + CelestialSkillTree.MODID + ".editor." + key, arguments);
    }

    static MutableComponent textOr(String key, String fallback) {
        return Component.translatableWithFallback("gui." + CelestialSkillTree.MODID + ".editor." + key, fallback);
    }

    static String clip(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int ellipsis = font.width("…");
        if (maxWidth <= ellipsis) {
            return "";
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsis) + "…";
    }

    static Component readable(String keyOrText) {
        return Component.translatableWithFallback(keyOrText, keyOrText);
    }

    static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, PANEL);
        graphics.renderOutline(x, y, width, height, LINE);
    }

    static void popup(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x + 1, y + height, x + width + 1, y + height + 2, 0x66000000);
        graphics.fill(x, y, x + width, y + height, RAISE);
        graphics.renderOutline(x, y, width, height, LINE_STRONG);
    }

    static void field(GuiGraphics graphics, int x, int y, int width, int height, boolean error) {
        graphics.fill(x, y, x + width, y + height, FIELD_FILL);
        graphics.renderOutline(x, y, width, height, error ? FIELD_BORDER_ERROR : FIELD_BORDER);
    }

    static void sectionLabel(GuiGraphics graphics, Font font, Component text, int x, int y) {
        graphics.drawString(font, text, x, y, MUTED, false);
    }

    static void icon(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int size) {
        RenderSystem.enableBlend();
        GuiSprites.blit(graphics, sprite, x, y, size, size);
        RenderSystem.disableBlend();
    }
}
