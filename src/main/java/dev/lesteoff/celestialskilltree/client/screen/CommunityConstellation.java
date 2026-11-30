package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.LineBatch;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.render.Shapes;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.graph.CommunityTier;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress.StarStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Optional;

final class CommunityConstellation {
    private static final int UNLIT_PATH = 0xFF4A3A28;
    private static final int EXCLUDED_PATH = 0xFF2A211A;
    private static final int LIT_GLOW = 0x55F3D15C;
    private static final double NODE_RADIUS = 11;
    private static final double TIP_RADIUS = 14;
    private static final double MIN_NODE_RADIUS = 3.4;
    private static final double MIN_TIP_RADIUS = 4.4;
    private static final double MIN_LOCK_MARK_RADIUS = 5;
    private static final double ICON_SCALE = 0.55;
    private static final double FOCUS_SCALE = 1.2;
    private static final double FOCUS_EXTRA = 2;
    private static final int NAME_GAP = 2;
    private static final int NAME_HEIGHT = 9;
    private static final double MAX_INITIAL_ZOOM = 1.6;
    private static final double FULL_SIZE_SCALE = 1.3;
    private static final double NAMES_SCALE = 1.0;
    private static final double HOVER_EXTRA = 3;
    private static final float LOCKED_SHADE = 0.42f;
    private static final float LOCKED_SHADE_HC = 0.66f;
    private static final float EXCLUDED_SHADE = 0.3f;

    private record Point(double x, double y) {
    }

    static int labelSpace() {
        return (int) Math.ceil(focusRadius(TIP_RADIUS)) + NAME_GAP + NAME_HEIGHT;
    }

    void fit(Camera camera, double left, double top, double right, double bottom) {
        List<Payloads.TierInfo> all = stars();
        if (all.isEmpty()) {
            return;
        }
        DoubleSummaryStatistics x = all.stream().mapToDouble(Payloads.TierInfo::x).summaryStatistics();
        DoubleSummaryStatistics y = all.stream().mapToDouble(Payloads.TierInfo::y).summaryStatistics();
        double margin = TIP_RADIUS;
        double innerTop = top + margin;
        double innerBottom = bottom - labelSpace();
        double availWidth = Math.max(1, right - left - 2 * margin);
        double availHeight = Math.max(1, innerBottom - innerTop);
        double zoom = Math.max(Camera.FIT_MIN_ZOOM, Math.min(MAX_INITIAL_ZOOM,
                Math.min(availWidth / Math.max(1, x.getMax() - x.getMin()), availHeight / Math.max(1, y.getMax() - y.getMin()))));
        double targetX = (left + right) / 2;
        double targetY = (innerTop + innerBottom) / 2;
        double centerX = (x.getMin() + x.getMax()) / 2;
        double centerY = (y.getMin() + y.getMax()) / 2;
        camera.zoom = zoom;
        camera.centerOn(centerX - (targetX - camera.vcx()) / zoom, centerY - (targetY - camera.vcy()) / zoom);
    }

    private static Point at(Payloads.TierInfo star, Camera camera) {
        return new Point(camera.toScreenX(star.x()), camera.toScreenY(star.y()));
    }

    Optional<Payloads.TierInfo> starAt(double mouseX, double mouseY, Camera camera) {
        return stars().stream().filter(star -> distance(star, mouseX, mouseY, camera) <= radius(star, camera) + HOVER_EXTRA)
                .min(Comparator.comparingDouble(star -> distance(star, mouseX, mouseY, camera)));
    }

    private static double distance(Payloads.TierInfo star, double x, double y, Camera camera) {
        Point point = at(star, camera);
        return Math.hypot(x - point.x(), y - point.y());
    }

    void render(GuiGraphics graphics, Font font, Camera camera, String selected, double seconds) {
        drawLinks(graphics, camera);
        LineBatch rings = new LineBatch(graphics);
        double pulse = 0.5 + 0.5 * Math.sin(seconds * 2.4);
        RenderSystem.enableBlend();
        for (Payloads.TierInfo star : stars()) {
            drawStar(graphics, rings, star, camera, pulse);
        }
        stars().stream().filter(star -> star.id().equals(selected)).findFirst().ifPresent(star -> drawFocus(graphics, star, camera));
        RenderSystem.disableBlend();
        rings.draw();
        stars().stream().filter(star -> camera.zoomValue() >= NAMES_SCALE || star.id().equals(selected))
                .forEach(star -> drawName(graphics, font, star, camera));
    }

    private static void drawLinks(GuiGraphics graphics, Camera camera) {
        float widthScale = strokeScale(camera);
        LineBatch batch = new LineBatch(graphics);
        for (Payloads.TierInfo star : stars()) {
            ClientSkillState.worldRules().communityTier(star.parent())
                    .ifPresent(parent -> drawLink(batch, at(parent, camera), at(star, camera), star, widthScale));
        }
        batch.draw();
    }

    private static float strokeScale(Camera camera) {
        return (float) Mth.clamp(Math.sqrt(camera.zoomValue()), 0.5, 2.0);
    }

