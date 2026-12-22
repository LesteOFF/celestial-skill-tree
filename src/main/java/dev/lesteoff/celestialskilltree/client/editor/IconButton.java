package dev.lesteoff.celestialskilltree.client.editor;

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
    private static final int ICON_MARGIN = 2;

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

    enum Style { FIELD, GHOST, LINK, DANGER, SECONDARY, PRIMARY }

    private final Icon icon;
    private Style style = Style.FIELD;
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

    IconButton style(Style style) {
        this.style = style;
        return this;
    }

    private void renderFrame(GuiGraphics graphics) {
        boolean hot = active && isHoveredOrFocused();
        int x = getX();
        int y = getY();
        if (style == Style.PRIMARY) {
            graphics.fill(x, y, x + width, y + height, !active ? EditorGui.RAISE : hot ? EditorGui.CHOSEN : EditorGui.ACCENT_SOFT);
            return;
        }
        if (chosen && style == Style.FIELD) {
            graphics.fill(x, y, x + width, y + height, EditorGui.ACCENT_SOFT);
            graphics.renderOutline(x, y, width, height, EditorGui.ACCENT);
            return;
        }
        if (chosen) {
            graphics.fill(x, y, x + width, y + height, EditorGui.CHOSEN);
            return;
        }
        switch (style) {
            case FIELD -> {
                graphics.fill(x, y, x + width, y + height, EditorGui.FIELD_FILL);
                graphics.renderOutline(x, y, width, height, hot ? EditorGui.FIELD_BORDER_HOVER : EditorGui.FIELD_BORDER);
            }
            case SECONDARY -> {
                graphics.fill(x, y, x + width, y + height, EditorGui.RAISE);
                graphics.renderOutline(x, y, width, height, hot ? EditorGui.FIELD_BORDER_HOVER : EditorGui.LINE_STRONG);
            }
            case GHOST -> {
                if (hot) {
                    graphics.fill(x, y, x + width, y + height, EditorGui.HOVER);
                }
            }
            default -> {
            }
        }
    }

    private int textColor() {
        if (style == Style.PRIMARY) {
            return active ? EditorGui.ACCENT_INK : EditorGui.DISABLED;
        }
        if (!active) {
            return EditorGui.DISABLED;
        }
        if (chosen) {
            return 0xFFFFFFFF;
        }
        if (style == Style.LINK) {
            return isHoveredOrFocused() ? 0xFFC4D9FF : EditorGui.ACCENT_INK;
        }
        if (style == Style.DANGER) {
            return EditorGui.ERROR;
        }
        return quiet ? EditorGui.FAINT : EditorGui.TEXT;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderFrame(graphics);
        Font font = Minecraft.getInstance().font;
        boolean labelled = width > height + LABEL_GAP;
        String text = labelled ? getMessage().getString() : "";
        int textRoom = width - 2 * INSET - EditorIcons.SIZE - LABEL_GAP;
        String shown = compact && font.width(text) > textRoom ? "" : EditorGui.clip(font, text, Math.max(0, textRoom));
        int iconSize = Math.min(EditorIcons.SIZE, height - ICON_MARGIN);
        int content = iconSize + (shown.isEmpty() ? 0 : LABEL_GAP + font.width(shown));
        int iconX = labelled && !centered && !shown.isEmpty() ? getX() + INSET : getX() + (width - content) / 2;
        int iconY = getY() + (height - iconSize) / 2;
        float shade = active ? 1f : INACTIVE_SHADE;
        graphics.setColor(shade, shade, shade, 1f);
        graphics.pose().pushPose();
        graphics.pose().translate(iconX, iconY, 0);
        float scale = iconSize / (float) EditorIcons.SIZE;
        graphics.pose().scale(scale, scale, 1f);
        boolean drawn = icon.draw(graphics, 0, 0);
        graphics.pose().popPose();
        graphics.setColor(1f, 1f, 1f, 1f);
        if (!shown.isEmpty()) {
            int textX = drawn ? iconX + iconSize + LABEL_GAP : iconX;
            graphics.drawString(font, shown, textX, getY() + (height - font.lineHeight) / 2 + 1, textColor(), false);
        }
    }
}
