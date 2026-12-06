package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class HologramRenderer {
    private static final int ALPHA = 255;
    private static final float LIGHTEN = 0.2f;
    private static final float PIXEL = 1 / 16f;
    private static final float LIFT_PIXELS = 1f;
    private static final float EYE_LIFT_BOOST = 1.2f;
    private static final Map<RenderType, Optional<ResourceLocation>> TEXTURE_OF = new HashMap<>();
    private static final TextureReader TEXTURES = TextureReader.create();
    private static Shadowed drawing;
    private static boolean routing;

    private HologramRenderer() {
    }

    public static boolean render(Entity entity, EntityRenderer<?> renderer, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                 int light) {
        Optional<SoulPayloads.AllyLook> look = ClientSouls.allyLook(entity.getId());
        if (look.isEmpty()) {
            return false;
        }
        SummonReveal.Stage stage = SummonReveal.stage(look.get(), partialTick);
        if (stage.visible()) {
            draw(entity, renderer, partialTick, pose, buffers, light,
                    new Shade(tint(look.get().color(), stage.darkness(), stage.opacity()), stage.width(), stage.height(), false, true));
        }
        return true;
    }

    public record Shade(int argb, float width, float height, boolean plainOverlay, boolean armored) {
    }

    public static void draw(Entity entity, EntityRenderer<?> renderer, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                            Shade shade) {
        draw(entity, renderer, partialTick, pose, buffers, light, shade, new ShadowBuffers());
    }

    @SuppressWarnings("unchecked")
    static void draw(Entity entity, EntityRenderer<?> renderer, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                     Shade shade, ShadowBuffers target) {
        pose.pushPose();
        try {
            pose.scale(shade.width(), shade.height(), shade.width());
            float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
            float pixel = pose.last().pose().getScale(new Vector3f()).y() * PIXEL;
            Shadowed outer = drawing;
            ShadowBuffers own = outer == null ? target : outer.inner();
            drawing = new Shadowed(outer == null ? buffers : outer.main(), own, shade, armorLook(shade, pixel));
            try {
                ((EntityRenderer<Entity>) renderer).render(entity, yaw, partialTick, pose, drawing, light);
            } finally {
                drawing = outer;
                if (outer == null) {
                    own.draw();
                }
            }
        } finally {
            pose.popPose();
        }
    }

    @SuppressWarnings("unchecked")
    static void drawEyes(Entity entity, EntityRenderer<?> renderer, float partialTick, PoseStack pose, MultiBufferSource buffers,
                         int glowArgb, ResourceLocation overrideTexture, double minHeadY) {
        pose.pushPose();
        try {
            float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
            float pixel = pose.last().pose().getScale(new Vector3f()).y() * PIXEL;
            ShadowArmor.Look look = new ShadowArmor.Look(glowArgb, glowArgb, LIFT_PIXELS * pixel * EYE_LIFT_BOOST,
                    RenderSystem.getVertexSorting() == VertexSorting.ORTHOGRAPHIC_Z);
            ShadowBuffers emissive = new ShadowBuffers();
            ShadowBuffers fallback = new ShadowBuffers();
            EyePass pass = new EyePass(emissive, fallback, look, overrideTexture, minHeadY);
            Shadowed outer = drawing;
            drawing = null;
            try {
                ((EntityRenderer<Entity>) renderer).render(entity, yaw, partialTick, pose, pass, LightTexture.FULL_BRIGHT);
            } finally {
                drawing = outer;
                if (!emissive.isEmpty()) {
                    emissive.draw();
                    fallback.discard();
                } else {
                    fallback.draw();
                }
            }
        } finally {
            pose.popPose();
        }
    }

    public static Optional<VertexConsumer> reroute(MultiBufferSource source, RenderType type) {
        return drawing == null || routing || drawing.main() != source ? Optional.empty() : Optional.of(drawing.getBuffer(type));
    }

    public static int tint(int rgb, float darkness, float opacity) {
        float keep = 1 - darkness;
        int peak = Math.max(1, Math.max((rgb >> 16) & 0xFF, Math.max((rgb >> 8) & 0xFF, rgb & 0xFF)));
        int red = Math.round(vivid((rgb >> 16) & 0xFF, peak) * keep);
        int green = Math.round(vivid((rgb >> 8) & 0xFF, peak) * keep);
        int blue = Math.round(vivid(rgb & 0xFF, peak) * keep);
        return Math.round(ALPHA * opacity) << 24 | red << 16 | green << 8 | blue;
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            ClientSouls.forgetAlly(event.getEntity().getId());
        }
    }

    private static ShadowArmor.Look armorLook(Shade shade, float pixel) {
        return armorLook(shade.argb(), pixel);
    }

    static ShadowArmor.Look armorLook(int argb, float pixel) {
        return new ShadowArmor.Look(argb | 0xFFFFFF, argb, LIFT_PIXELS * pixel,
                RenderSystem.getVertexSorting() == VertexSorting.ORTHOGRAPHIC_Z);
    }

    private static int vivid(int channel, int peak) {
        int full = channel * 255 / peak;
        return Math.round(full + (255 - full) * LIGHTEN);
    }

    private static Optional<ResourceLocation> textureOf(RenderType type) {
        boolean readable = type.format() == DefaultVertexFormat.NEW_ENTITY && !type.toString().contains("glint");
        return readable ? TEXTURE_OF.computeIfAbsent(type, TEXTURES::texture) : Optional.empty();
    }

    private static boolean eyesLayer(RenderType type) {
        String name = type.toString();
        return name.contains("[eyes:") || name.contains("emissive");
    }

    private record Shadowed(MultiBufferSource main, ShadowBuffers inner, Shade shade, ShadowArmor.Look look) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            boolean outer = routing;
            routing = true;
            try {
                return shadow(type);
            } finally {
                routing = outer;
            }
        }

        private VertexConsumer shadow(RenderType type) {
            Optional<ResourceLocation> texture = textureOf(type);
            if (!shade.armored()) {
                return tinted(texture.map(RenderType::entityTranslucent).orElse(type));
            }
            if (eyesLayer(type)) {
                return texture.flatMap(ShadowTextures::eyes)
                        .<VertexConsumer>map(eyes -> ShadowArmor.eyes(inner.getBuffer(RenderType.eyes(eyes)), look))
                        .orElse(Discard.INSTANCE);
            }
            if (type.mode() != VertexFormat.Mode.QUADS) {
                return tinted(type);
            }
            return texture.flatMap(ShadowTextures::skin)
                    .map(skin -> ShadowArmor.skin(inner.getBuffer(RenderType.entityTranslucent(skin)), look))
                    .orElseGet(() -> tinted(type));
        }

        private VertexConsumer tinted(RenderType type) {
            VertexConsumer buffer = inner.getBuffer(type);
            return type.format().contains(VertexFormatElement.COLOR) ? new TintedVertices(buffer, shade.argb(), shade.plainOverlay()) : buffer;
        }
    }

    private record EyePass(ShadowBuffers emissive, ShadowBuffers fallback, ShadowArmor.Look look,
                           ResourceLocation overrideTexture, double minHeadY) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            if (type.mode() != VertexFormat.Mode.QUADS) {
                return Discard.INSTANCE;
            }
            Optional<ResourceLocation> texture = textureOf(type);
            if (texture.isEmpty()) {
                return Discard.INSTANCE;
            }
            if (overrideTexture != null) {
                return eyesLayer(type) ? Discard.INSTANCE
                        : ShadowArmor.eyes(emissive.getBuffer(RenderType.eyes(overrideTexture)), look);
            }
            if (eyesLayer(type)) {
                return ShadowTextures.eyes(texture.get())
                        .<VertexConsumer>map(eyes -> new HeadClip(ShadowArmor.eyes(emissive.getBuffer(RenderType.eyes(eyes)), look), minHeadY))
                        .orElse(Discard.INSTANCE);
            }
            return ShadowTextures.features(texture.get())
                    .<VertexConsumer>map(eyes -> new HeadClip(ShadowArmor.eyes(fallback.getBuffer(RenderType.eyes(eyes)), look), minHeadY))
                    .orElse(Discard.INSTANCE);
        }
    }

    private static final class HeadClip implements VertexConsumer {
        private final VertexConsumer inner;
        private final double minY;
        private final float[][] corners = new float[4][3];
        private final int[] colors = new int[4];
        private final float[] u = new float[4];
        private final float[] v = new float[4];
        private final int[] overlay = new int[4];
        private final int[] light = new int[4];
        private final float[][] normals = new float[4][3];
        private int filled;

        private HeadClip(VertexConsumer inner, double minY) {
            this.inner = inner;
            this.minY = minY;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            corners[filled][0] = x;
            corners[filled][1] = y;
            corners[filled][2] = z;
            colors[filled] = -1;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            colors[filled] = alpha << 24 | red << 16 | green << 8 | blue;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u[filled] = u;
            this.v[filled] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay[filled] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light[filled] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            normals[filled][0] = x;
            normals[filled][1] = y;
            normals[filled][2] = z;
            if (++filled == 4) {
                filled = 0;
                double centerY = (corners[0][1] + corners[1][1] + corners[2][1] + corners[3][1]) * 0.25;
                if (centerY >= minY) {
                    for (int corner = 0; corner < 4; corner++) {
                        int c = colors[corner];
                        inner.addVertex(corners[corner][0], corners[corner][1], corners[corner][2])
                                .setColor(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, c >>> 24)
                                .setUv(u[corner], v[corner])
                                .setUv1(overlay[corner] & 0xFFFF, overlay[corner] >>> 16)
                                .setUv2(light[corner] & 0xFFFF, light[corner] >>> 16)
                                .setNormal(normals[corner][0], normals[corner][1], normals[corner][2]);
                    }
                }
            }
            return this;
        }
    }

    private enum Discard implements VertexConsumer {
        INSTANCE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    private record TintedVertices(VertexConsumer inner, int argb, boolean plainOverlay) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            inner.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            inner.setColor(scale(red, argb >> 16), scale(green, argb >> 8), scale(blue, argb), scale(alpha, argb >>> 24));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            inner.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            if (plainOverlay) {
                inner.setOverlay(OverlayTexture.NO_OVERLAY);
            } else {
                inner.setUv1(u, v);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            inner.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            inner.setNormal(x, y, z);
            return this;
        }

        private static int scale(int channel, int factor) {
            return channel * (factor & 0xFF) / 255;
        }
    }

    private record TextureReader(Method state, Field textureState, Method cutoutTexture) {
        static TextureReader create() {
            try {
                ClassLoader loader = HologramRenderer.class.getClassLoader();
                Class<?> composite = Class.forName("net.minecraft.client.renderer.RenderType$CompositeRenderType", false, loader);
                Class<?> compositeState = Class.forName("net.minecraft.client.renderer.RenderType$CompositeState", false, loader);
                return new TextureReader(ObfuscationReflectionHelper.findMethod(composite, "state"),
                        ObfuscationReflectionHelper.findField(compositeState, "textureState"),
                        ObfuscationReflectionHelper.findMethod(RenderStateShard.EmptyTextureStateShard.class, "cutoutTexture"));
            } catch (ReflectiveOperationException | RuntimeException unsupported) {
                CelestialSkillTree.LOGGER.warn("Allies render tinted only: the render type texture cannot be read", unsupported);
                return new TextureReader(null, null, null);
            }
        }

        @SuppressWarnings("unchecked")
        Optional<ResourceLocation> texture(RenderType type) {
            if (state == null || !state.getDeclaringClass().isInstance(type)) {
                return Optional.empty();
            }
            try {
                Object shard = textureState.get(state.invoke(type));
                return (Optional<ResourceLocation>) cutoutTexture.invoke(shard);
            } catch (ReflectiveOperationException | RuntimeException unreadable) {
                CelestialSkillTree.LOGGER.warn("Ally {} renders tinted only: its texture cannot be read", type, unreadable);
                return Optional.empty();
            }
        }
    }
}
