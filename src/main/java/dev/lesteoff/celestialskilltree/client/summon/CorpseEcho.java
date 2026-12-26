package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.SoulFlight;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class CorpseEcho {
    private static final int ECHO_TICKS = 30;
    private static final int LYING_DEATH_TIME = 20;
    private static final float DARKEN_END = 0.35f;
    private static final float DISSOLVE_START = 0.35f;
    private static final float STREAM_START = 0.4f;
    private static final float SINK = 0.6f;
    private static final double FLIGHT_HEIGHT = 0.9;
    private static final int RISING_PARTICLES = 3;
    private static final double RISE_SPREAD = 1.0;
    private static final List<Echo> ECHOES = new ArrayList<>();

    private record Echo(SoulPayloads.SoulConversion conversion, Optional<LivingEntity> body, long startedAt) {
        float progress(float partialTick) {
            return Mth.clamp((ClientSouls.gameTime() + partialTick - startedAt) / ECHO_TICKS, 0, 1);
        }
    }

    private CorpseEcho() {
    }

    public static void start(SoulPayloads.SoulConversion conversion) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && (!conversion.result().cinematic() || !AriseScene.stages(conversion.position()))) {
            BossCorpses.retractFlames(conversion.position());
            Optional<LivingEntity> body = BossCorpses.covers(conversion.position()) ? Optional.empty() : body(level, conversion);
            ECHOES.add(new Echo(conversion, body, ClientSouls.gameTime()));
            if (flies(conversion)) {
                BossCorpses.release(conversion.position());
                SoulFlight.start(conversion.position().add(0, FLIGHT_HEIGHT, 0), ClientSouls.tint());
            }
        }
    }

    private static boolean flies(SoulPayloads.SoulConversion conversion) {
        Player player = Minecraft.getInstance().player;
        return conversion.result().success() && player.getId() == conversion.playerId();
    }

    private static Optional<LivingEntity> body(ClientLevel level, SoulPayloads.SoulConversion conversion) {
        return EntityType.byString(conversion.species()).map(type -> type.create(level))
                .filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast).map(body -> {
                    Vec3 at = conversion.position();
                    body.moveTo(at.x, at.y, at.z, conversion.yaw(), 0);
                    body.yBodyRot = body.yBodyRotO = body.yHeadRot = body.yHeadRotO = conversion.yaw();
                    body.deathTime = LYING_DEATH_TIME;
                    return body;
                });
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            ECHOES.clear();
            return;
        }
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        ECHOES.removeIf(echo -> echo.progress(0) >= 1);
        ECHOES.forEach(echo -> emit(level, echo));
    }

    private static void emit(ClientLevel level, Echo echo) {
        SoulPayloads.SoulConversion conversion = echo.conversion();
        float progress = echo.progress(0);
        if (progress > DISSOLVE_START) {
            SoulStreams.rise(level, conversion.position(), RISE_SPREAD, RISING_PARTICLES, !conversion.result().success());
        }
        if (conversion.result().success() && !flies(conversion) && progress > STREAM_START && level.getEntity(conversion.playerId()) instanceof Player player) {
            double head = (progress - STREAM_START) / (1 - STREAM_START);
            SoulStreams.stream(level, conversion.position().add(0, 0.5, 0), SoulStreams.chest(player), head, conversion.color());
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ECHOES.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        for (Echo echo : ECHOES) {
            echo.body().ifPresent(body -> drawBody(minecraft, body, echo.progress(partialTick), partialTick, camera, buffers));
        }
        buffers.endBatch();
    }

    private static void drawBody(Minecraft minecraft, LivingEntity body, float progress, float partialTick, Vec3 camera,
                                 MultiBufferSource buffers) {
        if (!(minecraft.getEntityRenderDispatcher().getRenderer(body) instanceof LivingEntityRenderer<?, ?> renderer)) {
            return;
        }
        float dissolve = progress < DISSOLVE_START ? 0 : (progress - DISSOLVE_START) / (1 - DISSOLVE_START);
        PoseStack pose = new PoseStack();
        pose.translate(body.getX() - camera.x, body.getY() - camera.y - SINK * dissolve, body.getZ() - camera.z);
        int light = LevelRenderer.getLightColor(minecraft.level, BlockPos.containing(body.position()));
        HologramRenderer.draw(body, renderer, partialTick, pose, buffers, light,
                new HologramRenderer.Shade(shadow(progress, dissolve), 1, 1 - dissolve, true, false));
    }

    private static int shadow(float progress, float dissolve) {
        int light = Math.round(255 * (1 - Math.min(1, progress / DARKEN_END)));
        int alpha = Math.round(255 * (1 - dissolve));
        return alpha << 24 | light << 16 | light << 8 | light;
    }
}
