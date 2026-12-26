package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.Arrays;

final class ShadowArmor {
    private static final float EYES_LIFT = 1.25f;
    private static final float HALF = 0.5f;
    private static final float LIFT_SHARE = 0.125f;

    record Look(int plate, int glow, float lift, boolean flatView) {
    }

    private ShadowArmor() {
    }

    static VertexConsumer skin(VertexConsumer target, Look look) {
        return new Skin(target, look);
    }

    static VertexConsumer eyes(VertexConsumer target, Look look) {
        return new Eyes(target, look);
    }

    private abstract static class Quads implements VertexConsumer {
        final VertexConsumer target;
        final Look look;
        final float[][] corners = new float[4][3];
        final float[] u = new float[4];
        final float[] v = new float[4];
        final int[] overlay = new int[4];
        final int[] light = new int[4];
        final float[] normal = new float[3];
        final float[] push = new float[3];
        int vertex = -1;

        Quads(VertexConsumer target, Look look) {
            this.target = target;
            this.look = look;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            vertex = (vertex + 1) % 4;
            corners[vertex][0] = x;
            corners[vertex][1] = y;
            corners[vertex][2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u[vertex] = u;
            this.v[vertex] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay[vertex] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light[vertex] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            unit(normal, x, y, z);
            if (vertex == 3) {
                emit();
            }
            return this;
        }

        abstract void emit();

        void put(float[] corner, int argb, float u, float v, int overlay, int light) {
            target.addVertex(corner[0] + push[0], corner[1] + push[1], corner[2] + push[2], argb, u, v, overlay, light,
                    normal[0], normal[1], normal[2]);
        }

        static float unit(float[] into, float x, float y, float z) {
            float length = (float) Math.sqrt(x * x + y * y + z * z);
            float scale = length == 0 ? 0 : 1 / length;
            into[0] = x * scale;
            into[1] = y * scale;
            into[2] = z * scale;
            return length;
        }
    }

    private static final class Skin extends Quads {
        private final float[] across = new float[3];
        private final float[] down = new float[3];
        private final float[] center = new float[3];
        private float lift;
        private float outward;

        Skin(VertexConsumer target, Look look) {
            super(target, look);
        }

        @Override
        void emit() {
            Arrays.fill(push, 0);
            for (int corner = 0; corner < 4; corner++) {
                put(corners[corner], look.glow(), u[corner] * HALF, v[corner], overlay[corner], LightTexture.FULL_BRIGHT);
            }
            measure();
            for (int corner = 0; corner < 4; corner++) {
                inflate(corners[corner]);
                put(corners[corner], look.plate(), u[corner] * HALF + HALF, v[corner], overlay[corner], light[corner]);
            }
        }

        private void measure() {
            float[] first = corners[0];
            float width = unit(across, corners[1][0] - first[0], corners[1][1] - first[1], corners[1][2] - first[2]);
            float height = unit(down, corners[3][0] - first[0], corners[3][1] - first[1], corners[3][2] - first[2]);
            lift = Math.min(look.lift(), Math.min(width, height) * LIFT_SHARE);
            for (int axis = 0; axis < 3; axis++) {
                center[axis] = (corners[0][axis] + corners[1][axis] + corners[2][axis] + corners[3][axis]) / 4;
            }
            float facing = look.flatView() ? normal[2] : -(center[0] * normal[0] + center[1] * normal[1] + center[2] * normal[2]);
            outward = facing < 0 ? -1 : 1;
        }

        private void inflate(float[] corner) {
            float sideways = Math.signum(dot(corner, across));
            float upward = Math.signum(dot(corner, down));
            for (int axis = 0; axis < 3; axis++) {
                push[axis] = lift * (outward * normal[axis] + sideways * across[axis] + upward * down[axis]);
            }
        }

        private float dot(float[] corner, float[] direction) {
            return (corner[0] - center[0]) * direction[0] + (corner[1] - center[1]) * direction[1] + (corner[2] - center[2]) * direction[2];
        }
    }

    private static final class Eyes extends Quads {
        Eyes(VertexConsumer target, Look look) {
            super(target, look);
        }

        @Override
        void emit() {
            for (int axis = 0; axis < 3; axis++) {
                push[axis] = normal[axis] * look.lift() * EYES_LIFT;
            }
            for (int corner = 0; corner < 4; corner++) {
                put(corners[corner], look.glow(), u[corner], v[corner], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT);
            }
        }
    }
}