    private static void drawLink(LineBatch batch, Point from, Point to, Payloads.TierInfo star, float widthScale) {
        boolean excluded = status(star) == StarStatus.EXCLUDED;
        batch.segment(from.x(), from.y(), to.x(), to.y(), (excluded ? 1.5f : 2f) * widthScale, excluded ? EXCLUDED_PATH : UNLIT_PATH);
        double lit = fraction(star);
        if (lit > 0) {
            double litX = from.x() + (to.x() - from.x()) * lit;
            double litY = from.y() + (to.y() - from.y()) * lit;
            batch.segment(from.x(), from.y(), litX, litY, 7f * widthScale, LIT_GLOW);
            batch.segment(from.x(), from.y(), litX, litY, 3f * widthScale, Palette.GOLD);
        }
    }

    private static void drawStar(GuiGraphics graphics, LineBatch rings, Payloads.TierInfo star, Camera camera, double pulse) {
        Point point = at(star, camera);
        double radius = radius(star, camera);
        float widthScale = strokeScale(camera);
        StarStatus status = status(star);
        float shade = shade(status);
        graphics.setColor(shade, shade, shade, 1f);
        GraphRenderer.drawNodeFrame(graphics, GraphRenderer.frameTex(isTip(star) ? "keystone" : "notable"), point.x(), point.y(), radius,
                status == StarStatus.LIT);
        GraphRenderer.draw(graphics, GraphRenderer.iconTex(star.icon()), point.x(), point.y(), radius * ICON_SCALE);
        graphics.setColor(1f, 1f, 1f, 1f);
        switch (status) {
            case LIT -> Shapes.ring(rings, point.x(), point.y(), radius * (1.15 + 0.1 * pulse), 2f * widthScale,
                    Shapes.withAlpha(Palette.GOLD, 0.3 + 0.3 * pulse));
            case OPEN -> {
                Shapes.ring(rings, point.x(), point.y(), radius * 1.1, 1.5f * widthScale, Shapes.withAlpha(Palette.PENDING, 0.5 + 0.4 * pulse));
                Shapes.arc(rings, point.x(), point.y(), radius * 1.3, -Math.PI / 2, -Math.PI / 2 + 2 * Math.PI * fraction(star),
                        2f * widthScale, Palette.GOLD);
            }
            case LOCKED -> {
                if (radius >= MIN_LOCK_MARK_RADIUS) {
                    GraphRenderer.drawMark(graphics, GraphRenderer.Mark.LOCK, point.x() + radius * 0.62, point.y() + radius * 0.62,
                            Math.max(3, radius * 0.42));
                }
            }
            case EXCLUDED -> GraphRenderer.drawMark(graphics, GraphRenderer.Mark.CONFLICT, point.x(), point.y(), radius * 0.9);
        }
    }

    private static float shade(StarStatus status) {
        return switch (status) {
            case LOCKED -> ClientConfig.HIGH_CONTRAST.get() ? LOCKED_SHADE_HC : LOCKED_SHADE;
            case EXCLUDED -> EXCLUDED_SHADE;
            default -> 1f;
        };
    }

    private static void drawFocus(GuiGraphics graphics, Payloads.TierInfo star, Camera camera) {
        Point point = at(star, camera);
        GraphRenderer.draw(graphics, GraphRenderer.frameTex("focus"), point.x(), point.y(), focusRadius(radius(star, camera)));
    }

    private static void drawName(GuiGraphics graphics, Font font, Payloads.TierInfo star, Camera camera) {
        Point point = at(star, camera);
        int top = (int) Math.ceil(point.y() + focusRadius(radius(star, camera))) + NAME_GAP;
        graphics.drawCenteredString(font, name(star.id()).withStyle(nameStyle(status(star))), (int) point.x(), top, Palette.TEXT);
    }

    private static double focusRadius(double radius) {
        return radius * FOCUS_SCALE + FOCUS_EXTRA;
    }

    private static double radius(Payloads.TierInfo star, Camera camera) {
        boolean tip = isTip(star);
        double scaled = (tip ? TIP_RADIUS : NODE_RADIUS) * camera.zoomValue() * ClientConfig.UI_SCALE.get() / FULL_SIZE_SCALE;
        return Math.max(scaled, tip ? MIN_TIP_RADIUS : MIN_NODE_RADIUS);
    }

    private static boolean isTip(Payloads.TierInfo star) {
        return stars().stream().noneMatch(other -> other.parent().equals(star.id()));
    }

    static ChatFormatting nameStyle(StarStatus status) {
        return switch (status) {
            case LIT -> ChatFormatting.GOLD;
            case OPEN -> ChatFormatting.AQUA;
            case LOCKED -> ChatFormatting.GRAY;
            case EXCLUDED -> ChatFormatting.DARK_GRAY;
        };
    }

    static MutableComponent name(String starId) {
        return Component.translatable(CommunityTier.nameKey(starId));
    }

    static StarStatus status(Payloads.TierInfo star) {
        return community().status(star.id());
    }

    static double fraction(Payloads.TierInfo star) {
        return Math.min(1, donated(star) / (double) Math.max(1, star.xpRequired()));
    }

    static long donated(Payloads.TierInfo star) {
        return community().progress(star.id()).map(Payloads.StarProgress::donated).orElse(0L);
    }

    static Payloads.Community community() {
        return ClientSkillState.worldRules().community();
    }

    static List<Payloads.TierInfo> stars() {
        return ClientSkillState.worldRules().communityTiers();
    }
}
