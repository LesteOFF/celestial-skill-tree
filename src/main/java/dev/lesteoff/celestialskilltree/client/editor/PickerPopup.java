package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

final class PickerPopup {
    private static final int WIDTH = 220;
    private static final int VISIBLE_ROWS = 12;
    private static final int SEARCH_HEIGHT = 14;
    private static final int PAD = 6;
    private static final int OPTION = 18;
    private static final int ID_GAP = 6;

    private record Option(String raw, String label, String haystack) {
    }

    private final Component title;
    private final List<Option> options;
    private final Consumer<String> onPick;
    private final IconPreview.Painter painter;
    private final EditBox search;
    private List<Option> filtered;
    private int scroll;
    private int cursor = -1;
    private int x;
    private int y;
    private int height;

    PickerPopup(Font font, Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label,
                Consumer<String> onPick) {
        this.title = title;
        this.options = options(options, optional, label);
        this.onPick = onPick;
        this.painter = painter;
        this.search = new EditBox(font, 0, 0, WIDTH - 2 * PAD - 4, SEARCH_HEIGHT - 4, title);
        this.search.setBordered(false);
        this.search.setMaxLength(128);
        this.search.setHint(EditorGui.text("search_hint"));
        this.search.setFocused(true);
        this.search.setResponder(text -> refilter());
        this.filtered = this.options;
    }

    private static List<Option> options(List<String> raw, boolean optional, Function<String, String> label) {
        List<Option> options = new ArrayList<>();
        if (optional) {
            String none = EditorGui.text("none").getString();
            options.add(new Option("", none, none.toLowerCase(Locale.ROOT)));
        }
        raw.stream().map(id -> {
            String shown = label.apply(id);
            return new Option(id, shown, (shown + " " + id).toLowerCase(Locale.ROOT));
        }).sorted(Comparator.comparing(Option::label, String.CASE_INSENSITIVE_ORDER)).forEach(options::add);
        return List.copyOf(options);
    }

    private void refilter() {
        String query = search.getValue().toLowerCase(Locale.ROOT);
        filtered = options.stream().filter(option -> option.haystack().contains(query)).toList();
        scroll = 0;
        cursor = query.isEmpty() || filtered.isEmpty() ? -1 : 0;
    }

    void place(int anchorX, int anchorY, int screenWidth, int screenHeight) {
        height = EditorGui.ROW + SEARCH_HEIGHT + PAD * 3 + VISIBLE_ROWS * OPTION;
        x = Math.max(EditorGui.EDGE, Math.min(anchorX, screenWidth - WIDTH - EditorGui.EDGE));
        y = Math.max(EditorGui.EDGE, Math.min(anchorY, screenHeight - height - EditorGui.EDGE));
        search.setX(x + PAD + 2);
        search.setY(searchTop() + 3);
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + height;
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        EditorGui.panel(graphics, x, y, WIDTH, height);
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), WIDTH - 2 * PAD), x + PAD, y + PAD, Palette.HEADING, true);
        EditorGui.field(graphics, x + PAD, searchTop(), WIDTH - 2 * PAD, SEARCH_HEIGHT, false);
        search.render(graphics, mouseX, mouseY, partialTick);
        int top = listTop();
        for (int row = 0; row < VISIBLE_ROWS && scroll + row < filtered.size(); row++) {
            Option option = filtered.get(scroll + row);
            int rowY = top + row * OPTION;
            boolean hovered = mouseX >= x + PAD && mouseX < x + WIDTH - PAD && mouseY >= rowY && mouseY < rowY + OPTION;
            if (scroll + row == cursor) {
                graphics.fill(x + PAD, rowY, x + WIDTH - PAD, rowY + OPTION, EditorGui.SELECTED_ROW);
            } else if (hovered) {
                graphics.fill(x + PAD, rowY, x + WIDTH - PAD, rowY + OPTION, EditorGui.HOVER_ROW);
            }
            renderOption(graphics, font, option, rowY);
        }
        if (filtered.isEmpty()) {
            graphics.drawString(font, EditorGui.text("no_match"), x + PAD + 2, top + 3, Palette.textDim(), false);
        }
    }

    private void renderOption(GuiGraphics graphics, Font font, Option option, int rowY) {
        int textX = x + PAD + 2;
        int right = x + WIDTH - PAD - 2;
        if (!option.raw().isEmpty() && painter.paint(graphics, option.raw(), textX, rowY + 1)) {
            textX += EditorIcons.SIZE + 4;
        }
        String label = font.plainSubstrByWidth(option.label(), right - textX);
        graphics.drawString(font, label, textX, rowY + 5, option.raw().isEmpty() ? Palette.textDim() : Palette.TEXT, false);
        int idX = textX + font.width(label) + ID_GAP;
        if (!option.raw().isEmpty() && !option.raw().equals(option.label()) && right - idX > font.width("…") * 3) {
            graphics.drawString(font, font.plainSubstrByWidth(option.raw(), right - idX), idX, rowY + 5, Palette.textDim(), false);
        }
    }

    private int searchTop() {
        return y + PAD + EditorGui.ROW;
    }

    private int listTop() {
        return searchTop() + SEARCH_HEIGHT + PAD;
    }

    boolean click(double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - listTop()) / OPTION);
        if (row >= 0 && row < VISIBLE_ROWS && scroll + row < filtered.size() && mouseX >= x + PAD && mouseX < x + WIDTH - PAD) {
            onPick.accept(filtered.get(scroll + row).raw());
            return true;
        }
        search.mouseClicked(mouseX, mouseY, 0);
        return false;
    }

    void scroll(double amount) {
        scroll = Math.max(0, Math.min(Math.max(0, filtered.size() - VISIBLE_ROWS), scroll - (int) Math.signum(amount) * 3));
    }

    boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            moveCursor(key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && cursor >= 0 && cursor < filtered.size()) {
            onPick.accept(filtered.get(cursor).raw());
            return true;
        }
        return search.keyPressed(key, scanCode, modifiers);
    }

    private void moveCursor(int step) {
        if (filtered.isEmpty()) {
            return;
        }
        cursor = Math.max(0, Math.min(filtered.size() - 1, cursor + step));
        scroll = Math.max(Math.min(scroll, cursor), cursor - VISIBLE_ROWS + 1);
    }

    boolean charTyped(char typed, int modifiers) {
        return search.charTyped(typed, modifiers);
    }
}
