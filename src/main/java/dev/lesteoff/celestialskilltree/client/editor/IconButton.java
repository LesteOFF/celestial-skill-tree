package dev.lesteoff.celestialskilltree.client.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.SkillButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class IconButton extends Button {
    private static final int INSET = 3;
    private static final int LABEL_GAP = 5;
    private static final float INACTIVE_SHADE = 0.4f;

    interface Icon {
        Icon NONE = (graphics, x, y) -> false;

        boolean draw(GuiGraphics graphics, int x, int y);

        static Icon sprite(ResourceLocation sprite) {
            return (graphics, x, y) -> {
                EditorIcons.draw(graphics, sprite, x, y);
                return true;
            };
        }
    }

    private final Icon icon;
    private boolean chosen;
    private boolean quiet;
    private boolean centered;
    private boolean compact;

    IconButton(int x, int y, int width, int height, Icon icon, Component label, OnPress onPress) {
        super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
        this.icon = icon;
    }

    static IconButton square(int size, ResourceLocation sprite, Component label, OnPress onPress) {
        return new IconButton(0, 0, size, size, Icon.sprite(sprite), label, onPress);
    }

    static int labelledWidth(Font font, Component label) {
        return INSET + EditorIcons.SIZE + LABEL_GAP + font.width(label) + 2 * INSET;
    }

    IconButton choose(boolean chosen) {
        this.chosen = chosen;
        return this;
    }

    IconButton quiet(boolean quiet) {
        this.quiet = quiet;
        return this;
    }

    IconButton centered() {
        this.centered = true;
        return this;
    }

    IconButton compact() {
        this.compact = true;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        graphics.blitSprite((chosen ? SkillButton.PRIMARY : SkillButton.PLAIN).get(active, isHoveredOrFocused()), getX(), getY(), width, height);
        RenderSystem.disableBlend();
        Font font = Minecraft.getInstance().font;
        boolean labelled = width > height + LABEL_GAP;
        String text = labelled ? getMessage().getString() : "";
        int textRoom = width - 2 * INSET - EditorIcons.SIZE - LABEL_GAP;
        String shown = compact && font.width(text) > textRoom ? "" : font.plainSubstrByWidth(text, Math.max(0, textRoom));
        int content = EditorIcons.SIZE + (shown.isEmpty() ? 0 : LABEL_GAP + font.width(shown));
        int iconX = labelled && !centered && !shown.isEmpty() ? getX() + INSET : getX() + (width - content) / 2;
        int iconY = getY() + (height - EditorIcons.SIZE) / 2;
        float shade = active ? 1f : INACTIVE_SHADE;
        graphics.setColor(shade, shade, shade, 1f);
        boolean drawn = icon.draw(graphics, iconX, iconY);
        graphics.setColor(1f, 1f, 1f, 1f);
        if (!shown.isEmpty()) {
            int textX = drawn ? iconX + EditorIcons.SIZE + LABEL_GAP : iconX;
            int color = !active ? Palette.FAINT : quiet ? Palette.textDim() : chosen ? Palette.GOLD : Palette.TEXT;
            graphics.drawString(font, shown, textX, getY() + (height - font.lineHeight) / 2 + 1, color, false);
        }
    }
}
