package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.screen.SoulPortraits.Look;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;

final class PortraitPainter {
    static final DoubleUnaryOperator NO_TOP = x -> Double.NEGATIVE_INFINITY;
    static final DoubleUnaryOperator NO_BOTTOM = x -> Double.POSITIVE_INFINITY;
    private static final int WATER_SHADE = 0xFF2A1B57;
    private static final int SUNKEN_FILL = 0xFF140E24;
    private static final int SUNKEN_RIM = 0xFF7D74A6;
    private static final int DRY_RIM = 0xFFA79FCB;
    private static final int RIM_STEPS = 8;
    private static final double SMALLEST_SHARE = 0.02;

    record Box(int width, int height) {
    }

    record Figure(String species, Box box, double left, double top, double width, double height) {
        static Optional<Figure> standing(String species, Box box, double centerX, double floor, double size) {
            return SoulPortraits.of(species, Look.NATURAL, box.width(), box.height()).map(portrait -> new Figure(species, box,
                    centerX - portrait.width() * size / 2, floor - portrait.height() * size, portrait.width() * size, portrait.height() * size));
        }

        Figure lowered(double distance) {
            return new Figure(species, box, left, top + distance, width, height);
        }
    }

    record Cut(DoubleUnaryOperator top, DoubleUnaryOperator bottom) {
        static final Cut NONE = new Cut(NO_TOP, NO_BOTTOM);

        Cut above(DoubleUnaryOperator line) {
            return new Cut(top, x -> Math.min(bottom.applyAsDouble(x), line.applyAsDouble(x)));
        }

        Cut below(DoubleUnaryOperator line) {
            return new Cut(x -> Math.max(top.applyAsDouble(x), line.applyAsDouble(x)), bottom);
        }
    }

    interface Drawing {
        void draw(Figure figure, Cut cut);
    }

    private PortraitPainter() {
    }

    static void layer(GuiGraphics graphics, Figure figure, Look look, int color, Cut cut) {
        painted(graphics, figure, look, quads -> columns(quads, figure, color, cut));
    }

    static void lifted(GuiGraphics graphics, Figure figure, Look look, int color, int rim, double thickness, Cut cut) {
        painted(graphics, figure, Look.FLAT, quads -> {
            for (int i = 0; i < RIM_STEPS; i++) {
                double angle = i * Math.PI * 2 / RIM_STEPS;
                columns(quads, new Figure(figure.species, figure.box, figure.left + Math.cos(angle) * thickness, figure.top + Math.sin(angle) * thickness,
                        figure.width, figure.height), rim, cut);
            }
        });
        layer(graphics, figure, Look.HULL, Ink.EDGE, cut);
        layer(graphics, figure, look, color, cut);
    }

    private static void painted(GuiGraphics graphics, Figure figure, Look look, Consumer<Quads> drawing) {
        SoulPortraits.of(figure.species, look, figure.box.width(), figure.box.height())
                .ifPresent(portrait -> Quads.draw(graphics, GameRenderer::getPositionTexColorShader, portrait.texture(), drawing));
    }

    private static void columns(Quads quads, Figure figure, int color, Cut cut) {
        double right = figure.left + figure.width;
        double foot = figure.top + figure.height;
        double next;
        for (double x = Math.floor(figure.left); x < right; x = next) {
            double top = Math.max(figure.top, cut.top.applyAsDouble(x));
            double bottom = Math.min(foot, cut.bottom.applyAsDouble(x));
            next = x + 1;
            while (next < right && Math.max(figure.top, cut.top.applyAsDouble(next)) == top && Math.min(foot, cut.bottom.applyAsDouble(next)) == bottom) {
                next++;
            }
            double from = Math.max(figure.left, x);
            double to = Math.min(right, next);
            if (bottom > top) {
                quads.add(from, top, to, bottom, (from - figure.left) / figure.width, (top - figure.top) / figure.height,
                        (to - figure.left) / figure.width, (bottom - figure.top) / figure.height, color);
            }
        }
    }

