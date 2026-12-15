package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

final class ReportPanel {
    private static final int PAD = 7;
    private static final int LINE = 18;
    private static final int TEXT_LEFT = EditorIcons.SIZE + 6;
    private static final int PLACE_GAP = 8;
    private static final int TOOLTIP_WIDTH = 320;

    enum Level { ERROR, WARNING, INFO }

    record Line(Level level, Component place, Component text, String target) {
    }

    private final Consumer<Line> onClick;
    private List<Line> lines = List.of();
    private long errors;
    private boolean open;
    private int scroll;
    private int left;
    private int top;
    private int width;
    private int maxRows = 5;

    ReportPanel(Consumer<Line> onClick) {
        this.onClick = onClick;
    }

    boolean isOpen() {
        return open;
    }

    void toggle() {
        open = !open;
    }

    void show() {
        open = true;
        scroll = 0;
    }

    List<Line> lines() {
        return lines;
    }

    long errors() {
        return errors;
    }

    void lines(List<Line> shown) {
        lines = shown;
        errors = lines.stream().filter(line -> line.level() == Level.ERROR).count();
        scroll = Math.min(scroll, Math.max(0, lines.size() - visibleRows()));
    }

    int height() {
        return 2 * PAD + EditorGui.ROW + visibleRows() * LINE;
    }

    void bounds(int panelLeft, int panelBottom, int panelWidth, int rows) {
        maxRows = rows;
        left = panelLeft;
        top = panelBottom - height();
        width = panelWidth;
    }

    boolean contains(double mouseX, double mouseY) {
        return open && mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height();
    }

    private int visibleRows() {
        return Math.max(1, Math.min(maxRows, lines.size()));
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (!open) {
            return;
        }
        EditorGui.panel(graphics, left, top, width, height());
        if (lines.isEmpty()) {
            EditorIcons.draw(graphics, EditorIcons.ui("ok"), left + width - PAD - EditorIcons.SIZE, top + PAD - 4);
        }
        Component title = lines.isEmpty() ? EditorGui.text("report.clean") : EditorGui.text("report.title", errors, lines.size() - errors);
        graphics.drawString(font, title, left + PAD, top + PAD, lines.isEmpty() ? Palette.GAIN : errors > 0 ? EditorGui.ERROR : Palette.GOLD, true);
        if (lines.stream().anyMatch(line -> line.target() != null)) {
            Component hint = EditorGui.text("report.click");
            graphics.drawString(font, hint, left + width - PAD - font.width(hint), top + PAD, Palette.textDim(), false);
        }
        int listTop = top + PAD + EditorGui.ROW;
        for (int row = 0; row < visibleRows() && scroll + row < lines.size(); row++) {
            renderLine(graphics, font, lines.get(scroll + row), listTop + row * LINE, mouseX, mouseY);
        }
    }

    private void renderLine(GuiGraphics graphics, Font font, Line line, int y, int mouseX, int mouseY) {
        boolean hovered = mouseX >= left + PAD && mouseX < left + width - PAD && mouseY >= y && mouseY < y + LINE;
        if (hovered && line.target() != null) {
            graphics.fill(left + PAD, y, left + width - PAD, y + LINE, EditorGui.HOVER_ROW);
        }
        int color = switch (line.level()) {
            case ERROR -> EditorGui.ERROR;
            case WARNING -> Palette.GOLD;
            case INFO -> Palette.textDim();
        };
        int x = left + PAD + 2;
        EditorIcons.draw(graphics, EditorIcons.ui(line.level() == Level.ERROR ? "error" : line.level() == Level.WARNING ? "warning" : "more"), x, y + 1);
        int textX = x + TEXT_LEFT;
        int right = left + width - PAD - 2;
        String place = font.plainSubstrByWidth(line.place().getString(), (right - textX) / 2);
        graphics.drawString(font, place, textX, y + 5, Palette.TEXT, false);
        int messageX = place.isEmpty() ? textX : textX + font.width(place) + PLACE_GAP;
        String message = line.text().getString();
        graphics.drawString(font, font.plainSubstrByWidth(message, right - messageX), messageX, y + 5, color, false);
        boolean cut = !place.equals(line.place().getString()) || font.width(message) > right - messageX;
        if (hovered && cut) {
            Component full = line.place().copy().append("  ").append(line.text());
            graphics.renderTooltip(font, font.split(full, TOOLTIP_WIDTH), mouseX, mouseY);
        }
    }

    boolean click(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        int row = (int) Math.floor((mouseY - top - PAD - EditorGui.ROW) / LINE);
        if (row >= 0 && row < visibleRows() && scroll + row < lines.size()) {
            onClick.accept(lines.get(scroll + row));
        }
        return true;
    }

    void scroll(double amount) {
        scroll = Math.max(0, Math.min(Math.max(0, lines.size() - visibleRows()), scroll - (int) Math.signum(amount)));
    }
}
