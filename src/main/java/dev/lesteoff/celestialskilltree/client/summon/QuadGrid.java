package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

abstract class QuadGrid implements VertexConsumer {
    private static final int CORNERS = 4;

    record Corner(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        static Corner mix(Corner from, Corner to, float share) {
            return new Corner(Mth.lerp(share, from.x, to.x), Mth.lerp(share, from.y, to.y), Mth.lerp(share, from.z, to.z), from.color,
                    Mth.lerp(share, from.u, to.u), Mth.lerp(share, from.v, to.v), from.overlay, from.light,
                    Mth.lerp(share, from.nx, to.nx), Mth.lerp(share, from.ny, to.ny), Mth.lerp(share, from.nz, to.nz));
        }

        Corner painted(int newColor, int newLight) {
            return new Corner(x, y, z, newColor, u, v, overlay, newLight, nx, ny, nz);
        }

        void emit(VertexConsumer target) {
            target.addVertex(x, y, z)
                    .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24)
                    .setUv(u, v)
                    .setUv1(overlay & 0xFFFF, overlay >>> 16)
                    .setUv2(light & 0xFFFF, light >>> 16)
                    .setNormal(nx, ny, nz);
        }
    }

    final Corner[] quad = new Corner[CORNERS];
    private int filled;
    private float x;
    private float y;
    private float z;
    private int color = -1;
    private float u;
    private float v;
    private int overlay;
    private int light;

    abstract void paint();

    final Corner at(float across, float down) {
        return Corner.mix(Corner.mix(quad[0], quad[1], across), Corner.mix(quad[3], quad[2], across), down);
    }

    @Override
    public final VertexConsumer addVertex(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    @Override
    public final VertexConsumer setColor(int red, int green, int blue, int alpha) {
        color = alpha << 24 | red << 16 | green << 8 | blue;
        return this;
    }

    @Override
    public final VertexConsumer setUv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    @Override
    public final VertexConsumer setUv1(int u, int v) {
        overlay = u | v << 16;
        return this;
    }

    @Override
    public final VertexConsumer setUv2(int u, int v) {
        light = u | v << 16;
        return this;
    }

    @Override
    public final VertexConsumer setNormal(float nx, float ny, float nz) {
        quad[filled++] = new Corner(x, y, z, color, u, v, overlay, light, nx, ny, nz);
        if (filled == CORNERS) {
            filled = 0;
            paint();
        }
        return this;
    }
}
