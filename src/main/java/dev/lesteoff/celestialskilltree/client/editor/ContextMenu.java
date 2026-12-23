package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

final class ContextMenu {
    private static final int PAD = 4;
    private static final int ITEM = 20;
    private static final int ICON_GAP = 6;
    private static final int MIN_WIDTH = 140;
    private static final int THUMB_WIDTH = 2;

    record Item(ResourceLocation icon, Component label, Runnable action, boolean enabled) {
        Item(ResourceLocation icon, Component label, Runnable action) {
            this(icon, label, action, true);
        }
    }

    private final List<Item> items;
    private int x;
    private int y;
    private int width;
    private int visibleItems;
    private int firstItem;

    ContextMenu(List<Item> items) {
        this.items = items;
        this.visibleItems = items.size();
    }

    void place(Font font, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        int widest = items.stream().mapToInt(item -> font.width(item.label())).max().orElse(0);
        width = Math.max(MIN_WIDTH, widest + EditorIcons.SIZE + ICON_GAP + 4 * PAD);
        int room = (screenHeight - 2 * EditorGui.EDGE - 2 * PAD) / ITEM;
        visibleItems = Math.max(1, Math.min(items.size(), room));
        x = Math.max(EditorGui.EDGE, Math.min(mouseX, screenWidth - width - EditorGui.EDGE));
        y = Math.max(EditorGui.EDGE, Math.min(mouseY, screenHeight - height() - EditorGui.EDGE));
    }

    private int height() {
        return visibleItems * ITEM + 2 * PAD;
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height();
    }

    void scroll(double amount) {
        firstItem = Math.max(0, Math.min(items.size() - visibleItems, firstItem - (int) Math.signum(amount)));
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        EditorGui.popup(graphics, x, y, width, height());
        for (int row = 0; row < visibleItems; row++) {
            Item item = items.get(firstItem + row);
            int rowY = y + PAD + row * ITEM;
            boolean hovered = mouseX >= x + PAD && mouseX < x + width - PAD && mouseY >= rowY && mouseY < rowY + ITEM;
            if (hovered && item.enabled()) {
                graphics.fill(x + PAD, rowY, x + width - PAD, rowY + ITEM, EditorGui.HOVER_ROW);
            }
            int iconX = x + 2 * PAD;
            if (item.icon() != null) {
                EditorIcons.draw(graphics, item.icon(), iconX, rowY + (ITEM - EditorIcons.SIZE) / 2);
            }
            graphics.drawString(font, item.label(), iconX + EditorIcons.SIZE + ICON_GAP, rowY + (ITEM - font.lineHeight) / 2 + 1,
                    item.enabled() ? Palette.TEXT : EditorGui.FAINT, false);
        }
        renderThumb(graphics);
    }

    private void renderThumb(GuiGraphics graphics) {
        if (visibleItems == items.size()) {
            return;
        }
        int track = visibleItems * ITEM;
        int top = y + PAD + track * firstItem / items.size();
        int right = x + width - 1;
        graphics.fill(right - THUMB_WIDTH, top, right, top + track * visibleItems / items.size(), EditorGui.FIELD_BORDER_HOVER);
    }

    Optional<Vec2> centerOf(Component label) {
        for (int row = 0; row < visibleItems; row++) {
            if (items.get(firstItem + row).label().getString().equals(label.getString())) {
                return Optional.of(new Vec2(x + width / 2.0, y + PAD + row * ITEM + ITEM / 2.0));
            }
        }
        return Optional.empty();
    }

    boolean click(double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - y - PAD) / ITEM);
        if (!contains(mouseX, mouseY) || row < 0 || row >= visibleItems) {
            return false;
        }
        Item item = items.get(firstItem + row);
        if (item.enabled()) {
            item.action().run();
        }
        return true;
    }
}
