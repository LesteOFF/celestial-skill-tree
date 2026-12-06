package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import dev.lesteoff.celestialskilltree.effects.summon.AriseStaging;
import dev.lesteoff.celestialskilltree.mixin.WitherBossAccessor;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class BossCorpses {
    private static final float SOUL_OPACITY = 0.62f;
    private static final double BOB = 0.05;
    private static final float BOB_SPEED = 0.05f;
    private static final int APPEAR_DELAY = 20;
    private static final float FADE_TICKS = 15;
    private static final float EYE_WHITEN = 0.45f;
    private static final float EYE_HEAD_SHARE = 0.62f;
    private static final ResourceLocation WITHER_EYES = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID,
            "textures/entity/arise/wither_eyes.png");
    private static final List<Corpse> CORPSES = new ArrayList<>();

    static final class Corpse {
        private SoulPayloads.BossCorpse payload;
        private final LivingEntity body;
        private final AriseStaging staging;
        private final long shownAt;
        private final AriseFlames flames;
        private long heldThrough = -1;
        private long removedAt = -1;

        private Corpse(SoulPayloads.BossCorpse payload, LivingEntity body, long shownAt) {
            this.payload = payload;
            this.body = body;
            this.staging = AriseStaging.of(payload.species());
            this.shownAt = shownAt;
            this.flames = new AriseFlames(body, payload, shownAt);
        }

        Vec3 position() {
            return payload.position();
        }

        float height() {
            return body.getBbHeight();
        }

        float width() {
            return body.getBbWidth();
        }

        private float presence(float partialTick) {
            float now = ClientSouls.gameTime() + partialTick;
            float shown = Mth.clamp((now - shownAt - APPEAR_DELAY) / FADE_TICKS, 0, 1);
            long leaving = removedAt >= 0 ? removedAt : payload.window().expiresAt();
            float left = held(now) ? 1 : Mth.clamp((leaving - now) / FADE_TICKS, 0, 1);
            return Math.min(shown, left);
        }

        private boolean held(double now) {
            return removedAt < 0 && now < heldThrough;
        }

        private boolean available(long now) {
            return removedAt < 0 && now < payload.window().expiresAt();
        }

        private boolean advance(ClientLevel level, long now) {
            if (body.level() != level) {
                return false;
            }
            boolean staged = AriseScene.stages(position());
            boolean available = available(now);
            flames.tick(level, payload, staged, available, now);
            body.tickCount++;
            return available || staged || held(now) || flames.retracting(now);
        }
    }

    record Look(float slump, float headJolt, float stare, float starePitch, float corruption, float opacity, Vec3 shake, Vec3 contact,
                int color) {
        static Look resting(float opacity, Vec3 contact) {
            return new Look(1, 0, 0, 0, 0, opacity, Vec3.ZERO, contact, 0);
        }
    }

    private BossCorpses() {
    }

    public static void accept(SoulPayloads.BossCorpse payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Corpse current = find(payload.position()).orElse(null);
        if (payload.removed()) {
            if (current != null) {
                current.removedAt = ClientSouls.gameTime();
            }
            return;
        }
        if (current != null && current.body.level() == level && current.payload.openedAt() == payload.openedAt()) {
            current.payload = payload;
            current.heldThrough = -1;
            return;
        }
        CORPSES.remove(current);
        EntityType.byString(payload.species()).map(type -> type.create(level)).filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast)
                .ifPresent(body -> CORPSES.add(new Corpse(payload, place(body, payload), ClientSouls.gameTime())));
    }

    public static boolean covers(Vec3 position) {
        return find(position).isPresent();
    }

    static Optional<Corpse> find(Vec3 position) {
        return CORPSES.stream().filter(corpse -> corpse.position().equals(position)).findFirst();
    }

    static void release(Vec3 position) {
        find(position).ifPresent(corpse -> corpse.removedAt = ClientSouls.gameTime());
    }

    static void retractFlames(Vec3 position) {
        find(position).ifPresent(corpse -> corpse.flames.retract(ClientSouls.gameTime()));
    }

    static void beginRitual(Vec3 position, int walkDelay) {
        long now = ClientSouls.gameTime();
        find(position).ifPresent(corpse -> {
            corpse.heldThrough = now + AriseCinematics.SUCCESS_END_TICK + AriseCinematics.RESIST_TICKS + walkDelay
                    + SharedConstants.TICKS_PER_SECOND;
            corpse.flames.retract(now);
        });
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            CORPSES.clear();
            return;
        }
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        long now = level.getGameTime();
        CORPSES.removeIf(corpse -> !corpse.advance(level, now));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || CORPSES.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        for (Corpse corpse : CORPSES) {
            Look look = AriseScene.look(corpse, partialTick)
                    .orElseGet(() -> Look.resting(corpse.presence(partialTick), corpse.position()));
            draw(minecraft, corpse, look, partialTick, camera, buffers);
        }
        buffers.endBatch();
    }

    private static LivingEntity place(LivingEntity body, SoulPayloads.BossCorpse payload) {
        Vec3 at = payload.position();
        body.moveTo(at.x, at.y, at.z, payload.yaw(), 0);
        body.yBodyRot = body.yBodyRotO = body.yHeadRot = body.yHeadRotO = payload.yaw();
        return body;
    }

    private static void draw(Minecraft minecraft, Corpse corpse, Look look, float partialTick, Vec3 camera,
                             MultiBufferSource.BufferSource buffers) {
        if (look.opacity() <= 0 || !(minecraft.getEntityRenderDispatcher().getRenderer(corpse.body) instanceof LivingEntityRenderer<?, ?> renderer)) {
            return;
        }
        LivingEntity body = corpse.body;
        AriseStaging staging = corpse.staging;
        float headPitch = Mth.lerp(look.stare(), staging.headDrop() * look.slump(), look.starePitch());
        bowHeads(body, headPitch, look.headJolt());
        float yaw = corpse.payload.yaw();
        double bob = Math.sin((ClientSouls.gameTime() + partialTick) * BOB_SPEED) * BOB;
        PoseStack pose = new PoseStack();
        pose.translate(body.getX() - camera.x + look.shake().x, body.getY() - camera.y + (staging.hover() + bob) * look.slump(),
                body.getZ() - camera.z + look.shake().z);
        float chest = corpse.height() / 2;
        pose.translate(0, chest, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(staging.bodyTilt() * look.slump()));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -chest, 0);
        HologramRenderer.Shade soul = soul(staging, look.corruption() > 0 ? 1 : look.opacity());
        if (look.corruption() <= 0) {
            HologramRenderer.draw(body, renderer, partialTick, pose, buffers, LightTexture.FULL_BRIGHT, soul);
            return;
        }
        Vec3 floor = corpse.position().subtract(camera).add(look.shake());
        Vec3 origin = look.contact().subtract(camera).add(look.shake());
        CorruptionLayer.Front front = CorruptionLayer.Front.spreading(origin, floor, body.getBbWidth(), corpse.height(),
                look.corruption(), 1 - look.opacity());
        int light = minecraft.getEntityRenderDispatcher().getPackedLightCoords(body, partialTick);
        CorruptionLayer.draw(body, renderer, partialTick, pose, buffers, light, soul, front, HologramRenderer.tint(look.color(), 0, 1));
        float eyeGlow = front.reached(floor.add(0, corpse.height() * AriseHand.CROWN_SHARE, 0));
        if (eyeGlow > 0) {
            ResourceLocation eyes = body instanceof WitherBoss ? WITHER_EYES : null;
            int color = eyeGlowColor(look.color() != 0 ? look.color() : staging.soulTint(), eyeGlow);
            HologramRenderer.drawEyes(body, renderer, partialTick, pose, buffers, color, eyes, floor.y + corpse.height() * EYE_HEAD_SHARE);
        }
    }

    private static int eyeGlowColor(int rgb, float glow) {
        int bright = HologramRenderer.tint(rgb, 0, 1);
        int red = Math.round(Mth.lerp(EYE_WHITEN, (bright >> 16) & 0xFF, 255) * glow);
        int green = Math.round(Mth.lerp(EYE_WHITEN, (bright >> 8) & 0xFF, 255) * glow);
        int blue = Math.round(Mth.lerp(EYE_WHITEN, bright & 0xFF, 255) * glow);
        return Math.round(255 * glow) << 24 | red << 16 | green << 8 | blue;
    }

    private static HologramRenderer.Shade soul(AriseStaging staging, float opacity) {
        return new HologramRenderer.Shade(HologramRenderer.tint(staging.soulTint(), 0, SOUL_OPACITY * opacity), 1, 1, true, false);
    }

    private static void bowHeads(LivingEntity body, float pitch, float jolt) {
        float center = pitch + jolt;
        body.setXRot(center);
        body.xRotO = center;
        if (body instanceof WitherBoss wither) {
            WitherBossAccessor heads = (WitherBossAccessor) wither;
            float[] xRot = heads.celestialskilltree$xRotHeads();
            float[] yRot = heads.celestialskilltree$yRotHeads();
            if (xRot.length >= 2 && yRot.length >= 2) {
                xRot[0] = pitch + jolt * 1.15f;
                xRot[1] = pitch + jolt * 0.9f;
                yRot[0] = body.yBodyRot - jolt * 0.25f;
                yRot[1] = body.yBodyRot + jolt * 0.25f;
            } else {
                Arrays.fill(xRot, center);
                Arrays.fill(yRot, body.yBodyRot);
            }
        }
    }
}
