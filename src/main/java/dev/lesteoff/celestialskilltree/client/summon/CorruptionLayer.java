package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class CorruptionLayer {
    private static final int GRID = 8;
    private static final float RAGGEDNESS = 0.45f;
    private static final float LIMB_RAGGEDNESS = 0.14f;
    private static final float TOP_REACH = 1.15f;
    private static final float WIDTH_SHARE = 0.45f;
    private static final float EYE_IGNITE_BAND = 0.45f;

    record Front(Vec3 origin, float level, float vanished, float raggedness) {
        static Front spreading(Vec3 origin, Vec3 floor, float width, float height, float corruption, float vanishing) {
            double vertical = Math.max(origin.y - floor.y, floor.y + height * TOP_REACH - origin.y);
            double horizontal = origin.subtract(floor).horizontalDistance() + Math.max(width, height * WIDTH_SHARE);
            float reach = (float) Math.hypot(vertical, horizontal);
            return new Front(origin, levelAt(reach, corruption, RAGGEDNESS), levelAt(reach, vanishing, RAGGEDNESS), RAGGEDNESS);
        }

        static Front limb(Vec3 origin, float length, float progress) {
            return new Front(origin, levelAt(length, progress, LIMB_RAGGEDNESS), Float.NEGATIVE_INFINITY, LIMB_RAGGEDNESS);
        }

        private static float levelAt(float reach, float share, float raggedness) {
            return Mth.lerp(share, -raggedness, reach + raggedness);
        }

        double distance(double x, double y, double z) {
            double dx = x - origin.x;
            double dy = y - origin.y;
            double dz = z - origin.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        float reached(Vec3 point) {
            double threshold = distance(point.x, point.y, point.z) + raggedness * 0.5;
            float lit = (float) CubicBezier.PICO_SUAVE.ease((level - threshold) / EYE_IGNITE_BAND);
            float remaining = 1 - (float) CubicBezier.PICO_SUAVE.ease((vanished - threshold) / EYE_IGNITE_BAND);
            return lit * remaining;
        }

        boolean shows(double x, double y, double z, boolean shadow) {
            double dist = distance(x, y, z);
            double spread = dist + noise(x - origin.x, y - origin.y, z - origin.z) * raggedness;
            boolean consumed = spread < level;
            return shadow ? consumed && spread >= vanished : !consumed;
        }

        private boolean shows(QuadGrid.Corner cell, boolean shadow) {
            return shows(cell.x(), cell.y(), cell.z(), shadow);
        }

        private static double noise(double x, double y, double z) {
            double wave = Math.sin(x * 12.9898 + y * 78.233 + z * 37.719) * 43758.5453;
            return wave - Math.floor(wave) - 0.5;
        }
    }

    private CorruptionLayer() {
    }

    static void draw(Entity body, EntityRenderer<?> renderer, float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers,
                     int light, HologramRenderer.Shade soul, Front front, int tint) {
        HologramRenderer.draw(body, renderer, partialTick, pose, buffers, LightTexture.FULL_BRIGHT, soul,
                new ShadowBuffers((type, consumer) -> mask(type, consumer, front, false)));
        HologramRenderer.draw(body, renderer, partialTick, pose, buffers, light, new HologramRenderer.Shade(tint, 1, 1, false, true),
                new ShadowBuffers((type, consumer) -> mask(type, consumer, front, true)));
    }

    static VertexConsumer mask(RenderType type, VertexConsumer target, Front front, boolean shadow) {
        boolean subdividable = type.format() == DefaultVertexFormat.NEW_ENTITY && type.mode() == VertexFormat.Mode.QUADS;
        return subdividable ? new Subdivided(target, front, shadow) : target;
    }

    private static final class Subdivided extends QuadGrid {
        private final VertexConsumer inner;
        private final Front front;
        private final boolean shadow;

        private Subdivided(VertexConsumer inner, Front front, boolean shadow) {
            this.inner = inner;
            this.front = front;
            this.shadow = shadow;
        }

        @Override
        void paint() {
            for (int row = 0; row < GRID; row++) {
                for (int column = 0; column < GRID; column++) {
                    if (front.shows(cell(column + 0.5f, row + 0.5f), shadow)) {
                        cell(column, row).emit(inner);
                        cell(column + 1, row).emit(inner);
                        cell(column + 1, row + 1).emit(inner);
                        cell(column, row + 1).emit(inner);
                    }
                }
            }
        }

        private Corner cell(float column, float row) {
            return at(column / GRID, row / GRID);
        }
    }
}
