package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.screen.SoulPortraits.Look;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class SoulRing {
    private static final int TURN_MILLIS = 340;
    private static final int READY_FLASH_MILLIS = 460;
    private static final double SLICE = Math.PI * 2 / 5;
    private static final double FARTHEST = 2.6;
    private static final Glide TURNED = new Glide(0, TURN_MILLIS);
    private static List<String> souls = List.of();
    private static String front = "";

    private record Seat(String species, double away, double depth) {
    }

    private SoulRing() {
    }

    static void turnTo(String species) {
        List<String> current = SoulWheel.souls();
        if (!current.equals(souls)) {
            souls = current;
            TURNED.jump(Math.max(0, souls.indexOf(front)));
        }
        if (!species.equals(front)) {
            front = species;
            double here = TURNED.target();
            int step = Math.floorMod(souls.indexOf(species) - (int) here, souls.size());
            TURNED.send(here + (step > souls.size() / 2 ? step - souls.size() : step));
        }
    }

    static double settled() {
        return Ink.since(TURNED.sentAt(), 220, 0);
    }

    static double direction() {
        return TURNED.direction();
    }

    static void draw(GuiGraphics graphics, SummonLayout at, double open) {
        double turned = TURNED.value();
        double reach = Math.min(FARTHEST, souls.size() / 2.0);
        List<Seat> seats = new ArrayList<>();
        for (int n = (int) Math.floor(turned) - 2; n <= Math.ceil(turned) + 2; n++) {
            double away = n - turned;
            if (away > -reach && away <= reach) {
                seats.add(new Seat(souls.get(Math.floorMod(n, souls.size())), away, (1 - Math.cos(away * SLICE)) / 2));
            }
        }
        seats.stream().sorted(Comparator.comparingDouble(Seat::depth).reversed()).forEach(seat -> draw(graphics, at, open, seat));
    }

    private static void draw(GuiGraphics graphics, SummonLayout at, double open, Seat seat) {
        double near = Mth.clamp(1 - Math.abs(seat.away) * 1.5, 0, 1);
        double shown = near > 0 ? Math.max(near, open) : open * Mth.clamp(FARTHEST - Math.abs(seat.away), 0, 0.5) * 2;
        double centerX = at.poolX() + Math.sin(seat.away * SLICE) * at.orbit() * Mth.lerp(open, 0.4, 1);
        double floor = at.poolY() + 1 - seat.depth * at.figureHeight() * 0.3 * open;
        double size = 1 - 0.62 * Math.sqrt(seat.depth);
        double wait = ClientSouls.cooldownLeft(seat.species);
        PortraitPainter.emerge(graphics, seat.species, new PortraitPainter.Box(at.figureWidth(), at.figureHeight()), centerX, floor, size, shown,
                at.small() ? 1.5 : 2.5, (figure, cut) -> {
                    if (wait > 0) {
                        PortraitPainter.recovering(graphics, figure, wait, near, cut);
                        return;
                    }
                    PortraitPainter.lifted(graphics, figure, Look.NATURAL, Ink.PALE, near > 0.5 ? Ink.PALE : ClientSouls.tint(), 1, cut);
                    if (near < 1) {
                        PortraitPainter.layer(graphics, figure, Look.SUMMONED, Ink.faint(Ink.PALE, 1 - near), cut);
                    }
                    double back = ClientSouls.millisSinceReady(seat.species) / READY_FLASH_MILLIS;
                    if (back < 1) {
                        PortraitPainter.layer(graphics, figure, Look.FLAT, Ink.faint(Ink.PALE, 1 - back), cut);
                    }
                });
    }
}
