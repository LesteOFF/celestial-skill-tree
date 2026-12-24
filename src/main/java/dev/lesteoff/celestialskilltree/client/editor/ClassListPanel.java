package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.GuiText;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.EntryTemplates;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

final class ClassListPanel {
    private static final int MIN_WIDTH = 150;
    private static final int MAX_WIDTH = 175;
    private static final double WIDTH_SHARE = 0.22;
    private static final int PAD = 7;
    private static final int HEADER_HEIGHT = 18;
    private static final int HEADER_GAP = 4;
    private static final int ADD_SIZE = 16;
    private static final int ROW_HEIGHT = 20;
    private static final int SWATCH_SIZE = 6;
    private static final int SWATCH_OUTLINE = 0xCC060A0E;
    private static final int DIVIDER = EditorGui.LINE;
    private static final int SCROLLBAR = 3;
    private static final int SCROLL_TRACK = 0x00000000;
    private static final int SCROLL_THUMB = EditorGui.FIELD_BORDER_HOVER;
    private static final int TEXT_OFFSET = 6;
    private static final int SEARCH_HEIGHT = 14;
    private static final int MAX_MATCHES = 200;

    interface Host {
        EditorDocument document();

        Font font();

        void apply(EditorOperation operation, boolean structural);

        void focusOn(Vec2 position);

        void openMenu(List<ContextMenu.Item> items, double mouseX, double mouseY);

        void pick(Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label, int x,
                  int y, Consumer<String> onPick);

        void pickIcon(String current, Optional<String> classId, boolean previewOnNode, int x, int y, Consumer<String> onPick);

        void flash(Component text);

        void goToNode(String nodeId);

        <T extends AbstractWidget> T add(T widget);

        void remove(AbstractWidget widget);

        void focusWidget(GuiEventListener widget);

        void clearFocus();
    }

    private record RowData(String id, String name, int swatchColor, String icon, int count, Optional<Vec2> center) {
    }

    private record SkillRow(String id, String name, String icon, int swatchColor, String haystack) {
    }

    private final Host host;
    private IconButton addButton;
    private EditBox renameBox;
    private String renamingClassId;
    private EditableText renameOriginal;
    private EditorDocument cachedDocument;
    private int cachedVersion = -1;
    private List<RowData> rows = List.of();
    private List<SkillRow> skills = List.of();
    private List<SkillRow> matches = List.of();
    private EditBox searchBox;
    private int classCount;
    private int left;
    private int top;
    private int width;
    private int height;
    private boolean visible = true;
    private int scroll;

    ClassListPanel(Host host) {
        this.host = host;
    }

