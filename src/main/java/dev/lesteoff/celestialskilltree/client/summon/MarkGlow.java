package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.progression.MarkPhase;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Vector4f;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class MarkGlow {
    private static final ResourceLocation SHADER = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "mark_outline");
    private static final int HALTED_VEIN = 0x8F89A6;
    private static final int DYING_VEIN = 0xFF5348;
    private static final int INITIAL_BYTES = 8192;
    private static final float REFERENCE_LINES = 360;
    private static final float THICKNESS = 1.8f;
    private static final float RIM = 1.6f;
    private static final float WIDEST_SWELL = 2;
    private static final double RECEDE_SECONDS = 0.65;
    private static final double BIRTH_SECONDS = 0.5;
    private static final double CLOSING_SECONDS = 0.42;
    private static final double PULSE_RATE = 1 / 0.21;
    private static final double SHAKE_RATE = 1 / 0.045;
    private static final Map<ResourceLocation, ByteBufferBuilder> MEMORY = new HashMap<>();
    private static ShaderInstance shader;
    private static RenderTarget silhouette;

    private record Look(int vein, double share, double born, double swell, double heat, double smoke, boolean shaking) {
        static Look of(MarkWatch.View view) {
            boolean still = ClientConfig.REDUCED_MOTION.get();
            double receded = view.phase() != MarkPhase.LOST ? 0 : still ? 1 : CubicBezier.PICO_SUAVE.ease(view.phaseSeconds() / RECEDE_SECONDS);
            double born = still ? 1 : CubicBezier.FREIO_LONGO.ease(view.bornSeconds() / BIRTH_SECONDS);
            double swell = 1;
            double heat = 0;
            if (view.phase() == MarkPhase.FULL) {
                double closed = still ? 1 : Math.min(1, view.phaseSeconds() / CLOSING_SECONDS);
                double pulse = Math.sin(view.smokeSeconds() * PULSE_RATE);
                swell = 1.22 + 0.1 * pulse + 0.4 * Math.sin(closed * Math.PI);
                heat = 0.5 + 0.3 * pulse + (1 - closed) * 2;
            }
            return new Look(vein(view.phase()), view.progress() * (1 - receded), born, swell, heat, view.smokeSeconds(),
                    view.phase() == MarkPhase.FAR && !still);
        }

        private static int vein(MarkPhase phase) {
            return switch (phase) {
                case STUCK -> HALTED_VEIN;
                case FAR, LOST -> DYING_VEIN;
                default -> ClientSouls.tint();
            };
        }
    }

    private MarkGlow() {
    }

    @SubscribeEvent
    public static void onShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER, DefaultVertexFormat.POSITION), loaded -> shader = loaded);
    }

    public static void render() {
        Minecraft minecraft = Minecraft.getInstance();
        if (shader == null || minecraft.level == null) {
            return;
        }
        MarkWatch.view().filter(view -> view.phase() != MarkPhase.TAKEN).ifPresent(view -> {
            Entity marked = minecraft.level.getEntity(view.entityId());
            Look look = Look.of(view);
            if (marked != null && look.share() > 0) {
                ScreenAnchor.frame().ifPresent(frame -> render(minecraft, marked, frame, look));
            }
        });
    }

    private static void render(Minecraft minecraft, Entity marked, ScreenAnchor.Frame frame, Look look) {
        Vec3 feet = marked.getPosition(frame.partialTick()).subtract(frame.camera());
        Vector4f ground = frame.clip(feet.x, feet.y, feet.z);
        if (ground.w() <= 0) {
            return;
        }
        Tracing tracing = new Tracing(frame, feet.y, marked.getBbHeight());
        trace(minecraft, marked, frame.partialTick(), feet, tracing);
        Window window = minecraft.getWindow();
        RenderTarget main = minecraft.getMainRenderTarget();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(frame.projection(), VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.getModelViewStack().pushMatrix().set(frame.view());
        RenderSystem.applyModelViewMatrix();
        try {
            prepareSilhouette(window.getWidth(), window.getHeight());
            tracing.draw();
        } finally {
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            main.bindWrite(true);
        }
        paint(tracing, look, window, ground, frame.projection().m11());
    }

    @SuppressWarnings("unchecked")
    private static void trace(Minecraft minecraft, Entity marked, float partialTick, Vec3 feet, Tracing tracing) {
        EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) minecraft.getEntityRenderDispatcher().getRenderer(marked);
        Vec3 offset = renderer.getRenderOffset(marked, partialTick);
        PoseStack pose = new PoseStack();
        pose.translate(feet.x + offset.x, feet.y + offset.y, feet.z + offset.z);
        renderer.render(marked, Mth.rotLerp(partialTick, marked.yRotO, marked.getYRot()), partialTick, pose, tracing, LightTexture.FULL_BRIGHT);
    }

    private static void prepareSilhouette(int width, int height) {
        if (silhouette == null) {
            silhouette = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            silhouette.setClearColor(0, 0, 0, 0);
        } else if (silhouette.width != width || silhouette.height != height) {
            silhouette.resize(width, height, Minecraft.ON_OSX);
        }
        silhouette.clear(Minecraft.ON_OSX);
        silhouette.bindWrite(true);
    }

    private static void paint(Tracing tracing, Look look, Window window, Vector4f ground, float focal) {
        float unit = Math.max(1, window.getHeight() / REFERENCE_LINES);
        float margin = (THICKNESS * WIDEST_SWELL + RIM + 1) * unit;
        shader.setSampler("Silhouette", silhouette.getColorTextureId());
        shader.safeGetUniform("Unit").set(unit);
        shader.safeGetUniform("Thickness").set((float) (THICKNESS * look.swell()) * unit);
        shader.safeGetUniform("Rim").set(RIM * unit);
        shader.safeGetUniform("Feet").set((ground.x() / ground.w() + 1) / 2 * window.getWidth(), (ground.y() / ground.w() + 1) / 2 * window.getHeight());
        shader.safeGetUniform("Span").set(focal * window.getHeight() / 2 / ground.w());
        shader.safeGetUniform("Share").set((float) look.share());
        shader.safeGetUniform("Born").set((float) look.born());
        shader.safeGetUniform("Heat").set((float) look.heat());
        shader.safeGetUniform("Smoke").set((float) look.smoke());
        shader.safeGetUniform("Shake").set(look.shaking() ? Math.round(Math.sin(look.smoke() * SHAKE_RATE)) * unit : 0);
        shader.safeGetUniform("Vein").set(FastColor.ARGB32.red(look.vein()) / 255f, FastColor.ARGB32.green(look.vein()) / 255f,
                FastColor.ARGB32.blue(look.vein()) / 255f);
        RenderSystem.setShader(() -> shader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        tracing.around(quad, 2 * margin / window.getWidth(), 2 * margin / window.getHeight());
        BufferUploader.drawWithShader(quad.buildOrThrow());
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static final class Tracing implements MultiBufferSource {
        private final Map<ResourceLocation, BufferBuilder> started = new HashMap<>();
        private final ScreenAnchor.Frame frame;
        private final double floor;
        private final float height;
        private float left = 1;
        private float right = -1;
        private float bottom = 1;
        private float top = -1;

        private Tracing(ScreenAnchor.Frame frame, double floor, float height) {
            this.frame = frame;
            this.floor = floor;
            this.height = height;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            boolean skin = type.mode() == VertexFormat.Mode.QUADS && !type.toString().contains("energy_swirl");
            return HologramRenderer.textureOf(type).filter(texture -> skin).<VertexConsumer>map(texture -> new Trace(this, started.computeIfAbsent(texture,
                    key -> new BufferBuilder(MEMORY.computeIfAbsent(key, unused -> new ByteBufferBuilder(INITIAL_BYTES)),
                            VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)))).orElse(HologramRenderer.Discard.INSTANCE);
        }

        private int heightOf(float y) {
            return Mth.clamp(Math.round((float) (y - floor) / height * 255), 0, 255);
        }

        private void reach(float x, float y, float z) {
            Vector4f clip = frame.clip(x, y, z);
            if (clip.w() <= 0) {
                left = bottom = -1;
                right = top = 1;
                return;
            }
            left = Math.min(left, clip.x() / clip.w());
            right = Math.max(right, clip.x() / clip.w());
            bottom = Math.min(bottom, clip.y() / clip.w());
            top = Math.max(top, clip.y() / clip.w());
        }

        private void draw() {
            RenderSystem.setShader(GameRenderer::getRendertypeOutlineShader);
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            started.forEach((texture, builder) -> {
                MeshData mesh = builder.build();
                if (mesh != null) {
                    RenderSystem.setShaderTexture(0, texture);
                    BufferUploader.drawWithShader(mesh);
                }
            });
            RenderSystem.enableCull();
        }

        private void around(BufferBuilder quad, float marginX, float marginY) {
            quad.addVertex(left - marginX, bottom - marginY, 0);
            quad.addVertex(right + marginX, bottom - marginY, 0);
            quad.addVertex(right + marginX, top + marginY, 0);
            quad.addVertex(left - marginX, top + marginY, 0);
        }
    }

    private record Trace(Tracing tracing, VertexConsumer target) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            tracing.reach(x, y, z);
            target.addVertex(x, y, z).setColor(tracing.heightOf(y), 0, 0, 255);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            target.setUv(u, v);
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
}
