package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SoulPool {
    private static final int SMALLEST_WIDTH = 6;
    private static final int STAR = 0xFFEFE9FF;
    private static final int TAIL = 44;
    private static final int TAIL_SHADE = 0xFF241A48;
    private static final double TURN = Math.PI * 2;
    private static ShaderInstance shader;

    private SoulPool() {
    }

    @SubscribeEvent
    public static void onShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "soul_pool"), DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> shader = loaded);
    }

    static void draw(GuiGraphics graphics, PoolShape shape, double centerX, double centerY, double width, double halfHeight, int rgb) {
        if (width < SMALLEST_WIDTH || shader == null) {
            return;
        }
        int frame = PoolShape.frame(Ink.clock());
        double column = frame % PoolShape.COLUMNS;
        double line = frame / PoolShape.COLUMNS;
        double left = Ink.snap(centerX - width / 2 * PoolShape.ROOM);
        double top = Ink.snap(centerY - halfHeight * PoolShape.ROOM);
        ResourceLocation sheet = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "textures/gui/summoner/" + shape.sheet() + ".png");
        Quads.draw(graphics, () -> shader, sheet, quads -> quads.add(left, top, left + width * PoolShape.ROOM, top + halfHeight * 2 * PoolShape.ROOM,
                column / PoolShape.COLUMNS, line / PoolShape.LINES, (column + 1) / PoolShape.COLUMNS, (line + 1) / PoolShape.LINES, 0xFF000000 | rgb));
        stars(graphics, centerX, centerY, width, halfHeight);
    }

    private static void stars(GuiGraphics graphics, double centerX, double centerY, double width, double halfHeight) {
        long clock = Ink.clock();
        for (int i = 0; i < width / 9; i++) {
            double far = 0.34 + Ink.noise(i * 4.7) * 0.42;
            double angle = (Ink.noise(i * 9.1) + clock / (double) PoolShape.LOOP_MILLIS) * TURN;
            double twinkle = 0.5 + 0.5 * Math.sin(clock / (260 + Ink.noise(i) * 300) + i * 2);
            Ink.speck(graphics, centerX + Math.cos(angle) * width / 2 * far, centerY + Math.sin(angle) * halfHeight * far,
                    Ink.noise(i * 3) > 0.7 ? 1 : 0.5, Ink.faint(STAR, 0.25 + twinkle * 0.75));
        }
        graphics.flush();
    }

    static void ripple(GuiGraphics graphics, double centerX, double centerY, double width, double halfHeight, double progress, int rgb) {
        if (progress >= 1) {
            return;
        }
        double reach = 0.35 + progress * 0.75;
        int steps = (int) Math.ceil(width / 2 * reach * 9);
        for (int i = 0; i < steps; i++) {
            if (Ink.noise(i / 7) > 0.22) {
                double angle = i / (double) steps * TURN;
                Ink.speck(graphics, centerX + Math.cos(angle) * width / 2 * reach, centerY + Math.sin(angle) * halfHeight * reach, 0.75,
                        Ink.faint(rgb, 1 - progress));
            }
        }
        graphics.flush();
    }

    static void drop(GuiGraphics graphics, Vec2 from, Vec2 to, double bend, double progress, double size, int rgb) {
        if (progress <= 0 || progress >= 1) {
            return;
        }
        for (int i = TAIL; i > 0; i--) {
            double age = i / (double) TAIL;
            Vec2 spot = along(from, to, bend, progress - i * 0.0055);
            double wide = size * 0.7 * (1 - age);
            double sway = Math.sin(i * 0.55 + progress * 16) * size * 0.35 * age;
            double stray = (Ink.noise(i * 3.3) - 0.5) * size * 1.5 * age;
            if (wide > 1) {
                Ink.speck(graphics, spot.x - wide / 2 + sway, spot.y - wide / 2, wide, i % 2 == 0 ? TAIL_SHADE : Ink.DEEP);
            }
            Ink.speck(graphics, spot.x + stray, spot.y + stray * 0.7 - sway, age < 0.5 ? 1 : 0.5, i % 3 == 0 ? Ink.MIST : 0xFF000000 | rgb);
        }
        graphics.flush();
        Vec2 head = along(from, to, bend, progress);
        draw(graphics, PoolShape.ORB, head.x, head.y, Math.max(SMALLEST_WIDTH, size * 1.7), Math.max(3, size * 0.85), rgb);
    }

    private static Vec2 along(Vec2 from, Vec2 to, double bend, double progress) {
        double eased = CubicBezier.PICO_SUAVE.ease(progress);
        return new Vec2((float) Mth.lerp(eased, from.x, to.x), (float) (Mth.lerp(eased, from.y, to.y) - Math.sin(eased * Math.PI) * bend));
    }

    static void fumes(GuiGraphics graphics, double centerX, double centerY, double width, int count, int rgb) {
        for (int i = 0; i < count; i++) {
            double clock = Ink.clock() / (1700 + Ink.noise(i * 5) * 1300) + Ink.noise(i * 8.3);
            double turn = Math.floor(clock);
            double life = clock - turn;
            double side = Ink.noise(i * 3.7 + turn * 1.9) * 2 - 1;
            double rise = 8 + Ink.noise(i * 2.9 + turn) * count * 1.3;
            double x = centerX + side * width * 0.42 + Math.sin(life * 5 + i * 2) * 1.6;
            double y = centerY + (Ink.noise(i + turn * 7) - 0.5) * 4 - CubicBezier.PICO_SUAVE.ease(life) * rise;
            double size = life < 0.45 ? 1.5 : 1;
            double strength = Math.sin(life * Math.PI);
            Ink.speck(graphics, x - 0.5, y - 0.5, size + 1, Ink.faint(Ink.EDGE, strength));
            Ink.speck(graphics, x, y, size, Ink.faint(i % 3 == 0 ? Ink.MIST : rgb, strength));
        }
        graphics.flush();
    }
}
