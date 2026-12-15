package dev.lesteoff.celestialskilltree.client.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

final class EditorGui {
    static final int EDGE = 6;
    static final int GAP = 4;
    static final int ROW = 14;
    static final int TOOL = 22;
    static final int FIELD_FILL = 0xC0050A0E;
    static final int FIELD_BORDER = 0xFF2A3B44;
    static final int FIELD_BORDER_ERROR = 0xFFE0524A;
    static final int ERROR = 0xFFF07A6E;
    static final int SELECTED_ROW = 0x403C6E7A;
    static final int HOVER_ROW = 0x20FFFFFF;
    static final float PANEL_LAYER = 300;

    private EditorGui() {
    }

    static MutableComponent text(String key, Object... arguments) {
        return Component.translatable("gui." + CelestialSkillTree.MODID + ".editor." + key, arguments);
    }

    static Component readable(String keyOrText) {
        return Component.translatableWithFallback(keyOrText, keyOrText);
    }

    static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        HudSprites.fillPanelBackdrop(graphics, x, y, width, height);
        RenderSystem.enableBlend();
        graphics.blitSprite(HudSprites.PANEL, x, y, width, height);
        RenderSystem.disableBlend();
    }

    static void field(GuiGraphics graphics, int x, int y, int width, int height, boolean error) {
        graphics.fill(x, y, x + width, y + height, FIELD_FILL);
        graphics.renderOutline(x, y, width, height, error ? FIELD_BORDER_ERROR : FIELD_BORDER);
    }

    static void icon(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int size) {
        RenderSystem.enableBlend();
        graphics.blitSprite(sprite, x, y, size, size);
        RenderSystem.disableBlend();
    }
}
