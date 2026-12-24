package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.screen.GuiText;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

final class IconPickerPopup implements EditorPopup {
    private static final int COLUMNS = 9;
    private static final int CELL = 22;
    private static final int ICON = 16;
    private static final int PAD = 6;
    private static final int SEARCH = 14;
    private static final int TAB = 13;
    private static final int TAB_PAD = 5;
    private static final int CHIP = 11;
    private static final int CHIP_PAD = 4;
    private static final int LABEL = 12;
    private static final int FOOTER = 16;
    private static final int GAP = 4;
    private static final int SCROLLBAR = 3;
    private static final int WIDTH = 2 * PAD + COLUMNS * CELL + SCROLLBAR + 2;
    private static final int MAX_GRID = 6 * CELL + LABEL;
    private static final int MIN_GRID = 2 * CELL;

    private record Line(Optional<IconCatalog.Family> label, List<IconCatalog.Entry> cells, int top) {
        int height() {
            return label.isPresent() ? LABEL : CELL;
        }
    }

    private record Hit(int left, int right, Runnable action) {
    }

    private final EditorDocument document;
    private final String current;
    private final Optional<String> classId;
    private final Consumer<String> onHover;
    private final Consumer<String> onPick;
    private final EditBox search;
    private final Font font;
    private final List<Hit> tabHits = new ArrayList<>();
    private final List<Hit> chipHits = new ArrayList<>();
    private final Map<IconCatalog.Tab, Integer> counts = new EnumMap<>(IconCatalog.Tab.class);
    private IconCatalog.Tab tab = IconCatalog.Tab.SKILL;
    private List<IconCatalog.Entry> shown = List.of();
    private List<Line> lines = List.of();
    private IconCatalog.Entry hovered;
    private int cursor = -1;
    private int scroll;
    private int chipScroll;
    private int x;
    private int y;
    private int height;
    private int gridHeight;

    IconPickerPopup(Font font, EditorDocument document, String current, Optional<String> classId, Consumer<String> onHover, Consumer<String> onPick) {
        this.font = font;
        this.document = document;
        this.current = current == null ? "" : current;
        this.classId = classId;
        this.onHover = onHover;
        this.onPick = onPick;
        this.search = new EditBox(font, 0, 0, WIDTH - 2 * PAD - 8, SEARCH - 4, EditorGui.text("icon_picker.search"));
        this.search.setBordered(false);
        this.search.setMaxLength(64);
        this.search.setFocused(true);
        this.search.setResponder(text -> refilter());
        for (IconCatalog.Tab each : IconCatalog.Tab.values()) {
            counts.put(each, IconCatalog.entries(each, document, classId).size());
        }
        if (!this.current.isEmpty() && !this.current.endsWith(".png")) {
            tab = IconCatalog.Tab.ITEMS;
        }
        refilter();
    }

    void place(int anchorX, int anchorY, int screenWidth, int screenHeight) {
        int chrome = PAD + SEARCH + GAP + TAB + GAP + CHIP + GAP + GAP + FOOTER + PAD;
        gridHeight = Math.max(MIN_GRID, Math.min(MAX_GRID, screenHeight - 2 * EditorGui.EDGE - chrome));
        height = chrome + gridHeight;
        x = Math.max(EditorGui.EDGE, Math.min(anchorX, screenWidth - WIDTH - EditorGui.EDGE));
        y = Math.max(EditorGui.EDGE, Math.min(anchorY, screenHeight - height - EditorGui.EDGE));
        search.setX(x + PAD + 4);
        search.setY(y + PAD + 3);
        scrollTo(current);
    }

    private int tabsTop() {
        return y + PAD + SEARCH + GAP;
    }

    private int chipsTop() {
        return tabsTop() + TAB + GAP;
    }

    private int gridTop() {
        return chipsTop() + CHIP + GAP;
    }

    private int footerTop() {
        return gridTop() + gridHeight + GAP;
    }

    private void refilter() {
        String query = GuiText.fold(search.getValue().strip());
        shown = IconCatalog.entries(tab, document, classId).stream()
                .filter(entry -> query.isEmpty() || entry.haystack().contains(query)).toList();
        lines = layout(shown);
        scroll = 0;
        chipScroll = 0;
        cursor = query.isEmpty() || shown.isEmpty() ? -1 : 0;
    }

