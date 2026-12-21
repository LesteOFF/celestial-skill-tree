package dev.lesteoff.celestialskilltree.client;

import com.mojang.math.Axis;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec2;

import java.util.List;
import java.util.Optional;

final class ShortOverlay {
    private static final int GOLD = 0xF4D05C;
    private static final int WHITE = 0xFFFFFF;
    private static final int INK = 0x14141F;
    private static final int BACKING = 0x0A0A14;
    private static final double SECONDS_PER_CHARACTER = 0.025;
    private static final double CHARACTER_FADE = 0.12;
    private static final double ENTRANCE = 0.2;
    private static final double EXIT = 0.3;
    private static final int CARD_LEFT = 24;
    private static final int CARD_TOP = 128;
    private static final int CARD_DEPTH = 48;
    private static final double LINE_DELAY = 0.35;
    private static final double LINE_DURATION = 0.45;

    record Card(double from, double to, int number, String title, String subtitle) {
    }

    private record Line(double delay, String text, float scale, int color, int top) {
    }

    private static final List<Line> CLOSING = List.of(
            new Line(0.15, "CELESTIAL", 5f, GOLD, 222),
            new Line(0.3, "SKILL TREE", 4f, WHITE, 270),
            new Line(0.55, "A skill tree made of stars", 1.5f, WHITE, 320),
            new Line(0.8, "NeoForge 1.21.1  |  Forge 1.20.1", 1f, WHITE, 350),
            new Line(1.0, "Free on CurseForge", 1.5f, GOLD, 372));

    void title(GuiGraphics graphics, double time, double until) {
        double alpha = Math.clamp((until - time) / EXIT, 0, 1);
        if (alpha == 0) {
            return;
        }
        centered(graphics, "STARS FALL FROM THE SKY", 112, 2.2f, WHITE, time, alpha);
        centered(graphics, "AND GIVE SKILL POINTS?", 136, 2.2f, GOLD, time - 0.55, alpha);
    }

    void card(GuiGraphics graphics, double time, Card card, Optional<Vec2> anchor) {
        if (time < card.from() || time >= card.to()) {
            return;
        }
        double since = time - card.from();
        double alpha = Math.min(1, since / ENTRANCE) * Math.min(1, (card.to() - time) / EXIT);
        Font font = Minecraft.getInstance().font;
        int titleWidth = (int) (font.width(card.title()) * 2.2f) + 38;
        int width = Math.max(titleWidth, (int) (font.width(card.subtitle()) * 1.5f) + 8);
        graphics.fill(CARD_LEFT + 4, CARD_TOP - 7, CARD_LEFT + width + 14, CARD_TOP + CARD_DEPTH, argb(BACKING, alpha * 0.7));
        graphics.fill(CARD_LEFT, CARD_TOP - 7, CARD_LEFT + 2, CARD_TOP + CARD_DEPTH, argb(GOLD, alpha));
        graphics.fill(CARD_LEFT + 8, CARD_TOP, CARD_LEFT + 32, CARD_TOP + 22, argb(GOLD, alpha));
        text(graphics, String.valueOf(card.number()), CARD_LEFT + 15, CARD_TOP + 3, 2.2f, INK, alpha);
        typed(graphics, card.title(), CARD_LEFT + 40, CARD_TOP + 3, 2.2f, WHITE, since, alpha);
        typed(graphics, card.subtitle(), CARD_LEFT + 8, CARD_TOP + 30, 1.5f, WHITE, since - 0.25, alpha);
        anchor.ifPresent(point -> leader(graphics, since, point, alpha));
    }

    void dim(GuiGraphics graphics, double alpha) {
        if (alpha > 0) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), argb(BACKING, alpha));
        }
    }

    void closing(GuiGraphics graphics, double since) {
        if (since <= 0) {
            return;
        }
        dim(graphics, 0.72 * CubicBezier.FREIO_LONGO.ease(since / 0.6));
        for (Line line : CLOSING) {
            double progress = CubicBezier.FREIO_LONGO.ease((since - line.delay()) / 0.5);
            float scale = (float) (line.scale() * (1.12 - 0.12 * progress));
            centered(graphics, line.text(), line.top(), scale, line.color(), Double.MAX_VALUE, progress);
        }
    }

    private void leader(GuiGraphics graphics, double since, Vec2 point, double alpha) {
        double progress = CubicBezier.FREIO_LONGO.ease((since - LINE_DELAY) / LINE_DURATION);
        if (progress == 0) {
            return;
        }
        float startX = CARD_LEFT + 1;
        float startY = CARD_TOP + CARD_DEPTH;
        float length = (float) Math.hypot(point.x - startX, point.y - startY);
        graphics.pose().pushPose();
        graphics.pose().translate(startX, startY, 0);
        graphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(point.y - startY, point.x - startX)));
        graphics.fill(0, 0, (int) Math.round(length * progress), 1, argb(GOLD, alpha));
        graphics.pose().popPose();
        if (progress == 1) {
            diamond(graphics, point, 4, argb(GOLD, alpha));
            diamond(graphics, point, 2, argb(WHITE, alpha));
        }
    }

    private void diamond(GuiGraphics graphics, Vec2 center, int half, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(center.x, center.y, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(45));
        graphics.fill(-half, -half, half, half, color);
        graphics.pose().popPose();
    }

    private void centered(GuiGraphics graphics, String words, int top, float scale, int color, double since, double alpha) {
        float left = (graphics.guiWidth() - Minecraft.getInstance().font.width(words) * scale) / 2;
        typed(graphics, words, left, top, scale, color, since, alpha);
    }

    private void typed(GuiGraphics graphics, String words, float left, float top, float scale, int color, double since, double alpha) {
        Font font = Minecraft.getInstance().font;
        float offset = 0;
        for (int index = 0; index < words.length(); index++) {
            String character = words.substring(index, index + 1);
            double shown = Math.clamp((since - index * SECONDS_PER_CHARACTER) / CHARACTER_FADE, 0, 1);
            text(graphics, character, left + offset * scale, top, scale, color, shown * alpha);
            offset += font.width(character);
        }
    }

    private void text(GuiGraphics graphics, String words, float left, float top, float scale, int color, double alpha) {
        int argb = argb(color, alpha);
        if (argb >>> 24 < 4) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(Minecraft.getInstance().font, words, 0, 0, argb, color != INK);
        graphics.pose().popPose();
    }

    private static int argb(int color, double alpha) {
        return (int) Math.round(Math.clamp(alpha, 0, 1) * 255) << 24 | color;
    }
}
