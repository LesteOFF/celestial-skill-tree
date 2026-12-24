package dev.lesteoff.celestialskilltree.client.editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.IntSupplier;

public final class EditorTour {
    public static final int WIDTH = 170;
    private static final int PAD = 7;
    private static final int LINE = 10;
    private static final int GAP = 8;

    public record Stop(Component text, IntSupplier x, IntSupplier y) {
    }

    @FunctionalInterface
    public interface Backdrop {
        void draw(GuiGraphics graphics, int left, int top, int width, int height);
    }

    private record Area(int left, int top, int right, int bottom) {
        boolean contains(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }

    private final List<Stop> stops;
    private final Backdrop backdrop;
    private final Runnable onDone;
    private int index;
    private Area box = new Area(0, 0, 0, 0);
    private Area nextButton = box;
    private Area skipButton = box;

    public EditorTour(List<Stop> stops, Backdrop backdrop, Runnable onDone) {
        this.stops = stops;
        this.backdrop = backdrop;
        this.onDone = onDone;
    }

    public void render(GuiGraphics graphics, Font font, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        Stop stop = stops.get(index);
        List<FormattedCharSequence> lines = font.split(stop.text(), WIDTH - 2 * PAD);
        int height = 2 * PAD + lines.size() * LINE + GAP + font.lineHeight;
        int left = Math.max(EditorGui.EDGE, Math.min(stop.x().getAsInt(), screenWidth - WIDTH - EditorGui.EDGE));
        int top = Math.max(EditorGui.EDGE, Math.min(stop.y().getAsInt(), screenHeight - height - EditorGui.EDGE));
        box = new Area(left, top, left + WIDTH, top + height);
        backdrop.draw(graphics, left, top, WIDTH, height);
        int lineY = top + PAD;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, left + PAD, lineY, EditorGui.TEXT, false);
            lineY += LINE;
        }
        int footerY = lineY + GAP - 2;
        graphics.drawString(font, EditorGui.text("tour.count", index + 1, stops.size()), left + PAD, footerY, EditorGui.FAINT, false);
        Component nextLabel = EditorGui.text(index == stops.size() - 1 ? "tour.done" : "tour.next");
        int nextLeft = left + WIDTH - PAD - font.width(nextLabel);
        nextButton = new Area(nextLeft - 2, footerY - 2, left + WIDTH - PAD + 2, footerY + font.lineHeight);
        graphics.drawString(font, nextLabel, nextLeft, footerY, nextButton.contains(mouseX, mouseY) ? EditorGui.TEXT : EditorGui.ACCENT_INK, false);
        Component skipLabel = EditorGui.text("tour.skip");
        int skipLeft = nextLeft - GAP - font.width(skipLabel);
        skipButton = new Area(skipLeft - 2, footerY - 2, nextLeft - GAP + 2, footerY + font.lineHeight);
        if (index < stops.size() - 1) {
            graphics.drawString(font, skipLabel, skipLeft, footerY, skipButton.contains(mouseX, mouseY) ? EditorGui.TEXT : EditorGui.DIM, false);
        }
    }

    public void next() {
        index++;
        if (index >= stops.size()) {
            onDone.run();
        }
    }

    public boolean click(double mouseX, double mouseY) {
        if (nextButton.contains(mouseX, mouseY)) {
            next();
            return true;
        }
        if (index < stops.size() - 1 && skipButton.contains(mouseX, mouseY)) {
            onDone.run();
            return true;
        }
        return box.contains(mouseX, mouseY);
    }
}
