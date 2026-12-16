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

    record Item(ResourceLocation icon, Component label, Runnable action) {
    }

    private final List<Item> items;
    private int x;
    private int y;
    private int width;

    ContextMenu(List<Item> items) {
        this.items = items;
    }

    void place(Font font, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        int widest = items.stream().mapToInt(item -> font.width(item.label())).max().orElse(0);
        width = Math.max(MIN_WIDTH, widest + EditorIcons.SIZE + ICON_GAP + 4 * PAD);
        x = Math.max(EditorGui.EDGE, Math.min(mouseX, screenWidth - width - EditorGui.EDGE));
        y = Math.max(EditorGui.EDGE, Math.min(mouseY, screenHeight - height() - EditorGui.EDGE));
    }

    private int height() {
        return items.size() * ITEM + 2 * PAD;
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height();
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        EditorGui.popup(graphics, x, y, width, height());
        for (int index = 0; index < items.size(); index++) {
            Item item = items.get(index);
            int rowY = y + PAD + index * ITEM;
            if (mouseX >= x + PAD && mouseX < x + width - PAD && mouseY >= rowY && mouseY < rowY + ITEM) {
                graphics.fill(x + PAD, rowY, x + width - PAD, rowY + ITEM, EditorGui.HOVER_ROW);
            }
            int iconX = x + 2 * PAD;
            if (item.icon() != null) {
                EditorIcons.draw(graphics, item.icon(), iconX, rowY + (ITEM - EditorIcons.SIZE) / 2);
            }
            graphics.drawString(font, item.label(), iconX + EditorIcons.SIZE + ICON_GAP, rowY + (ITEM - font.lineHeight) / 2 + 1, Palette.TEXT, false);
        }
    }

    Optional<Vec2> centerOf(Component label) {
        for (int index = 0; index < items.size(); index++) {
            if (items.get(index).label().getString().equals(label.getString())) {
                return Optional.of(new Vec2(x + width / 2.0, y + PAD + index * ITEM + ITEM / 2.0));
            }
        }
        return Optional.empty();
    }

    boolean click(double mouseX, double mouseY) {
        int index = (int) Math.floor((mouseY - y - PAD) / ITEM);
        if (contains(mouseX, mouseY) && index >= 0 && index < items.size()) {
            items.get(index).action().run();
            return true;
        }
        return false;
    }
}