    static void emerge(GuiGraphics graphics, String species, Box box, double centerX, double floor, double size, double share, double bow, Drawing drawing) {
        if (share <= SMALLEST_SHARE) {
            return;
        }
        if (SoulPortraits.failed(species, box.width(), box.height())) {
            SoulLook.initial(graphics, Minecraft.getInstance().font, species, (int) centerX, (int) (floor - box.height() * size / 2));
            return;
        }
        Figure.standing(species, box, centerX, floor, size).ifPresent(whole -> {
            double half = whole.width / 2 + 2;
            Cut surface = Cut.NONE.above(x -> Math.round(floor + bow * arch((x + 0.5 - centerX) / half)));
            drawing.draw(whole.lowered(whole.height * (1 - share) + bow), surface);
            waterline(graphics, centerX, floor, whole.width, bow, share);
        });
    }

    static void recovering(GuiGraphics graphics, Figure figure, double wait, double near, Cut cut) {
        long clock = Ink.clock();
        DoubleUnaryOperator level = x -> Math.round(figure.top + figure.height * (1 - wait) + Math.sin(x * 0.9 + clock / 260.0) * 1.2
                + Math.sin(x * 0.37 - clock / 410.0));
        Cut drowned = cut.below(level);
        lifted(graphics, figure, Look.FLAT, SUNKEN_FILL, SUNKEN_RIM, 1, drowned);
        layer(graphics, figure, Look.SUMMONED, Ink.faint(Ink.PALE, 0.45 + 0.2 * Math.sin(clock / 420.0)), drowned);
        Cut dry = cut.above(level);
        lifted(graphics, figure, Look.NATURAL, Ink.PALE, near > 0.5 ? Ink.PALE : DRY_RIM, 1, dry);
        layer(graphics, figure, Look.SUMMONED, Ink.faint(Ink.PALE, (1 - near) * 0.6), dry);
        layer(graphics, figure, Look.FLAT, 0xFF000000 | ClientSouls.tint(),
                cut.below(x -> level.applyAsDouble(x) - 1).above(x -> level.applyAsDouble(x) + 1));
    }

    static void waterline(GuiGraphics graphics, double centerX, double floor, double width, double bow, double strength) {
        double half = width / 2 + 1.5;
        int soul = ClientSouls.tint();
        for (double x = -half; x <= half; x += 0.5) {
            double y = floor + bow * arch(x / half);
            double gleam = Math.sin(x * 0.7 + Ink.clock() / 330.0);
            Ink.speck(graphics, centerX + x, y, 0.5, Ink.faint(gleam > 0.8 ? Ink.MIST : gleam > 0.25 ? soul : WATER_SHADE, strength));
            if (Math.abs(x) < half - 2) {
                Ink.speck(graphics, centerX + x, y + 0.5, 1, Ink.faint(Ink.DEEP, strength));
            }
        }
        graphics.flush();
    }

    private static double arch(double across) {
        return Math.sqrt(Math.max(0, 1 - across * across));
    }

    static double height(String species, Box box) {
        return SoulPortraits.of(species, Look.NATURAL, box.width(), box.height()).map(portrait -> (double) portrait.height()).orElse((double) box.height());
    }

    static Optional<RowFigure.Bust> bustOf(String species, Box box, double size, double widest) {
        return SoulPortraits.of(species, Look.NATURAL, box.width(), box.height())
                .map(portrait -> RowFigure.bust(portrait.width(), portrait.height(), size, widest));
    }

    static void bust(GuiGraphics graphics, String species, Box box, RowFigure.Bust bust, double left, double top, double floor, Look look, int color) {
        double shown = Math.min(1, (floor - top) / bust.height());
        if (shown <= 0) {
            return;
        }
        SoulPortraits.of(species, look, box.width(), box.height()).ifPresent(portrait -> Quads.draw(graphics, GameRenderer::getPositionTexColorShader,
                portrait.texture(), quads -> quads.add(left, top, left + bust.width(), top + bust.height() * shown,
                        bust.from(), 0, bust.to(), bust.bottom() * shown, color)));
    }
}
