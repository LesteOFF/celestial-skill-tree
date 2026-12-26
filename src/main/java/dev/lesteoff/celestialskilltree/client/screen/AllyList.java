package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.client.screen.SoulPortraits.Look;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import dev.lesteoff.celestialskilltree.network.SoulPayloads.Roster.Member;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class AllyList {
    private static final int FINE = 0xFF58D05A;
    private static final int WORN = 0xFFFFC63D;
    private static final int DYING = 0xFFFF5348;
    private static final int ALARM = 0xFFFFB3AB;
    private static final int TRACK = 0xFF2C2440;
    private static final int LOST_LIFE = 0xFFFFF3D0;
    private static final int BIRTH_MILLIS = 340;
    private static final int LEAVE_MILLIS = 520;
    private static final int STRIKE_MILLIS = 900;
    private static final PortraitPainter.Box FIGURE = new PortraitPainter.Box(23, 18);
    private static final PortraitPainter.Box BUST = new PortraitPainter.Box(24, 24);
    private static final int BUST_SIZE = 10;
    private static final int WIDEST_BUST = 14;
    private static final int LEAST_FIGURE = 11;
    private static final int LEAST_BUST = 7;
    private static final Map<Integer, Row> ROWS = new LinkedHashMap<>();
    private static AllyRows.Choice choice = new AllyRows.Choice(List.of(), 0);

    private static final class Row {
        private final long bornAt = Util.getMillis();
        private final Glide place = new Glide(0, 320);
        private boolean placed;
        private Member member;
        private double before;
        private long hurtAt = Ink.LONG_AGO;
        private long goneAt = Ink.NEVER;
        private boolean shown;

        private Row(Member member) {
            this.member = member;
            this.before = lifeOf(member);
        }

        private void moveTo(int row) {
            if (placed) {
                place.send(row);
            } else {
                place.jump(row);
                placed = true;
            }
        }

        private void update(Member fresh) {
            if (lifeOf(fresh) < lifeOf(member)) {
                before = life();
                hurtAt = Util.getMillis();
            } else if (lifeOf(fresh) > lifeOf(member)) {
                before = lifeOf(fresh);
            }
            member = fresh;
        }

        private double life() {
            return Mth.lerp(struck(), before, lifeOf(member));
        }

        private double struck() {
            return Ink.since(hurtAt, 260, 0);
        }

        private double floor(SummonLayout at) {
            return at.listFloor() - place.value() * at.pitch();
        }

        private boolean over() {
            return Util.getMillis() - goneAt > LEAVE_MILLIS;
        }
    }

    private record Pose(double x, double floor, double risen, double leaving, double life, double ghost, double struck, double furious) {
    }

    private AllyList() {
    }

    static boolean refresh(boolean small) {
        List<Member> members = ClientSouls.roster();
        choice = AllyRows.choose(members.stream().map(AllyList::lifeOf).toList(), small);
        boolean born = false;
        Set<Integer> present = members.stream().map(Member::entityId).collect(Collectors.toSet());
        ROWS.forEach((id, row) -> {
            if (present.contains(id)) {
                row.shown = false;
            } else {
                row.goneAt = Math.min(row.goneAt, Util.getMillis());
            }
        });
        for (Member member : members) {
            Row row = ROWS.get(member.entityId());
            if (row == null) {
                row = new Row(member);
                ROWS.put(member.entityId(), row);
                born = true;
            }
            row.update(member);
        }
        for (int place = 0; place < choice.shown().size(); place++) {
            Row row = ROWS.get(members.get(choice.shown().get(place)).entityId());
            row.moveTo(place);
            row.shown = true;
        }
        ROWS.values().removeIf(Row::over);
        return born;
    }

    static void draw(GuiGraphics graphics, Font font, SummonLayout at) {
        double furious = Ink.since(SoulWheel.furyAt(), STRIKE_MILLIS, 0);
        ROWS.values().stream().filter(row -> row.shown).sorted(Comparator.comparingDouble((Row row) -> row.place.value()).reversed())
                .forEach(row -> draw(graphics, font, at, row, furious));
        if (choice.hidden() > 0) {
            Component more = Component.translatable("hud.celestialskilltree.summoner.more", choice.hidden());
            int floor = at.listFloor() - choice.shown().size() * at.pitch();
            Ink.brush(graphics, at.textLeft() - 6, floor - 11, at.width() - at.textLeft() + 6, 11, 0.5, 1);
            graphics.drawString(font, more, at.textLeft() + (at.small() ? 14 : 29), floor - 10, Ink.DIM, true);
        }
    }

    static void drops(GuiGraphics graphics, SummonLayout at) {
        ROWS.values().stream().filter(row -> row.shown).forEach(row -> SoulPool.drop(graphics, new Vec2(at.poolX(), at.poolY()),
                new Vec2(at.textLeft() + 6, (float) row.floor(at)), 10, Ink.since(row.bornAt, BIRTH_MILLIS, 0), at.small() ? 3 : 5, ClientSouls.tint()));
    }

    private static void draw(GuiGraphics graphics, Font font, SummonLayout at, Row row, double furious) {
        double spread = CubicBezier.FREIO_LONGO.ease(Ink.since(row.bornAt, 320, 240));
        if (spread <= 0) {
            return;
        }
        double struck = row.struck();
        double shake = Math.sin(struck * Math.PI * 4) * 2 * (1 - struck);
        double ghost = Mth.lerp(CubicBezier.FREIO_LONGO.ease(Ink.since(row.hurtAt, 520, 360)), row.before, lifeOf(row.member));
        double leaving = CubicBezier.PICO_SUAVE.ease(Ink.since(row.goneAt, LEAVE_MILLIS, 0));
        Pose look = new Pose(at.textLeft() + shake, row.floor(at), CubicBezier.FREIO_LONGO.ease(Ink.since(row.bornAt, 420, 300)), leaving, row.life(), ghost,
                struck, furious);
        Ink.faded(graphics, 1 - leaving * 0.9, () -> {
            if (at.small()) {
                slim(graphics, font, at, row, look, spread);
            } else {
                full(graphics, font, at, row, look, spread);
            }
        });
    }

    private static void full(GuiGraphics graphics, Font font, SummonLayout at, Row row, Pose look, double spread) {
        String species = row.member.species();
        int words = (int) Math.round(look.x) + 29;
        int floor = (int) Math.round(look.floor);
        int soul = ClientSouls.tint();
        Ink.brush(graphics, at.textLeft(), floor - 18, at.width() - at.textLeft(), 18, 0.5, spread);
        double poolX = look.x + 11;
        SoulPool.draw(graphics, PoolShape.ROW, poolX, look.floor, 30 * spread, 3, soul);
        SoulPool.ripple(graphics, poolX, look.floor, 30, 3, Math.min(Ink.since(row.bornAt, 520, 300), Ink.since(row.hurtAt, 520, 0)), soul);
        double share = RowFigure.share(look.life, PortraitPainter.height(species, FIGURE), LEAST_FIGURE) * look.risen * (1 - look.leaving);
        boolean alarmed = look.life < 0.35 && Math.sin(Ink.clock() / 170.0) > 0;
        int rim = look.furious < 1 ? Ink.PALE : alarmed ? ALARM : color(look.life);
        PortraitPainter.emerge(graphics, species, FIGURE, poolX, look.floor, 1, share, 1, (figure, cut) -> {
            PortraitPainter.lifted(graphics, figure, Look.SOUL, Ink.PALE, rim, look.furious < 1 ? 1 + Math.sin(look.furious * Math.PI) : 1, cut);
            if (look.struck < 1) {
                PortraitPainter.layer(graphics, figure, Look.FLAT, Ink.faint(Ink.PALE, 1 - look.struck), cut);
            }
        });
        Ink.faded(graphics, look.risen, () -> {
            String hearts = String.valueOf((int) Math.ceil(look.life * row.member.maxHealth()));
            int wide = at.right() - words;
            graphics.drawString(font, hearts, at.right() - font.width(hearts), floor - 17, look.life < 0.35 ? Ink.RED : Ink.DIM, true);
            graphics.drawString(font, GuiText.fitted(font, name(species), wide - font.width(hearts) - 5), words, floor - 17, Ink.PALE, true);
            bar(graphics, words, floor - 7, wide, 5, look);
        });
    }

    private static void slim(GuiGraphics graphics, Font font, SummonLayout at, Row row, Pose look, double spread) {
        String species = row.member.species();
        int floor = (int) Math.round(look.floor);
        int left = (int) Math.round(look.x);
        int words = left + 14;
        Ink.brush(graphics, at.textLeft() - 6, floor - 11, at.width() - at.textLeft() + 6, 11, 0.5, spread);
        Ink.box(graphics, left - 1, floor - 1, 12 * spread, 1, Ink.DEEP);
        graphics.flush();
        PortraitPainter.bustOf(species, BUST, BUST_SIZE, WIDEST_BUST).ifPresent(bust -> bust(graphics, species, bust, left + BUST_SIZE / 2.0, floor, look));
        Ink.faded(graphics, look.risen, () -> {
            graphics.drawString(font, GuiText.fitted(font, name(species), at.right() - words), words, floor - 11, Ink.PALE, true);
            bar(graphics, words, floor - 3, at.right() - words, 3, look);
        });
    }

    private static void bust(GuiGraphics graphics, String species, RowFigure.Bust bust, double centerX, int floor, Pose look) {
        double left = centerX - bust.width() / 2;
        double top = floor - bust.height() * RowFigure.share(look.life, bust.height(), LEAST_BUST) * look.risen;
        double strength = look.risen * (1 - look.leaving);
        int rim = Ink.faint(look.furious < 1 ? Ink.PALE : color(look.life), strength);
        PortraitPainter.bust(graphics, species, BUST, bust, left + 1, top, floor, Look.FLAT, rim);
        PortraitPainter.bust(graphics, species, BUST, bust, left - 1, top, floor, Look.FLAT, rim);
        PortraitPainter.bust(graphics, species, BUST, bust, left, top - 1, floor, Look.FLAT, rim);
        PortraitPainter.bust(graphics, species, BUST, bust, left, top, floor, Look.SOUL, Ink.faint(Ink.PALE, strength));
        if (look.struck < 1) {
            PortraitPainter.bust(graphics, species, BUST, bust, left, top, floor, Look.FLAT, Ink.faint(Ink.PALE, 1 - look.struck));
        }
    }

    private static void bar(GuiGraphics graphics, int left, int top, int width, int height, Pose look) {
        double inner = (width - 2) * look.risen;
        int tall = height - 2;
        int color = color(look.life);
        Ink.box(graphics, left + 1, top, width - 2, height, Ink.EDGE);
        Ink.box(graphics, left, top + 1, width, tall, Ink.EDGE);
        Ink.box(graphics, left + 1, top + 1, width - 2, tall, TRACK);
        Ink.box(graphics, left + 1, top + 1, inner * look.ghost, tall, LOST_LIFE);
        Ink.box(graphics, left + 1, top + 1, inner * look.life, tall, color);
        if (tall > 1) {
            Ink.box(graphics, left + 1, top + 1, inner * look.life, 1, Ink.blend(color, Ink.PALE, 0.42));
            Ink.box(graphics, left + 1, top + tall, inner * look.life, 1, Ink.blend(color, Ink.DEEP, 0.38));
        }
        if (look.furious < 1) {
            Ink.box(graphics, left + 1 + inner * look.life * look.furious * 0.8, top + 1, inner * look.life * 0.2, tall, Ink.faint(Ink.PALE, 1 - look.furious));
        }
        graphics.flush();
    }

    private static int color(double life) {
        return life < 0.35 ? DYING : life < 0.65 ? WORN : FINE;
    }

    private static Component name(String species) {
        return ClientSouls.book().flatMap(book -> book.soul(species)).map(soul -> SoulLook.name(species, soul)).orElseGet(() -> SoulLook.name(species));
    }

    private static double lifeOf(Member member) {
        return Mth.clamp(member.health() / (double) Math.max(1, member.maxHealth()), 0, 1);
    }
}