    static int widthFor(int screenWidth) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, (int) (screenWidth * WIDTH_SHARE)));
    }

    void init() {
        if (addButton != null) {
            host.remove(addButton);
        }
        addButton = host.add(IconButton.square(ADD_SIZE, EditorIcons.PLUS, EditorGui.text("class.new"), pressed -> createNewClass()));
        addButton.setTooltip(Tooltip.create(EditorGui.text("class.new")));
        String query = searchBox == null ? "" : searchBox.getValue();
        searchBox = host.add(new EditBox(host.font(), 0, 0, 10, SEARCH_HEIGHT - 4, EditorGui.text("skill_search")));
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setValue(query);
        searchBox.setResponder(text -> refilter());
        if (renameBox != null) {
            host.remove(renameBox);
            renameBox = null;
            renamingClassId = null;
            renameOriginal = null;
        }
        placeWidgets();
    }

    void bounds(int panelLeft, int panelTop, int panelWidth, int panelHeight, boolean shown) {
        left = panelLeft;
        top = panelTop;
        width = panelWidth;
        height = panelHeight;
        visible = shown;
        scroll = Math.min(scroll, maxScroll());
        placeWidgets();
    }

    int width() {
        return width;
    }

    boolean isVisible() {
        return visible;
    }

    boolean contains(double mouseX, double mouseY) {
        return visible && mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height;
    }

    boolean isRenaming() {
        return renameBox != null && renamingClassId != null;
    }

    boolean renameContains(double mouseX, double mouseY) {
        if (!isRenaming() || !renameBox.visible) {
            return false;
        }
        return mouseX >= renameBox.getX() - 3 && mouseX < renameBox.getX() + renameBox.getWidth() + 3
                && mouseY >= renameBox.getY() - 3 && mouseY < renameBox.getY() + renameBox.getHeight() + 3;
    }

    int rowCenterX() {
        return left + width / 2;
    }

    int firstRowCenterY() {
        return listTop() + ROW_HEIGHT / 2;
    }

    void scroll(double amount) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(amount) * ROW_HEIGHT));
        placeWidgets();
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!visible) {
            return;
        }
        sync();
        placeWidgets();
        EditorGui.panel(graphics, left, top, width, height);
        Font font = host.font();
        EditorGui.sectionLabel(graphics, font, EditorGui.text("classes"), left + PAD, top + PAD + 4);
        EditorGui.field(graphics, left + PAD, searchTop(), width - 2 * PAD, SEARCH_HEIGHT, false);
        if (searchBox.getValue().isEmpty() && !searchBox.isFocused()) {
            graphics.drawString(font, EditorGui.text("skill_search"), searchBox.getX(), searchBox.getY(), EditorGui.FAINT, false);
        }
        int dividerY = listTop() - 3;
        graphics.fill(left + PAD, dividerY, left + width - PAD, dividerY + 1, DIVIDER);

        int listTop = listTop();
        int listBottom = listBottom();
        if (listBottom <= listTop) {
            return;
        }
        graphics.enableScissor(left + PAD, listTop, left + width - PAD, listBottom);
        if (searching()) {
            renderMatches(graphics, font, mouseX, mouseY, listTop, listBottom);
            graphics.disableScissor();
            renderScrollbar(graphics);
            return;
        }
        for (int index = 0; index < rows.size(); index++) {
            int rowY = listTop + index * ROW_HEIGHT - scroll;
            if (rowY + ROW_HEIGHT <= listTop || rowY >= listBottom) {
                continue;
            }
            renderRow(graphics, font, rows.get(index), rowY, mouseX, mouseY, listTop, listBottom);
        }
        graphics.disableScissor();
        renderScrollbar(graphics);
    }

    private void renderRow(GuiGraphics graphics, Font font, RowData row, int rowY, int mouseX, int mouseY, int listTop, int listBottom) {
        boolean renamingRow = row.id() != null && row.id().equals(renamingClassId);
        boolean hovered = mouseX >= left + PAD && mouseX < left + width - PAD
                && mouseY >= Math.max(listTop, rowY) && mouseY < Math.min(listBottom, rowY + ROW_HEIGHT);
        if (renamingRow) {
            graphics.fill(left + PAD, rowY, left + width - PAD, rowY + ROW_HEIGHT, EditorGui.SELECTED_ROW);
        } else if (hovered) {
            graphics.fill(left + PAD, rowY, left + width - PAD, rowY + ROW_HEIGHT, EditorGui.HOVER_ROW);
        }

        int swatchX = left + PAD + 3;
        int swatchY = rowY + (ROW_HEIGHT - SWATCH_SIZE) / 2;
        graphics.fill(swatchX - 1, swatchY - 1, swatchX + SWATCH_SIZE + 1, swatchY + SWATCH_SIZE + 1, SWATCH_OUTLINE);
        graphics.fill(swatchX, swatchY, swatchX + SWATCH_SIZE, swatchY + SWATCH_SIZE, row.swatchColor());

        int iconX = left + PAD + 14;
        int iconY = rowY + (ROW_HEIGHT - EditorIcons.SIZE) / 2;
        if (row.id() != null) {
            IconPreview.draw(graphics, row.icon(), iconX, iconY, EditorIcons.SIZE);
        } else {
            EditorIcons.draw(graphics, EditorIcons.ui("loose"), iconX, iconY);
        }

        int nameX = iconX + EditorIcons.SIZE + 4;
        if (renamingRow && renameBox != null) {
            int boxWidth = renameWidth();
            EditorGui.field(graphics, nameX - 3, rowY + 2, boxWidth + 6, ROW_HEIGHT - 4, false);
            return;
        }

        int rightEdge = left + width - PAD - (hasScrollbar() ? SCROLLBAR + 4 : 3);
        String countText = Integer.toString(row.count());
        int countX = rightEdge - font.width(countText);
        graphics.drawString(font, countText, countX, rowY + TEXT_OFFSET, Palette.textDim(), false);

        int nameRoom = countX - 4 - nameX;
        if (nameRoom > 0) {
            String rawName = row.id() != null ? EditorGui.readable(row.name()).getString() : EditorGui.text("no_class").getString();
            String shown = EditorGui.clip(font, rawName, nameRoom);
            graphics.drawString(font, shown, nameX, rowY + TEXT_OFFSET, row.id() != null ? Palette.TEXT : Palette.textDim(), false);
        }
    }

    private void renderMatches(GuiGraphics graphics, Font font, int mouseX, int mouseY, int listTop, int listBottom) {
        if (matches.isEmpty()) {
            graphics.drawString(font, EditorGui.text("no_match"), left + PAD + 3, listTop + TEXT_OFFSET, EditorGui.FAINT, false);
            return;
        }
        for (int index = 0; index < matches.size(); index++) {
            int rowY = listTop + index * ROW_HEIGHT - scroll;
            if (rowY + ROW_HEIGHT <= listTop || rowY >= listBottom) {
                continue;
            }
            SkillRow skill = matches.get(index);
            boolean hovered = mouseX >= left + PAD && mouseX < left + width - PAD && mouseY >= Math.max(listTop, rowY)
                    && mouseY < Math.min(listBottom, rowY + ROW_HEIGHT);
            if (hovered) {
                graphics.fill(left + PAD, rowY, left + width - PAD, rowY + ROW_HEIGHT, EditorGui.HOVER_ROW);
            }
            int swatchY = rowY + (ROW_HEIGHT - SWATCH_SIZE) / 2;
            graphics.fill(left + PAD + 3, swatchY, left + PAD + 3 + SWATCH_SIZE, swatchY + SWATCH_SIZE, skill.swatchColor());
            int iconX = left + PAD + 14;
            IconPreview.draw(graphics, skill.icon(), iconX, rowY + (ROW_HEIGHT - EditorIcons.SIZE) / 2, EditorIcons.SIZE);
            int nameX = iconX + EditorIcons.SIZE + 4;
            int room = left + width - PAD - (hasScrollbar() ? SCROLLBAR + 4 : 3) - nameX;
            graphics.drawString(font, EditorGui.clip(font, skill.name(), room), nameX, rowY + TEXT_OFFSET, EditorGui.TEXT, false);
        }
    }

    private boolean searching() {
        return searchBox != null && !searchBox.getValue().isBlank();
    }

    private void refilter() {
        String query = GuiText.fold(searchBox.getValue().strip());
        matches = query.isEmpty() ? List.of() : skills.stream().filter(skill -> skill.haystack().contains(query)).limit(MAX_MATCHES).toList();
        scroll = 0;
        placeWidgets();
    }

    private void renderScrollbar(GuiGraphics graphics) {
        if (!hasScrollbar()) {
            return;
        }
        int trackTop = listTop();
        int trackHeight = visibleHeight();
        int total = contentHeight();
        int barX = left + width - PAD / 2 - SCROLLBAR;
        int thumb = Math.max(12, trackHeight * trackHeight / total);
        int max = maxScroll();
        int thumbY = max == 0 ? trackTop : trackTop + (trackHeight - thumb) * scroll / max;
        graphics.fill(barX, trackTop, barX + SCROLLBAR, trackTop + trackHeight, SCROLL_TRACK);
        graphics.fill(barX, thumbY, barX + SCROLLBAR, thumbY + thumb, SCROLL_THUMB);
    }

    boolean click(double mouseX, double mouseY, int button) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        sync();
        int topEdge = listTop();
        int bottomEdge = listBottom();
        if (mouseY < topEdge || mouseY >= bottomEdge) {
            return true;
        }
        int index = (int) Math.floor((mouseY - topEdge + scroll) / ROW_HEIGHT);
        if (searching()) {
            if (index >= 0 && index < matches.size() && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                host.goToNode(matches.get(index).id());
            }
            return true;
        }
        if (index < 0 || index >= rows.size()) {
            return true;
        }
        RowData row = rows.get(index);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            row.center().ifPresent(host::focusOn);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && row.id() != null) {
            openClassMenu(row, index, (int) mouseX, (int) mouseY);
            return true;
        }
        return true;
    }

    boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!isRenaming()) {
            return false;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            commitRename();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            cancelRename();
            return true;
        }
        renameBox.keyPressed(key, scanCode, modifiers);
        return true;
    }

    boolean charTyped(char typed, int modifiers) {
        if (!isRenaming()) {
            return false;
        }
        return renameBox.charTyped(typed, modifiers);
    }

    void commitRename() {
        if (!isRenaming()) {
            return;
        }
        String trimmed = renameBox.getValue().trim();
        String targetId = renamingClassId;
        String original = renameOriginal.shown();
        stopRename();
        if (!trimmed.isEmpty() && !trimmed.equals(original)) {
            host.apply(new EditorOperation.SetClassField(targetId, "name", new JsonPrimitive(trimmed)), true);
        }
    }

    void cancelRename() {
        stopRename();
    }

    private void stopRename() {
        if (renameBox != null) {
            host.remove(renameBox);
            renameBox = null;
        }
        renamingClassId = null;
        renameOriginal = null;
        host.clearFocus();
    }

    private void startRename(RowData row) {
        stopRename();
        renamingClassId = row.id();
        renameOriginal = EditableText.of(row.name());
        renameBox = new EditBox(host.font(), 0, 0, renameWidth(), ROW_HEIGHT - 6, EditorGui.text("class.rename"));
        renameBox.setBordered(false);
        renameBox.setMaxLength(GraphParser.MAX_TEXT);
        renameBox.setValue(renameOriginal.shown());
        renameBox.moveCursorToEnd(false);
        renameBox.setHighlightPos(0);
        renameBox.setFocused(true);
        host.add(renameBox);
        host.focusWidget(renameBox);
        scrollToRow(row.id());
        placeWidgets();
    }

    private void scrollToRow(String classId) {
        for (int index = 0; index < rows.size(); index++) {
            if (classId.equals(rows.get(index).id())) {
                int rowTop = index * ROW_HEIGHT;
                int rowBottom = rowTop + ROW_HEIGHT;
                if (rowTop < scroll) {
                    scroll = rowTop;
                } else if (rowBottom > scroll + visibleHeight()) {
                    scroll = Math.min(maxScroll(), rowBottom - visibleHeight());
                }
                return;
            }
        }
    }

    private void openClassMenu(RowData row, int index, int mouseX, int mouseY) {
        List<ContextMenu.Item> items = new ArrayList<>();
        items.add(new ContextMenu.Item(EditorIcons.PLUS, EditorGui.text("class.new"), this::createNewClass));
        items.add(new ContextMenu.Item(EditorIcons.field("name").orElse(EditorIcons.PLUS),
                EditorGui.text("class.rename"), () -> startRename(row)));
        items.add(new ContextMenu.Item(EditorIcons.ui("appearance"),
                EditorGui.text("class.color"), () -> pickColor(row.id(), mouseX, mouseY)));
        items.add(new ContextMenu.Item(EditorIcons.field("icon").orElse(EditorIcons.PLUS),
                EditorGui.text("class.icon"), () -> pickIcon(row, mouseX, mouseY)));
        if (index > 0) {
            items.add(new ContextMenu.Item(EditorIcons.UP,
                    EditorGui.text("class.move_up"), () -> host.apply(new EditorOperation.ReorderClass(row.id(), -1), true)));
        }
        if (index < classCount - 1) {
            items.add(new ContextMenu.Item(EditorIcons.DOWN,
                    EditorGui.text("class.move_down"), () -> host.apply(new EditorOperation.ReorderClass(row.id(), 1), true)));
        }
        items.add(new ContextMenu.Item(EditorIcons.field("id").orElse(EditorIcons.PLUS),
                EditorGui.text("menu.copy_id"), () -> copyId(row.id())));
        items.add(new ContextMenu.Item(EditorIcons.TRASH,
                EditorGui.text("class.delete"), () -> deleteClass(row, mouseX, mouseY)));
        host.openMenu(items, mouseX, mouseY);
    }

    private void createNewClass() {
        HandTree tree = HandTreeOperations.tree(host.document()).orElse(HandTree.EMPTY);
        host.apply(new EditorOperation.AddClass(EntryTemplates.newClass(tree, EditorGui.text("default_name.class").getString())), true);
        sync();
        scroll = maxScroll();
        placeWidgets();
    }

    private void pickColor(String classId, int anchorX, int anchorY) {
        host.pick(EditorGui.text("class.color"), Choices.PALETTE, false, HexColor::swatch, Function.identity(), anchorX, anchorY,
                picked -> HexColor.parse(picked).ifPresent(color ->
                        host.apply(new EditorOperation.SetClassField(classId, "color", new JsonPrimitive(color)), true)));
    }

    private void pickIcon(RowData row, int anchorX, int anchorY) {
        host.pickIcon(row.icon(), Optional.of(row.id()), false, anchorX, anchorY,
                picked -> host.apply(new EditorOperation.SetClassField(row.id(), "icon", new JsonPrimitive(picked)), true));
    }

    private void copyId(String classId) {
        Minecraft.getInstance().keyboardHandler.setClipboard(classId);
        host.flash(EditorGui.text("copied_id", classId));
    }

    private void deleteClass(RowData row, int anchorX, int anchorY) {
        if (row.count() == 0) {
            host.apply(new EditorOperation.RemoveClass(row.id(), Optional.empty()), true);
            return;
        }
        EditorDocument document = host.document();
        List<String> targets = rows.stream()
                .map(RowData::id)
                .filter(id -> id != null && !id.equals(row.id()))
                .toList();
        host.pick(EditorGui.text("class.move_nodes_to"), targets, true,
                IconPreview.of(EffectSchema.Kind.CLASS, document),
                raw -> Labels.of(EffectSchema.Kind.CLASS, raw, document),
                anchorX, anchorY,
                picked -> host.apply(new EditorOperation.RemoveClass(row.id(), picked.isEmpty() ? Optional.empty() : Optional.of(picked)), true));
    }

    private void sync() {
        EditorDocument document = host.document();
        if (document == cachedDocument && document.version() == cachedVersion) {
            return;
        }
        cachedDocument = document;
        cachedVersion = document.version();
        HandTree tree = HandTreeOperations.tree(document).orElse(HandTree.EMPTY);
        Map<String, List<Vec2>> positions = new HashMap<>();
        List<Vec2> classlessPositions = new ArrayList<>();
        for (HandTree.HandNode node : tree.nodes()) {
            if (node.classId().isPresent()) {
                positions.computeIfAbsent(node.classId().get(), unused -> new ArrayList<>()).add(node.position());
            } else {
                classlessPositions.add(node.position());
            }
        }
        Map<String, Integer> colors = new HashMap<>();
        tree.classes().forEach(handClass -> colors.put(handClass.id(), handClass.color() | 0xFF000000));
        skills = tree.nodes().stream().map(node -> {
            String name = EditorGui.readable(node.name()).getString();
            int color = node.classId().map(colors::get).orElse(Palette.TEXT_DIM | 0xFF000000);
            return new SkillRow(node.id(), name, node.icon(), color, GuiText.fold(name + " " + node.id()));
        }).sorted(Comparator.comparing(SkillRow::name, String.CASE_INSENSITIVE_ORDER)).toList();
        if (searching()) {
            refilter();
        }
        List<RowData> built = new ArrayList<>(tree.classes().size() + 1);
        for (HandTree.HandClass handClass : tree.classes()) {
            List<Vec2> pts = positions.getOrDefault(handClass.id(), List.of());
            built.add(new RowData(handClass.id(), handClass.name(), handClass.color() | 0xFF000000, handClass.icon(), pts.size(), centroid(pts)));
        }
        classCount = tree.classes().size();
        built.add(new RowData(null, "", Palette.TEXT_DIM | 0xFF000000, "", classlessPositions.size(), centroid(classlessPositions)));
        rows = List.copyOf(built);
        scroll = Math.min(scroll, maxScroll());
        if (renamingClassId != null && tree.classes().stream().noneMatch(c -> c.id().equals(renamingClassId))) {
            stopRename();
        }
    }

    private static Optional<Vec2> centroid(List<Vec2> points) {
        if (points.isEmpty()) {
            return Optional.empty();
        }
        double sumX = 0;
        double sumY = 0;
        for (Vec2 point : points) {
            sumX += point.x();
            sumY += point.y();
        }
        return Optional.of(new Vec2(sumX / points.size(), sumY / points.size()));
    }

    private void placeWidgets() {
        if (searchBox != null) {
            searchBox.setX(left + PAD + 4);
            searchBox.setY(searchTop() + 3);
            searchBox.setWidth(width - 2 * PAD - 8);
            searchBox.visible = visible;
        }
        if (addButton != null) {
            addButton.setX(left + width - PAD - ADD_SIZE);
            addButton.setY(top + PAD);
            addButton.visible = visible;
        }
        if (renameBox != null && renamingClassId != null) {
            int rowIndex = -1;
            for (int index = 0; index < rows.size(); index++) {
                if (renamingClassId.equals(rows.get(index).id())) {
                    rowIndex = index;
                    break;
                }
            }
            if (rowIndex < 0) {
                renameBox.visible = false;
                return;
            }
            int rowY = listTop() + rowIndex * ROW_HEIGHT - scroll;
            boolean inside = visible && rowY >= listTop() && rowY + ROW_HEIGHT <= listBottom();
            renameBox.setX(left + PAD + 14 + EditorIcons.SIZE + 4);
            renameBox.setY(rowY + 6);
            renameBox.setWidth(renameWidth());
            renameBox.visible = inside;
        }
    }

    private int renameWidth() {
        return Math.max(20, width - 2 * PAD - 14 - EditorIcons.SIZE - 4 - (hasScrollbar() ? SCROLLBAR + 6 : 6));
    }

    private int searchTop() {
        return top + PAD + HEADER_HEIGHT;
    }

    private int listTop() {
        return searchTop() + SEARCH_HEIGHT + HEADER_GAP + 2;
    }

    private int listBottom() {
        return top + height - PAD;
    }

    private int visibleHeight() {
        return Math.max(0, listBottom() - listTop());
    }

    private int contentHeight() {
        return (searching() ? matches.size() : rows.size()) * ROW_HEIGHT;
    }

    private boolean hasScrollbar() {
        return contentHeight() > visibleHeight();
    }

    private int maxScroll() {
        return Math.max(0, contentHeight() - visibleHeight());
    }
}
