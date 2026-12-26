package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

final class PaperStyle {
    static final int INK = 0xFF38271A;
    static final int DIM = 0xFF6A5136;
    static final int ACCENT = 0xFF8A2F1C;
    static final int PAPER = 0xFFEADFBE;
    static final int LINE = 10;
    static final int BIG_LETTERS = 2;
    static final List<Integer> FURY = List.of(0xFFA78BFF, 0xFFFFC94A, 0xFFFF8A3C);
    static final List<Integer> EXPERIENCE = List.of(0xFF6D49B8);
    static final int GAUGE_HEIGHT = 5;
    private static final int SHADE_BEHIND = 0x8C08060A;
    private static final int COVER = 0xFF3A2014;
    private static final int COVER_EDGE = 0xFF5D3825;
    private static final int PAGE_EDGES = 0xFFC9B888;
    private static final int FOLD = 0xFF4A3015;
    private static final int FOLD_WIDTH = 9;
    private static final int RULE = 0xFFA08A5C;
    private static final int TROUGH = 0xFFB9A67C;
    private static final int BUTTON = 0xFFDDCD9F;
    private static final int BUTTON_LIT = 0xFFD3C08D;
    private static final int BUTTON_EDGE = 0xFF8D7447;
    private static final int STRONG = 0xFF6F2A1A;
    private static final int STRONG_LIT = 0xFF8D3A25;
    private static final int STRONG_INK = 0xFFF6EDD2;
    private static final int LETTERS = 8;
    private static final int LABEL_PAD = 6;

    enum Icon {
        LENS(".###...", "#...#..", "#...#..", "#...#..", ".###...", "....##.", ".....##"),
        LEFT("..#", ".##", "###", ".##", "..#"),
        RIGHT("#..", "##.", "###", "##.", "#.."),
        STAR("...#...", "...#...", "#######", ".#####.", ".##.##.", "#.....#");

        private final String[] rows;

        Icon(String... rows) {
            this.rows = rows;
        }

        void draw(GuiGraphics graphics, int left, int top, int color) {
            for (int row = 0; row < rows.length; row++) {
                for (int column = 0; column < rows[row].length(); column++) {
                    if (rows[row].charAt(column) == '#') {
                        graphics.fill(left + column, top + row, left + column + 1, top + row + 1, color);
                    }
                }
            }
        }
    }

    private PaperStyle() {
    }

    static void book(GuiGraphics graphics, int left, int top, int width, int height) {
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), SHADE_BEHIND);
        graphics.fill(left, top, left + width, top + height, COVER);
        graphics.renderOutline(left + 1, top + 1, width - 2, height - 2, COVER_EDGE);
        graphics.fill(left + 5, top + 5, left + width - 5, top + height - 4, PAGE_EDGES);
        graphics.fill(left + 7, top + 5, left + width - 7, top + height - 6, PAPER);
        int middle = left + width / 2;
        for (int i = 0; i < FOLD_WIDTH; i++) {
            int shade = Ink.faint(FOLD, 0.16 - i * 0.017);
            graphics.fill(middle - 1 - i, top + 5, middle - i, top + height - 6, shade);
            graphics.fill(middle + i, top + 5, middle + i + 1, top + height - 6, shade);
        }
    }

    static void frame(GuiGraphics graphics, int left, int top, int width, int height) {
        graphics.renderOutline(left, top, width, height, RULE);
    }

    static void text(GuiGraphics graphics, Font font, Component text, int left, int top, int color) {
        graphics.drawString(font, text, left, top, color, false);
    }

    static void textEndingAt(GuiGraphics graphics, Font font, Component text, int right, int top, int color) {
        text(graphics, font, text, right - font.width(text), top, color);
    }

    static void centered(GuiGraphics graphics, Font font, Component text, int center, int top, int width, int color) {
        FormattedCharSequence fitted = GuiText.fitted(font, text, width);
        graphics.drawString(font, fitted, center - font.width(fitted) / 2, top, color, false);
    }

    static void title(GuiGraphics graphics, Font font, Component text, int left, int top, int width) {
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(BIG_LETTERS, BIG_LETTERS, 1);
        graphics.drawString(font, GuiText.fitted(font, text, width / BIG_LETTERS), 0, 0, INK, false);
        graphics.pose().popPose();
    }

    static void gauge(GuiGraphics graphics, int left, int top, int width, double share, List<Integer> colors) {
        graphics.fill(left, top, left + width, top + GAUGE_HEIGHT, TROUGH);
        int parts = colors.size();
        for (int part = 0; part < parts; part++) {
            int from = left + 1 + part * (width - 1) / parts;
            int room = (width - 1) / parts - 1;
            graphics.fill(from, top + 1, from + (int) Math.round(room * Math.clamp(share * parts - part, 0, 1)), top + GAUGE_HEIGHT - 1, colors.get(part));
        }
    }

    static void plain(GuiGraphics graphics, PaperButton button, boolean lit) {
        if (button.active) {
            graphics.fill(button.getX(), button.getY(), button.getRight(), button.getBottom(), lit ? BUTTON_LIT : BUTTON);
            graphics.renderOutline(button.getX(), button.getY(), button.getWidth(), button.getHeight(), BUTTON_EDGE);
        }
        label(graphics, button, button.active ? INK : DIM);
    }

    static void strong(GuiGraphics graphics, PaperButton button, boolean lit) {
        if (button.active) {
            graphics.fill(button.getX(), button.getY(), button.getRight(), button.getBottom(), lit ? STRONG_LIT : STRONG);
        }
        label(graphics, button, button.active ? STRONG_INK : DIM);
    }

    static void tab(GuiGraphics graphics, PaperButton button, boolean lit, boolean chosen) {
        label(graphics, button, chosen ? ACCENT : lit ? INK : DIM);
        if (chosen) {
            int letters = Math.min(button.getWidth(), Minecraft.getInstance().font.width(button.getMessage()));
            int left = button.getX() + (button.getWidth() - letters) / 2;
            graphics.fill(left, button.getBottom() - 2, left + letters, button.getBottom() - 1, ACCENT);
        }
    }

    static void arrow(GuiGraphics graphics, PaperButton button, boolean lit, Icon icon) {
        icon.draw(graphics, button.getX() + 5, button.getY() + 4, lit ? ACCENT : INK);
    }

    static void rule(GuiGraphics graphics, int left, int right, int top, boolean lit) {
        graphics.fill(left, top, right, top + 1, lit ? INK : RULE);
    }

    private static void label(GuiGraphics graphics, PaperButton button, int color) {
        centered(graphics, Minecraft.getInstance().font, button.getMessage(), button.getX() + button.getWidth() / 2,
                button.getY() + (button.getHeight() - LETTERS + 1) / 2, Math.max(1, button.getWidth() - LABEL_PAD + 4), color);
    }
}
