package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class SummonReveal {
    private static final float STREAM_END = 0.4f;
    private static final float FORM_END = 0.7f;
    private static final float THIN_WIDTH = 0.3f;
    private static final float TALL_HEIGHT = 1.4f;
    private static final float POP = 0.12f;
    private static final float FORM_DARKNESS = 0.75f;
    private static final double VORTEX_RADIUS = 1.2;
    private static final double VORTEX_SPIN = 0.6;
    static final float INTRO_IN = 0.45f;
    static final float INTRO_RISE_START = 0.30f;
    static final float INTRO_RISE_END = 1.55f;
    static final float INTRO_EXIT = 1.70f;
    static final float INTRO_END = 2.20f;
    private static final double BASE_GAZE_SHARE = 0.20;
    private static final double CROWN_GAZE_SHARE = 0.78;
    private static final double FALLBACK_DISTANCE = 2.5;
    private static final float DEFAULT_ALLY_HEIGHT = 2.0f;
    private static final int MISSING_GRACE_TICKS = 6;
    private static Intro activeIntro;

    public record Stage(boolean visible, float width, float height, float darkness, float opacity) {
        static final Stage HIDDEN = new Stage(false, 0, 0, 1, 0);
        static final Stage SETTLED = new Stage(true, 1, 1, 0, 1);
    }

    static final class Intro {
        private final int entityId;
        private final ClientLevel level;
        private final long startedAt;
        private Vec3 lastBase;
        private float lastHeight;

        private Intro(int entityId, ClientLevel level, long startedAt, Vec3 lastBase, float lastHeight) {
            this.entityId = entityId;
            this.level = level;
            this.startedAt = startedAt;
            this.lastBase = lastBase;
            this.lastHeight = lastHeight;
        }

        float seconds(float partialTick) {
            return Math.max(0, (level.getGameTime() - startedAt + partialTick) / SharedConstants.TICKS_PER_SECOND);
        }

        double barsShown(float time) {
            return SummonReveal.introBars(time);
        }

        double rise(float time) {
            return SummonReveal.introRise(time);
        }

        Vec3 target(float partialTick) {
            Entity ally = level.getEntity(entityId);
            Vec3 base = ally != null ? ally.getPosition(partialTick) : lastBase;
            float height = ally != null ? Math.max(0.6f, ally.getBbHeight()) : lastHeight;
            double share = Mth.lerp(rise(seconds(partialTick)), BASE_GAZE_SHARE, CROWN_GAZE_SHARE);
            return base.add(0, height * share, 0);
        }
    }

    private SummonReveal() {
    }

    static double introBars(float time) {
        if (time <= 0 || time >= INTRO_END) {
            return 0;
        }
        return time < INTRO_IN ? CubicBezier.PICO_SUAVE.ease(time / INTRO_IN)
                : 1 - CubicBezier.PICO_SUAVE.ease(time, INTRO_EXIT, INTRO_END);
    }

    static double introRise(float time) {
        return CubicBezier.GEO_ALL_DAY.ease(time, INTRO_RISE_START, INTRO_RISE_END);
    }

    static void onAllyLook(SoulPayloads.AllyLook look) {
        if (!look.debut() || AriseScene.active()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Player player = minecraft.player;
        if (level == null || player == null || player.isDeadOrDying() || look.ownerId() != player.getId()) {
            return;
        }
        if (minecraft.getCameraEntity() != player || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        Entity ally = level.getEntity(look.entityId());
        Vec3 base = ally != null ? ally.position()
                : player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(FALLBACK_DISTANCE));
        float height = ally != null ? Math.max(0.6f, ally.getBbHeight()) : DEFAULT_ALLY_HEIGHT;
        activeIntro = new Intro(look.entityId(), level, level.getGameTime(), base, height);
    }

    public static boolean introActive() {
        return intro().isPresent();
    }

    static Optional<Intro> intro() {
        if (activeIntro == null || AriseScene.active()) {
            return Optional.empty();
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (minecraft.level != activeIntro.level || player == null || player.isDeadOrDying()
                || minecraft.getCameraEntity() != player || !minecraft.options.getCameraType().isFirstPerson()) {
            return Optional.empty();
        }
        return Optional.of(activeIntro);
    }

    public static void reset() {
        activeIntro = null;
    }

    public static Stage stage(SoulPayloads.AllyLook look, float partialTick) {
        float progress = progress(look, partialTick);
        if (progress >= 1) {
            return Stage.SETTLED;
        }
        if (progress < STREAM_END) {
            return Stage.HIDDEN;
        }
        if (progress < FORM_END) {
            float form = (progress - STREAM_END) / (FORM_END - STREAM_END);
            return new Stage(true, Mth.lerp(form, THIN_WIDTH, 1), Mth.lerp(form, TALL_HEIGHT, 1), FORM_DARKNESS + (1 - FORM_DARKNESS) * (1 - form),
                    form);
        }
        float settle = (progress - FORM_END) / (1 - FORM_END);
        float pop = 1 + POP * Mth.sin(settle * Mth.PI);
        return new Stage(true, pop, pop, FORM_DARKNESS * (1 - settle), 1);
    }

    private static float progress(SoulPayloads.AllyLook look, float partialTick) {
        return Mth.clamp((ClientSouls.gameTime() + partialTick - look.summonedAt()) / Allies.REVEAL_TICKS, 0, 1);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            reset();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        advanceIntro(minecraft, level);
        for (SoulPayloads.AllyLook look : ClientSouls.allyLooks()) {
            float progress = progress(look, 0);
            Entity ally = level.getEntity(look.entityId());
            if (progress < 1 && ally != null) {
                emit(level, look, ally, progress);
            }
        }
    }

    private static void advanceIntro(Minecraft minecraft, ClientLevel level) {
        if (activeIntro == null) {
            return;
        }
        Player player = minecraft.player;
        if (activeIntro.level != level || player == null || player.isDeadOrDying() || player.hurtTime > 0
                || AriseScene.active() || !minecraft.options.getCameraType().isFirstPerson()
                || minecraft.getCameraEntity() != player) {
            activeIntro = null;
            return;
        }
        long elapsed = level.getGameTime() - activeIntro.startedAt;
        Entity ally = level.getEntity(activeIntro.entityId);
        if (ally != null) {
            activeIntro.lastBase = ally.position();
            activeIntro.lastHeight = Math.max(0.6f, ally.getBbHeight());
        } else if (elapsed > MISSING_GRACE_TICKS) {
            activeIntro = null;
            return;
        }
        if (activeIntro.seconds(0) >= INTRO_END) {
            activeIntro = null;
            return;
        }
        minecraft.getToasts().clear();
    }

    private static void emit(ClientLevel level, SoulPayloads.AllyLook look, Entity ally, float progress) {
        Vec3 core = ally.position().add(0, ally.getBbHeight() / 2, 0);
        Entity owner = level.getEntity(look.ownerId());
        if (progress < STREAM_END && owner != null) {
            SoulStreams.stream(level, SoulStreams.hand(owner), core, progress / STREAM_END, look.color());
        }
        if (progress > STREAM_END / 2 && progress < FORM_END) {
            double closing = 1 - (progress - STREAM_END / 2) / (FORM_END - STREAM_END / 2);
            SoulStreams.vortex(level, ally.position(), VORTEX_RADIUS * closing, ally.getBbHeight(), progress * Mth.TWO_PI / VORTEX_SPIN,
                    look.color());
        }
    }
}
