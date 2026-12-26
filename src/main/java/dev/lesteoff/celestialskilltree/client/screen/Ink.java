package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

final class Ink {
    static final long LONG_AGO = Long.MIN_VALUE / 2;
    static final long NEVER = Long.MAX_VALUE / 2;
    static final int PALE = 0xFFFFFFFF;
    static final int DIM = 0xFFC9C5DC;
    static final int RED = 0xFFFF7A6E;
    static final int WAITING = 0xFFFFC63D;
    static final int EDGE = 0xFF120D1D;
    static final int DEEP = 0xFF0D0918;
    static final int MIST = 0xFFD9D0FF;
    private static final int BRUSH_FADE = 16;
    private static final int BRUSH_FADE_BOTH = 14;
    private static final double BRUSH_TAIL = 0.72;
    private static float alpha = 1;

    private Ink() {
    }

    static float alpha() {
        return alpha;
    }

    static void faded(GuiGraphics graphics, double share, Runnable drawing) {
        if (share <= 0) {
            return;
        }
        float before = alpha;
        alpha = before * (float) Math.min(1, share);
        graphics.setColor(1, 1, 1, alpha);
        try {
            drawing.run();
        } finally {
            graphics.flush();
            alpha = before;
            graphics.setColor(1, 1, 1, alpha);
        }
    }

    static long clock() {
        return ClientConfig.REDUCED_MOTION.get() ? 0 : Util.getMillis();
    }

    static double since(long at, double millis, double late) {
        double passed = Util.getMillis() - at;
        return ClientConfig.REDUCED_MOTION.get() ? passed >= 0 ? 1 : 0 : Mth.clamp((passed - late) / millis, 0, 1);
    }

    static double noise(double seed) {
        double wave = Math.sin(seed * 12.9898) * 43758.5453;
        return wave - Math.floor(wave);
    }

    static double step(double from, double to, double value) {
        double share = Mth.clamp((value - from) / (to - from), 0, 1);
        return share * share * (3 - 2 * share);
    }

    static float snap(double position) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        return (float) (Math.round(position * scale) / scale);
    }

    static int blend(int from, int to, double share) {
        return FastColor.ARGB32.lerp((float) Mth.clamp(share, 0, 1), 0xFF000000 | from, 0xFF000000 | to);
    }

    static int faint(int color, double share) {
        return FastColor.ARGB32.color((int) Math.round(255 * Mth.clamp(share, 0, 1)), color);
    }

    static void box(GuiGraphics graphics, double left, double top, double width, double height, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        float right = (float) (left + width);
        float bottom = (float) (top + height);
        buffer.addVertex(pose, (float) left, (float) top, 0).setColor(color);
        buffer.addVertex(pose, (float) left, bottom, 0).setColor(color);
        buffer.addVertex(pose, right, bottom, 0).setColor(color);
        buffer.addVertex(pose, right, (float) top, 0).setColor(color);
    }

    static void speck(GuiGraphics graphics, double x, double y, double size, int color) {
        box(graphics, snap(x), snap(y), size, size, color);
    }

    static void brush(GuiGraphics graphics, double left, double top, double width, double height, double strength, double spread) {
        for (int i = 0; i < width * spread; i++) {
            double along = i / width;
            double shade = Math.min(1, i / (double) BRUSH_FADE) * (1 - along * BRUSH_TAIL);
            stroke(graphics, left + i, i, top, height, along * 1.5, strength * shade);
        }
        graphics.flush();
    }

    static void brushBoth(GuiGraphics graphics, double left, double top, double width, double height, double strength) {
        for (int i = 0; i < width; i++) {
            double shade = Math.min(1, Math.min(i, width - i) / BRUSH_FADE_BOTH);
            stroke(graphics, left + i, i, top, height, 0, strength * shade);
        }
        graphics.flush();
    }

    private static void stroke(GuiGraphics graphics, double x, int column, double top, double height, double thinning, double strength) {
        long above = Math.round(top + noise(column / 5 + top * 0.37) * 2 + thinning);
        long below = Math.round(top + height - noise(column / 4 + top * 0.71) * 2 - thinning);
        box(graphics, x, above, 1, below - above, faint(DEEP, strength));
    }
}