    private List<Line> layout(List<IconCatalog.Entry> entries) {
        List<Line> result = new ArrayList<>();
        boolean grouped = tab == IconCatalog.Tab.SKILL;
        int top = 0;
        int start = 0;
        while (start < entries.size()) {
            IconCatalog.Family family = entries.get(start).family();
            int end = start;
            while (end < entries.size() && (!grouped || entries.get(end).family() == family)) {
                end++;
            }
            if (grouped) {
                result.add(new Line(Optional.of(family), List.of(), top));
                top += LABEL;
            }
            for (int row = start; row < end; row += COLUMNS) {
                result.add(new Line(Optional.empty(), entries.subList(row, Math.min(end, row + COLUMNS)), top));
                top += CELL;
            }
            start = end;
        }
        return List.copyOf(result);
    }

    private int contentHeight() {
        return lines.isEmpty() ? 0 : lines.get(lines.size() - 1).top() + lines.get(lines.size() - 1).height();
    }

    private int maxScroll() {
        return Math.max(0, contentHeight() - gridHeight);
    }

    private void scrollTo(String id) {
        lines.stream().filter(line -> line.cells().stream().anyMatch(entry -> entry.id().equals(id))).findFirst().ifPresent(line -> {
            if (line.top() < scroll || line.top() + CELL > scroll + gridHeight) {
                scroll = Math.min(maxScroll(), Math.max(0, line.top() - CELL));
            }
        });
    }

