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
    private static final int CORNERS = 4;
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

        private boolean shows(Corner cell, boolean shadow) {
            return shows(cell.x, cell.y, cell.z, shadow);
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

    private record Corner(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        static Corner mix(Corner from, Corner to, float share) {
            return new Corner(Mth.lerp(share, from.x, to.x), Mth.lerp(share, from.y, to.y), Mth.lerp(share, from.z, to.z), from.color,
                    Mth.lerp(share, from.u, to.u), Mth.lerp(share, from.v, to.v), from.overlay, from.light,
                    Mth.lerp(share, from.nx, to.nx), Mth.lerp(share, from.ny, to.ny), Mth.lerp(share, from.nz, to.nz));
        }
    }

    private static final class Subdivided implements VertexConsumer {
        private final VertexConsumer inner;
        private final Front front;
        private final boolean shadow;
        private final Corner[] quad = new Corner[CORNERS];
        private int filled;
        private float x;
        private float y;
        private float z;
        private int color = -1;
        private float u;
        private float v;
        private int overlay;
        private int light;

        private Subdivided(VertexConsumer inner, Front front, boolean shadow) {
            this.inner = inner;
            this.front = front;
            this.shadow = shadow;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            color = alpha << 24 | red << 16 | green << 8 | blue;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float nx, float ny, float nz) {
            quad[filled++] = new Corner(x, y, z, color, u, v, overlay, light, nx, ny, nz);
            if (filled == CORNERS) {
                filled = 0;
                emitGrid();
            }
            return this;
        }

        private void emitGrid() {
            for (int row = 0; row < GRID; row++) {
                for (int column = 0; column < GRID; column++) {
                    if (front.shows(at(column + 0.5f, row + 0.5f), shadow)) {
                        emit(at(column, row));
                        emit(at(column + 1, row));
                        emit(at(column + 1, row + 1));
                        emit(at(column, row + 1));
                    }
                }
            }
        }

        private Corner at(float column, float row) {
            float across = column / GRID;
            float down = row / GRID;
            return Corner.mix(Corner.mix(quad[0], quad[1], across), Corner.mix(quad[3], quad[2], across), down);
        }

        private void emit(Corner corner) {
            inner.addVertex(corner.x, corner.y, corner.z)
                    .setColor(corner.color >> 16 & 0xFF, corner.color >> 8 & 0xFF, corner.color & 0xFF, corner.color >>> 24)
                    .setUv(corner.u, corner.v)
                    .setUv1(corner.overlay & 0xFFFF, corner.overlay >>> 16)
                    .setUv2(corner.light & 0xFFFF, corner.light >>> 16)
                    .setNormal(corner.nx, corner.ny, corner.nz);
        }
    }
}
