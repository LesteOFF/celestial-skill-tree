package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

final class PickerPopup implements EditorPopup {
    private static final int WIDTH = 220;
    private static final int GUIDED_WIDTH = 250;
    private static final int LIST_HEIGHT = 216;
    private static final int SEARCH_HEIGHT = 14;
    private static final int PAD = 6;
    private static final int OPTION = 18;
    private static final int DETAILED_OPTION = 26;
    private static final int GROUP = 14;
    private static final int ID_GAP = 6;
    private static final int SCROLL_LINES = 3;
    private static final int TOOLTIP_WIDTH = 200;

    record Guide(Function<String, String> detail, Function<String, String> group) {
        static final Guide NONE = new Guide(null, null);

        boolean grouped() {
            return group != null;
        }
    }

    private record Option(String raw, String label, String detail, String group, String haystack) {
    }

    private record Line(Option option, String group) {
        int height() {
            if (option == null) {
                return GROUP;
            }
            return option.detail().isEmpty() ? OPTION : DETAILED_OPTION;
        }
    }

    private final Component title;
    private final List<Option> options;
    private final Consumer<String> onPick;
    private final IconPreview.Painter painter;
    private final EditBox search;
    private final int width;
    private List<Option> filtered;
    private List<Line> lines;
    private int scroll;
    private int cursor = -1;
    private List<FormattedCharSequence> hoverTooltip = List.of();
    private int x;
    private int y;
    private int height;
    private int listHeight = LIST_HEIGHT;

    PickerPopup(Font font, Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label,
                Consumer<String> onPick) {
        this(font, title, options, optional, painter, label, Guide.NONE, onPick);
    }

    PickerPopup(Font font, Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label,
                Guide guide, Consumer<String> onPick) {
        this.title = title;
        this.width = guide.detail() != null ? GUIDED_WIDTH : WIDTH;
        this.options = options(options, optional, label, guide);
        this.onPick = onPick;
        this.painter = painter;
        this.search = new EditBox(font, 0, 0, width - 2 * PAD - 4, SEARCH_HEIGHT - 4, title);
        this.search.setBordered(false);
        this.search.setMaxLength(128);
        this.search.setFocused(true);
        this.search.setResponder(text -> refilter());
        show(this.options);
    }

    private static List<Option> options(List<String> raw, boolean optional, Function<String, String> label, Guide guide) {
        List<Option> options = new ArrayList<>();
        if (optional) {
            String none = EditorGui.text("none").getString();
            options.add(new Option("", none, "", "", none.toLowerCase(Locale.ROOT)));
        }
        List<Option> picked = raw.stream().map(id -> {
            String shown = label.apply(id);
            String detail = guide.detail() == null ? "" : guide.detail().apply(id);
            String group = guide.grouped() ? guide.group().apply(id) : "";
            return new Option(id, shown, detail, group, (shown + " " + detail + " " + id + " " + group).toLowerCase(Locale.ROOT));
        }).toList();
        if (guide.grouped()) {
            options.addAll(picked);
        } else {
            picked.stream().sorted(Comparator.comparing(Option::label, String.CASE_INSENSITIVE_ORDER)).forEach(options::add);
        }
        return List.copyOf(options);
    }

    private void refilter() {
        String query = search.getValue().toLowerCase(Locale.ROOT);
        show(options.stream().filter(option -> option.haystack().contains(query)).toList());
        cursor = query.isEmpty() || filtered.isEmpty() ? -1 : 0;
    }

    private void show(List<Option> shown) {
        filtered = shown;
        List<Line> built = new ArrayList<>();
        String group = null;
        for (Option option : shown) {
            if (!option.group().isEmpty() && !Objects.equals(option.group(), group)) {
                built.add(new Line(null, option.group()));
            }
            group = option.group();
            built.add(new Line(option, group));
        }
        lines = built;
        scroll = 0;
    }

    void place(int anchorX, int anchorY, int screenWidth, int screenHeight) {
        int frame = EditorGui.ROW + SEARCH_HEIGHT + PAD * 3;
        listHeight = Math.max(DETAILED_OPTION, Math.min(LIST_HEIGHT, screenHeight - 2 * EditorGui.EDGE - frame));
        height = frame + listHeight;
        x = Math.max(EditorGui.EDGE, Math.min(anchorX, screenWidth - width - EditorGui.EDGE));
        y = Math.max(EditorGui.EDGE, Math.min(anchorY, screenHeight - height - EditorGui.EDGE));
        search.setX(x + PAD + 2);
        search.setY(searchTop() + 3);
    }

