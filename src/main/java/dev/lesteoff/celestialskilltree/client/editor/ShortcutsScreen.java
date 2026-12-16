package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.SkillButton;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class ShortcutsScreen extends Screen {
    private static final int MAX_PANEL_WIDTH = 580;
    private static final int MIN_PANEL_WIDTH = 280;
    private static final int PAD = 14;
    private static final int COL_GAP = 16;
    private static final int TITLE_GAP = 10;
    private static final int HEADER_GAP = 7;
    private static final int ROW_GAP = 4;
    private static final int KEY_HEIGHT = 13;
    private static final int KEY_PAD_X = 4;
    private static final int DESC_GAP = 6;
    private static final int FOOTER_GAP = 10;
    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 20;

    private record Entry(String key, String desc) {
    }

    private record Row(String keyText, int badgeWidth, List<FormattedCharSequence> descLines, int height) {
    }

    private record Column(Component header, List<Row> rows, int x, int descX, int height) {
    }

    private static final List<Entry> VIEW_ENTRIES = List.of(
            entry("view.zoom"),
            entry("view.pan"),
            entry("view.focus"),
            entry("view.inspect"),
            entry("view.help")
    );

    private static final List<Entry> EDIT_ENTRIES = List.of(
            entry("edit.drag"),
            entry("edit.box"),
            entry("edit.select"),
            entry("edit.nudge"),
            entry("edit.clipboard"),
            entry("edit.history"),
            entry("edit.delete"),
            entry("edit.tools"),
            entry("edit.menu")
    );

    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int columnsTop;
    private Column leftColumn;
    private Column rightColumn;
    private final GuideCard guide = new GuideCard();

    public ShortcutsScreen(Screen parent) {
        super(EditorGui.text("shortcuts.title"));
        this.parent = parent;
    }

    private static Entry entry(String id) {
        return new Entry("shortcuts." + id + ".key", "shortcuts." + id + ".desc");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        font = EditorFonts.font();
        clearWidgets();
        panelWidth = Math.min(MAX_PANEL_WIDTH, Math.max(MIN_PANEL_WIDTH, width - 2 * EditorGui.EDGE));
        int innerWidth = panelWidth - 2 * PAD;
        int colWidth = (innerWidth - COL_GAP) / 2;
        Column measuredLeft = measureColumn("shortcuts.col.view", VIEW_ENTRIES, 0, colWidth);
        Column measuredRight = measureColumn("shortcuts.col.edit", EDIT_ENTRIES, 0, colWidth);
        int bodyHeight = Math.max(measuredLeft.height(), measuredRight.height());
        guide.place(font, 0, 0, colWidth, COL_GAP);
        panelHeight = 2 * PAD + font.lineHeight + TITLE_GAP + guide.height() + bodyHeight + FOOTER_GAP + BUTTON_HEIGHT;
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        int guideTop = panelTop + PAD + font.lineHeight + TITLE_GAP;
        guide.place(font, panelLeft + PAD, guideTop, colWidth, COL_GAP);
        columnsTop = guideTop + guide.height();

        int leftX = panelLeft + PAD;
        int rightX = leftX + colWidth + COL_GAP;
        leftColumn = new Column(measuredLeft.header(), measuredLeft.rows(), leftX, leftX + measuredLeft.descX(), measuredLeft.height());
        rightColumn = new Column(measuredRight.header(), measuredRight.rows(), rightX, rightX + measuredRight.descX(), measuredRight.height());

        int buttonX = panelLeft + panelWidth - PAD - BUTTON_WIDTH;
        int buttonY = panelTop + panelHeight - PAD - BUTTON_HEIGHT;
        addRenderableWidget(new SkillButton(buttonX, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT,
                EditorGui.text("shortcuts.close"), pressed -> onClose(), SkillButton.PLAIN));
    }

    private Column measureColumn(String headerKey, List<Entry> entries, int colX, int colWidth) {
        int maxBadge = entries.stream()
                .mapToInt(item -> font.width(EditorGui.text(item.key()).getString()) + 2 * KEY_PAD_X)
                .max()
                .orElse(0);
        int badgeColumn = Math.min(maxBadge, (int) (colWidth * 0.54));
        int descOffset = badgeColumn + DESC_GAP;
        int descWidth = Math.max(40, colWidth - descOffset);
        List<Row> rows = new ArrayList<>(entries.size());
        int rowsHeight = 0;
        for (Entry item : entries) {
            String rawKey = EditorGui.text(item.key()).getString();
            String keyText = EditorGui.clip(font, rawKey, Math.max(0, badgeColumn - 2 * KEY_PAD_X));
            int badgeWidth = font.width(keyText) + 2 * KEY_PAD_X;
            List<FormattedCharSequence> descLines = font.split(EditorGui.text(item.desc()), descWidth);
            int rowHeight = Math.max(KEY_HEIGHT, descLines.size() * font.lineHeight);
            rows.add(new Row(keyText, badgeWidth, descLines, rowHeight));
            rowsHeight += rowHeight + ROW_GAP;
        }
        int totalHeight = font.lineHeight + HEADER_GAP + (rows.isEmpty() ? 0 : rowsHeight - ROW_GAP);
        return new Column(EditorGui.text(headerKey), rows, colX, descOffset, totalHeight);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        BackgroundRenderer.render(graphics, width, height, 0, 0, Util.getMillis() / 1000.0);
        EditorGui.popup(graphics, panelLeft, panelTop, panelWidth, panelHeight);
        graphics.drawString(font, title, panelLeft + PAD, panelTop + PAD, Palette.GOLD, false);
        guide.render(graphics, font);
        renderColumn(graphics, leftColumn);
        renderColumn(graphics, rightColumn);
    }

    private void renderColumn(GuiGraphics graphics, Column column) {
        if (column == null) {
            return;
        }
        graphics.drawString(font, column.header(), column.x(), columnsTop, Palette.HEADING, false);
        int y = columnsTop + font.lineHeight + HEADER_GAP;
        for (Row row : column.rows()) {
            EditorGui.field(graphics, column.x(), y, row.badgeWidth(), KEY_HEIGHT, false);
            int textOffset = (KEY_HEIGHT - font.lineHeight) / 2 + 1;
            graphics.drawString(font, row.keyText(), column.x() + KEY_PAD_X, y + textOffset, Palette.GOLD, false);
            int lineY = y + textOffset;
            for (FormattedCharSequence line : row.descLines()) {
                graphics.drawString(font, line, column.descX(), lineY, Palette.TEXT, false);
                lineY += font.lineHeight;
            }
            y += row.height() + ROW_GAP;
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_F1) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