    @Override
    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + height;
    }

    @Override
    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        EditorGui.popup(graphics, x, y, WIDTH, height);
        graphics.fill(x + PAD, y + PAD, x + WIDTH - PAD, y + PAD + SEARCH, EditorGui.FIELD_FILL);
        graphics.renderOutline(x + PAD, y + PAD, WIDTH - 2 * PAD, SEARCH, EditorGui.ACCENT);
        search.render(graphics, mouseX, mouseY, partialTick);
        if (search.getValue().isEmpty()) {
            graphics.drawString(font, EditorGui.text("icon_picker.search"), search.getX(), search.getY(), EditorGui.FAINT, false);
        }
        renderTabs(graphics, mouseX, mouseY);
        renderChips(graphics, mouseX, mouseY);
        IconCatalog.Entry underMouse = renderGrid(graphics, mouseX, mouseY);
        if (underMouse != hovered) {
            hovered = underMouse;
            onHover.accept(hovered == null ? null : hovered.id());
        }
        renderFooter(graphics);
    }

    private void renderTabs(GuiGraphics graphics, int mouseX, int mouseY) {
        tabHits.clear();
        int left = x + PAD;
        int top = tabsTop();
        for (IconCatalog.Tab each : IconCatalog.Tab.values()) {
            String text = tabLabel(each);
            int tabWidth = font.width(text) + 2 * TAB_PAD;
            boolean on = each == tab;
            boolean hot = mouseX >= left && mouseX < left + tabWidth && mouseY >= top && mouseY < top + TAB;
            if (on) {
                graphics.fill(left, top, left + tabWidth, top + TAB, EditorGui.ACCENT_SOFT);
            } else {
                graphics.renderOutline(left, top, tabWidth, TAB, hot ? EditorGui.FIELD_BORDER_HOVER : EditorGui.FIELD_BORDER);
            }
            graphics.drawString(font, text, left + TAB_PAD, top + 2, on ? EditorGui.ACCENT_INK : EditorGui.DIM, false);
            tabHits.add(new Hit(left, left + tabWidth, () -> chooseTab(each)));
            left += tabWidth + GAP;
        }
    }

    private String tabLabel(IconCatalog.Tab each) {
        String name = EditorGui.text("icon_picker.tab." + each.name().toLowerCase(Locale.ROOT)).getString();
        return each == IconCatalog.Tab.ITEMS ? name : name + " " + counts.get(each);
    }

    private void chooseTab(IconCatalog.Tab chosen) {
        tab = chosen;
        refilter();
    }

    private void renderChips(GuiGraphics graphics, int mouseX, int mouseY) {
        chipHits.clear();
        int top = chipsTop();
        int clipLeft = x + PAD;
        int clipRight = x + WIDTH - PAD;
        List<Line> labels = lines.stream().filter(line -> line.label().isPresent()).toList();
        if (labels.isEmpty() && tab != IconCatalog.Tab.SKILL) {
            Component note = EditorGui.text(tab == IconCatalog.Tab.CLASS ? "icon_picker.class_note" : "icon_picker.items_note");
            graphics.drawString(font, EditorGui.clip(font, note.getString(), clipRight - clipLeft), clipLeft, top + 2, EditorGui.FAINT, false);
            return;
        }
        if (labels.isEmpty()) {
            return;
        }
        Optional<IconCatalog.Family> active = visibleFamily();
        graphics.enableScissor(clipLeft, top, clipRight, top + CHIP);
        int left = clipLeft - chipScroll;
        for (Line line : labels) {
            IconCatalog.Family family = line.label().orElseThrow();
            String text = family.label().getString();
            int chipWidth = font.width(text) + 2 * CHIP_PAD;
            boolean on = active.equals(line.label());
            boolean hot = mouseX >= left && mouseX < left + chipWidth && mouseY >= top && mouseY < top + CHIP;
            if (on || hot) {
                graphics.fill(left, top, left + chipWidth, top + CHIP, on ? EditorGui.LINE : EditorGui.HOVER);
            }
            graphics.drawString(font, text, left + CHIP_PAD, top + 1, on ? 0xFFFFFFFF : EditorGui.DIM, false);
            int jumpTo = line.top();
            chipHits.add(new Hit(left, left + chipWidth, () -> scroll = Math.min(maxScroll(), jumpTo)));
            left += chipWidth + 2;
        }
        graphics.disableScissor();
    }

    private int chipsWidth() {
        return lines.stream().filter(line -> line.label().isPresent())
                .mapToInt(line -> font.width(line.label().orElseThrow().label()) + 2 * CHIP_PAD + 2).sum();
    }

    private Optional<IconCatalog.Family> visibleFamily() {
        Optional<IconCatalog.Family> family = Optional.empty();
        for (Line line : lines) {
            if (line.top() > scroll + LABEL) {
                break;
            }
            if (line.label().isPresent()) {
                family = line.label();
            }
        }
        return family;
    }

    private IconCatalog.Entry renderGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        int top = gridTop();
        int left = x + PAD;
        IconCatalog.Entry underMouse = null;
        if (shown.isEmpty()) {
            graphics.drawString(font, EditorGui.text("no_match"), left + 2, top + 4, EditorGui.FAINT, false);
            return null;
        }
        graphics.enableScissor(left, top, left + COLUMNS * CELL, top + gridHeight);
        int index = 0;
        for (Line line : lines) {
            int lineY = top + line.top() - scroll;
            boolean visible = lineY + line.height() > top && lineY < top + gridHeight;
            if (line.label().isPresent()) {
                if (visible) {
                    EditorGui.sectionLabel(graphics, font, line.label().get().label(), left + 1, lineY + 3);
                }
                continue;
            }
            for (int column = 0; column < line.cells().size(); column++, index++) {
                if (!visible) {
                    continue;
                }
                IconCatalog.Entry entry = line.cells().get(column);
                int cellX = left + column * CELL;
                boolean hot = mouseX >= cellX && mouseX < cellX + CELL - 2 && mouseY >= Math.max(top, lineY) && mouseY < Math.min(top + gridHeight, lineY + CELL - 2);
                if (hot) {
                    underMouse = entry;
                }
                renderCell(graphics, entry, cellX, lineY, hot, index == cursor);
            }
        }
        graphics.disableScissor();
        renderScrollbar(graphics, top);
        return underMouse;
    }

    private void renderCell(GuiGraphics graphics, IconCatalog.Entry entry, int cellX, int cellY, boolean hot, boolean focused) {
        int size = CELL - 2;
        graphics.fill(cellX, cellY, cellX + size, cellY + size, hot ? 0xFF151821 : EditorGui.FIELD_FILL);
        if (entry.id().equals(current) || focused) {
            graphics.renderOutline(cellX, cellY, size, size, EditorGui.ACCENT);
        } else if (hot) {
            graphics.renderOutline(cellX, cellY, size, size, EditorGui.FIELD_BORDER_HOVER);
        }
        IconPreview.draw(graphics, entry.id(), cellX + (size - ICON) / 2, cellY + (size - ICON) / 2, ICON);
    }

    private void renderScrollbar(GuiGraphics graphics, int top) {
        int total = contentHeight();
        if (total <= gridHeight) {
            return;
        }
        int barX = x + WIDTH - PAD - SCROLLBAR + 2;
        int thumb = Math.max(12, gridHeight * gridHeight / total);
        int thumbTop = top + (gridHeight - thumb) * scroll / Math.max(1, maxScroll());
        graphics.fill(barX, thumbTop, barX + SCROLLBAR, thumbTop + thumb, EditorGui.FIELD_BORDER_HOVER);
    }

    private void renderFooter(GuiGraphics graphics) {
        int top = footerTop();
        graphics.fill(x + PAD, top - GAP / 2, x + WIDTH - PAD, top - GAP / 2 + 1, EditorGui.FIELD_BORDER);
        IconCatalog.Entry focus = hovered != null ? hovered : cursor >= 0 && cursor < shown.size() ? shown.get(cursor)
                : IconCatalog.find(current).orElse(null);
        if (focus == null) {
            graphics.drawString(font, EditorGui.text("icon_picker.hover"), x + PAD, top + 5, EditorGui.FAINT, false);
            return;
        }
        int room = WIDTH - 2 * PAD;
        String name = EditorGui.clip(font, focus.label(), room);
        graphics.drawString(font, name, x + PAD, top + 5, EditorGui.TEXT, false);
        int idLeft = x + PAD + font.width(name) + GAP + 2;
        String id = EditorGui.clip(font, shortId(focus.id()), x + WIDTH - PAD - idLeft);
        graphics.drawString(font, id, x + WIDTH - PAD - font.width(id), top + 5, EditorGui.FAINT, false);
    }

    private static String shortId(String id) {
        String path = id.substring(id.lastIndexOf('/') + 1);
        return path.endsWith(".png") ? path.substring(0, path.length() - 4) : id;
    }

    @Override
    public boolean click(double mouseX, double mouseY) {
        if (mouseY >= tabsTop() && mouseY < tabsTop() + TAB) {
            return hit(tabHits, mouseX);
        }
        if (mouseY >= chipsTop() && mouseY < chipsTop() + CHIP) {
            return hit(chipHits, mouseX);
        }
        if (hovered != null) {
            onPick.accept(hovered.id());
            return true;
        }
        search.mouseClicked(mouseX, mouseY, 0);
        return false;
    }

    private static boolean hit(List<Hit> hits, double mouseX) {
        return hits.stream().filter(hit -> mouseX >= hit.left() && mouseX < hit.right()).findFirst().map(hit -> {
            hit.action().run();
            return true;
        }).orElse(false);
    }

    @Override
    public void scroll(double mouseX, double mouseY, double amount) {
        int step = (int) Math.signum(amount);
        if (mouseY >= chipsTop() && mouseY < chipsTop() + CHIP) {
            int room = WIDTH - 2 * PAD;
            chipScroll = Math.max(0, Math.min(Math.max(0, chipsWidth() - room), chipScroll - step * 30));
            return;
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll - step * CELL));
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        int step = switch (key) {
            case GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_DOWN -> COLUMNS;
            case GLFW.GLFW_KEY_UP -> -COLUMNS;
            default -> 0;
        };
        if (step != 0 && !shown.isEmpty() && (cursor >= 0 || step == COLUMNS)) {
            cursor = Math.max(0, Math.min(shown.size() - 1, cursor + step));
            scrollTo(shown.get(cursor).id());
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && cursor >= 0 && cursor < shown.size()) {
            onPick.accept(shown.get(cursor).id());
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            chooseTab(IconCatalog.Tab.values()[(tab.ordinal() + 1) % IconCatalog.Tab.values().length]);
            return true;
        }
        return search.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        return search.charTyped(typed, modifiers);
    }
}