    @Override
    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        EditorGui.popup(graphics, x, y, width, height);
        graphics.drawString(font, EditorGui.clip(font, title.getString(), width - 2 * PAD), x + PAD, y + PAD, EditorGui.MUTED, false);
        EditorGui.field(graphics, x + PAD, searchTop(), width - 2 * PAD, SEARCH_HEIGHT, false);
        search.render(graphics, mouseX, mouseY, partialTick);
        if (search.getValue().isEmpty()) {
            graphics.drawString(font, EditorGui.text("search_hint"), search.getX(), search.getY(), EditorGui.FAINT, false);
        }
        hoverTooltip = List.of();
        int rowY = listTop();
        for (int index = scroll; index < lines.size() && rowY + lines.get(index).height() <= listTop() + listHeight; index++) {
            Line line = lines.get(index);
            if (line.option() == null) {
                graphics.drawString(font, EditorGui.clip(font, line.group(), width - 2 * PAD), x + PAD + 2, rowY + 4, EditorGui.MUTED, false);
            } else {
                renderOption(graphics, font, line, rowY, mouseX, mouseY);
            }
            rowY += line.height();
        }
        if (filtered.isEmpty()) {
            graphics.drawString(font, EditorGui.text("no_match"), x + PAD + 2, listTop() + 3, Palette.textDim(), false);
        }
        if (!hoverTooltip.isEmpty()) {
            graphics.renderTooltip(font, hoverTooltip, mouseX, mouseY);
        }
    }

    private void renderOption(GuiGraphics graphics, Font font, Line line, int rowY, int mouseX, int mouseY) {
        Option option = line.option();
        int rowHeight = line.height();
        boolean hovered = mouseX >= x + PAD && mouseX < x + width - PAD && mouseY >= rowY && mouseY < rowY + rowHeight;
        boolean current = filtered.indexOf(option) == cursor;
        if (current) {
            graphics.fill(x + PAD, rowY, x + width - PAD, rowY + rowHeight, EditorGui.SELECTED_ROW);
        } else if (hovered) {
            graphics.fill(x + PAD, rowY, x + width - PAD, rowY + rowHeight, EditorGui.HOVER_ROW);
        }
        int textX = x + PAD + 2;
        int right = x + width - PAD - 2;
        if (!option.raw().isEmpty() && painter.paint(graphics, option.raw(), textX, rowY + (rowHeight - EditorIcons.SIZE) / 2)) {
            textX += EditorIcons.SIZE + 4;
        }
        boolean detailed = !option.detail().isEmpty();
        int labelY = detailed ? rowY + 4 : rowY + 5;
        String label = EditorGui.clip(font, option.label(), right - textX);
        graphics.drawString(font, label, textX, labelY, option.raw().isEmpty() ? Palette.textDim() : Palette.TEXT, false);
        if (detailed) {
            graphics.drawString(font, EditorGui.clip(font, option.detail(), right - textX), textX, rowY + 14, EditorGui.FAINT, false);
            boolean cut = font.width(option.label()) > right - textX || font.width(option.detail()) > right - textX;
            if (hovered && cut) {
                List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.literal(option.label()), TOOLTIP_WIDTH));
                lines.addAll(font.split(Component.literal(option.detail()).withStyle(ChatFormatting.GRAY), TOOLTIP_WIDTH));
                hoverTooltip = lines;
            }
            return;
        }
        int idX = textX + font.width(label) + ID_GAP;
        if ((hovered || current) && !option.raw().isEmpty() && !option.raw().equals(option.label()) && right - idX > font.width("…") * 3) {
            graphics.drawString(font, EditorGui.clip(font, option.raw(), right - idX), idX, labelY, Palette.textDim(), false);
        }
    }

    private int searchTop() {
        return y + PAD + EditorGui.ROW;
    }

    private int listTop() {
        return searchTop() + SEARCH_HEIGHT + PAD;
    }

    Optional<Vec2> centerOf(String raw) {
        int rowY = listTop();
        for (int index = scroll; index < lines.size() && rowY + lines.get(index).height() <= listTop() + listHeight; index++) {
            Line line = lines.get(index);
            if (line.option() != null && line.option().raw().equals(raw)) {
                return Optional.of(new Vec2(x + width / 2.0, rowY + line.height() / 2.0));
            }
            rowY += line.height();
        }
        return Optional.empty();
    }

    @Override
    public boolean click(double mouseX, double mouseY) {
        if (mouseX >= x + PAD && mouseX < x + width - PAD) {
            int rowY = listTop();
            for (int index = scroll; index < lines.size() && rowY + lines.get(index).height() <= listTop() + listHeight; index++) {
                Line line = lines.get(index);
                if (mouseY >= rowY && mouseY < rowY + line.height()) {
                    if (line.option() != null) {
                        onPick.accept(line.option().raw());
                    }
                    return true;
                }
                rowY += line.height();
            }
        }
        search.mouseClicked(mouseX, mouseY, 0);
        return false;
    }

    @Override
    public void scroll(double mouseX, double mouseY, double amount) {
        scroll = Math.max(0, Math.min(lastScroll(), scroll - (int) Math.signum(amount) * SCROLL_LINES));
    }

    private int lastScroll() {
        int used = 0;
        for (int index = lines.size() - 1; index >= 0; index--) {
            used += lines.get(index).height();
            if (used > listHeight) {
                return index + 1;
            }
        }
        return 0;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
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
        int line = cursorLine(filtered.get(cursor));
        int top = line > 0 && lines.get(line - 1).option() == null ? line - 1 : line;
        if (top < scroll) {
            scroll = top;
            return;
        }
        while (bottomOf(line) > listHeight) {
            scroll++;
        }
    }

    private int cursorLine(Option chosen) {
        int line = 0;
        while (lines.get(line).option() != chosen) {
            line++;
        }
        return line;
    }

    private int bottomOf(int line) {
        int used = 0;
        for (int index = scroll; index <= line; index++) {
            used += lines.get(index).height();
        }
        return used;
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        return search.charTyped(typed, modifiers);
    }
}
