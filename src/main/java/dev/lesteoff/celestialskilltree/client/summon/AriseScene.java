package dev.lesteoff.celestialskilltree.client.summon;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.PlayerGestures;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import dev.lesteoff.celestialskilltree.effects.summon.AriseStaging;
import dev.lesteoff.celestialskilltree.mixin.WalkAnimationStateAccessor;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.util.TriState;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class AriseScene {
    private static final String TOUCH = "arise_touch";
    private static final String KNEEL = "arise_kneel";
    private static final String RECOIL = "arise_recoil";
    private static final String PRESS = "arise_press";
    private static final Map<String, Integer> CUES = loadCues(TOUCH);
    private static final Map<String, Integer> RECOIL_CUES = loadCues(RECOIL);
    private static final Map<String, Integer> PRESS_CUES = loadCues(PRESS);
    private static final float TURN_BODY = cue("turnBody");
    private static final float LOOK_AT_BOSS = cue("lookAtBoss");
    private static final float WALK_START = cue("walkStart");
    static final float RAISE_START = cue("raise");
    static final float WALK_END = cue("walkEnd");
    static final float INSPECT_AT = cue("inspect");
    static final float FIRST_REACH = cue("firstReach");
    static final float WITHDRAW_START = cue("withdraw");
    static final float STEP_START = cue("stepIn");
    static final float REACH_AGAIN = cue("reachAgain");
    static final float CONTACT_AT = cue("contact");
    static final float FLINCH_AT = cue("flinch");
    static final float RECOVER_AT = cue("settled");
    static final float LOWER_START = cue("lower");
    static final float RETURN_AT = seconds(AriseCinematics.RETURN_TICK);
    static final float END_AT = seconds(AriseCinematics.END_TICK);
    static final float REJECT_AT = cue("rejected");
    static final float REJECT_PEAK = REJECT_AT + seconds(RECOIL_CUES.get("retreat"));
    static final float REJECT_SETTLED = REJECT_AT + seconds(RECOIL_CUES.get("guard"));
    static final float ABSORB_START = REJECT_AT + pressCue("absorb");
    static final float STARTLE_AT = REJECT_AT + pressCue("startle");
    static final float SHAKE_START = REJECT_AT + pressCue("shakeStart");
    static final float SHAKE_END = REJECT_AT + pressCue("shakeEnd");
    static final float SUCCESS_EXIT_AT = REJECT_AT + pressCue("relief");
    static final float SUCCESS_END_AT = REJECT_AT + pressCue("end");
    static final float DISSOLVE_END = STARTLE_AT;
    private static final double STEP_LENGTH = 0.85;
    private static final double STATIONARY_DISTANCE = 0.01;
    private static final double MIN_WALK_SECONDS = 0.62;
    private static final float VANILLA_WALK_ANGLE = (float) (Math.PI / 0.6662f);
    private static final float MAX_LEG_SWING = 0.54f;
    static final float CORRUPTED_AT = 6.6f;
    static final float RESIST_START = 5.55f;
    static final float RESIST_PEAK = 6.15f;
    static final float RESIST_YIELD = 7.05f;
    private static final float RESIST_SHAKE_END = 5.95f;
    private static final float RESIST_CORRUPTION = 0.24f;
    private static final double RESIST_SHAKE = 0.016;
    private static final int RESIST_HOLD_TICK = 114;
    private static final float RESIST_VOLUME = 0.85f;
    private static final float RESIST_PITCH = 0.72f;
    private static final float OBSERVER_BEAM_RATE = 0.75f;
    private static final float HEAD_LIFT_START = 6.2f;
    private static final float FAIL_PEAK = REJECT_AT;
    private static final float FAIL_SHAKE = 0.2f;
    private static final float FAIL_CORRUPTION = 0.5f;
    private static final double SHAKE = 0.04;
    private static final float DEFAULT_HEIGHT = 2;
    private static final double SMOKE_SPREAD = 1.6;
    private static final float WISP_RATE = 0.9f;
    private static final float TOUCH_VOLUME = 0.9f;
    private static final float TOUCH_PITCH = 0.6f;
    private static final float HUSH_FLOOR = 0.08f;
    private static final float HUSH_EPSILON = 0.005f;
    private static final float HEAD_JOLT_PEAK = FLINCH_AT + 0.06f;
    private static final float HEAD_JOLT_END = RECOVER_AT + 0.25f;
    private static final float HEAD_JOLT_DEGREES = -22f;
    private static final double VORTEX_START_RADIUS = 0.26;
    private static final double VORTEX_END_RADIUS = 0.05;
    private static final double VORTEX_START_LENGTH = 0.36;
    private static final double VORTEX_END_LENGTH = 0.08;
    private static final double VORTEX_SPIN = 9.0;
    private static final double VORTEX_CAMERA_CLEARANCE = 0.38;
    private static final double GROUND_SNAP = 1000;
    private static final EntityDataAccessor<Byte> SKIN_PARTS = skinParts();
    private static final Map<Integer, Scene> SCENES = new HashMap<>();
    private static float soundScale = 1;

    private AriseScene() {
    }

    static final class Scene {
        private final SoulPayloads.AriseCinematic cinematic;
        private final long startedAt;
        private final ClientLevel level;
        private final Vec3 start;
        private final Vec3 outward;
        private final float startYaw;
        private final float startPitch;
        private final int steps;
        private final double walkDuration;
        private final AriseStaging staging;
        private final Optional<RemotePlayer> actor;
        private float previous;
        private double footDrop;
        private float frameTime;

        private Scene(SoulPayloads.AriseCinematic cinematic, ClientLevel level, Vec3 start, float yaw, float pitch, Optional<RemotePlayer> actor) {
            this.cinematic = cinematic;
            this.level = level;
            this.startedAt = level.getGameTime();
            this.start = start;
            this.actor = actor;
            this.staging = AriseStaging.of(cinematic.species());
            Vec3 fromCorpse = cinematic.ready().subtract(cinematic.corpse());
            this.outward = fromCorpse.multiply(1, 0, 1).normalize();
            this.startYaw = yaw;
            this.startPitch = pitch;
            double distance = start.subtract(walkTarget()).horizontalDistance();
            this.steps = distance < STATIONARY_DISTANCE ? 0 : Math.max(1, (int) Math.round(distance / STEP_LENGTH));
            double scripted = WALK_END - WALK_START;
            this.walkDuration = cinematic.walkDelay() > 0 ? scripted
                    : Mth.clamp(distance / AriseCinematics.APPROACH_SPEED, MIN_WALK_SECONDS, scripted);
        }

        float seconds(float partialTick) {
            return scripted((level.getGameTime() - startedAt + partialTick) / SharedConstants.TICKS_PER_SECOND);
        }

        private float scripted(float real) {
            float delay = AriseScene.seconds(cinematic.walkDelay());
            float stretched = RAISE_START - WALK_START;
            if (real <= WALK_START) {
                return real;
            }
            if (real <= RAISE_START + delay) {
                return WALK_START + (real - WALK_START) * stretched / (stretched + delay);
            }
            return real - delay;
        }

        float frameTime() {
            return frameTime;
        }

        private int scriptTicks() {
            return Math.round(seconds(0) * SharedConstants.TICKS_PER_SECOND);
        }

        float height() {
            return BossCorpses.find(cinematic.corpse()).map(BossCorpses.Corpse::height).orElse(DEFAULT_HEIGHT);
        }

        float width() {
            return BossCorpses.find(cinematic.corpse()).map(BossCorpses.Corpse::width).orElse(1.0f);
        }

        double frontRadius() {
            return Math.max(width() * 0.5, staging.chestSurface());
        }

        private Vec3 walkTarget() {
            return kneels() ? cinematic.end() : cinematic.ready();
        }

        Vec3 chest() {
            return cinematic.corpse().add(0, height() * staging.touchHeight() - staging.chestDepth(), 0);
        }

        Vec3 contact(float side) {
            double aside = staging.touchAside();
            return chest().add(outward.scale(staging.chestSurface())).add(outward.z * -side * aside, 0, outward.x * side * aside);
        }

        float side() {
            return actor.map(AriseHand::side).orElse(1f);
        }

        Vec3 outward() {
            return outward;
        }

        Vec3 corpse() {
            return cinematic.corpse();
        }

        Vec3 crown() {
            return cinematic.corpse().add(0, height() * AriseHand.CROWN_SHARE, 0);
        }

        boolean failed() {
            return !cinematic.success();
        }

        boolean kneels() {
            return staging.kneel();
        }

        boolean resists() {
            return cinematic.success() && staging.resists();
        }

        float resistOffset() {
            return resists() ? AriseScene.seconds(AriseCinematics.RESIST_TICKS) : 0f;
        }

        float resistRise(float time) {
            return resists() ? AriseScene.resistRise(time) : 0f;
        }

        float resistStare(float time) {
            return resists() ? AriseScene.resistStare(time, rejectAt()) : 0f;
        }

        int color() {
            return cinematic.color();
        }

        float rejectAt() {
            return REJECT_AT + resistOffset();
        }

        float returnAt() {
            return RETURN_AT + resistOffset();
        }

        float absorbStartAt() {
            return ABSORB_START + resistOffset();
        }

        float startleAt() {
            return STARTLE_AT + resistOffset();
        }

        float shakeStartAt() {
            return SHAKE_START + resistOffset();
        }

        float shakeEndAt() {
            return SHAKE_END + resistOffset();
        }

        float dissolveEndAt() {
            return DISSOLVE_END + resistOffset();
        }

        float corruptedAt() {
            return CORRUPTED_AT + resistOffset();
        }

        float exitAt() {
            return (failed() ? RETURN_AT : SUCCESS_EXIT_AT) + resistOffset();
        }

        float endAt() {
            return (failed() ? END_AT : SUCCESS_END_AT) + resistOffset();
        }

        Vec3 pushback(float time) {
            return AriseScene.pushbackOffset(cinematic.ready(), cinematic.end(), failed(), time);
        }

        float headYaw(float time, float target) {
            return Mth.rotLerp((float) CubicBezier.PICO_SUAVE.ease(time, 0, LOOK_AT_BOSS), startYaw, target);
        }

        float headPitch(float time, float target) {
            return Mth.lerp((float) CubicBezier.PICO_SUAVE.ease(time, 0, LOOK_AT_BOSS), startPitch, target);
        }

        float bodyYaw(float time, float target) {
            return Mth.rotLerp((float) CubicBezier.GEO_ALL_DAY.ease(time, TURN_BODY, WALK_START), startYaw, target);
        }

        double weightShift(float time) {
            if (steps > 0) {
                return 0;
            }
            return CubicBezier.PICO_SUAVE.ease(time, TURN_BODY, WALK_START)
                    * (1 - CubicBezier.GEO_ALL_DAY.ease(time, WALK_START, RAISE_START));
        }

        private double walkProgress(float time) {
            return CubicBezier.GEO_ALL_DAY.ease(time, WALK_START, WALK_START + walkDuration);
        }

        double footsteps(float time) {
            return steps * walkProgress(time);
        }

        boolean stepsIn() {
            return !kneels() && !cinematic.ready().equals(cinematic.end());
        }

        double stepProgress(float time) {
            return CubicBezier.GEO_ALL_DAY.ease(time, FIRST_REACH, CONTACT_AT);
        }

        double totalSteps(float time) {
            return footsteps(time) + (stepsIn() ? stepProgress(time) : 0);
        }

        Vec3 walkerAt(float time) {
            if (kneels()) {
                return start.lerp(cinematic.end(), walkProgress(time));
            }
            if (time <= WALK_END) {
                return start.lerp(cinematic.ready(), walkProgress(time));
            }
            return cinematic.ready().lerp(cinematic.end(), stepProgress(time));
        }

        private boolean plays(Entity entity) {
            return actor.filter(own -> own == entity).isPresent();
        }
    }

    public static void start(SoulPayloads.AriseCinematic cinematic) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(cinematic.playerId());
        Vec3 start = entity == null ? cinematic.ready() : entity.position();
        Optional<RemotePlayer> actor = entity instanceof AbstractClientPlayer player ? Optional.of(actor(level, player, start)) : Optional.empty();
        BossCorpses.beginRitual(cinematic.corpse(), cinematic.walkDelay());
        float yaw = entity == null ? AriseCinematics.yawToward(start, cinematic.corpse()) : entity.getYRot();
        float pitch = entity == null ? 0 : entity.getXRot();
        Player local = Minecraft.getInstance().player;
        if (local != null && local.getId() == cinematic.playerId()) {
            SummonReveal.reset();
        }
        SCENES.put(cinematic.playerId(), new Scene(cinematic, level, start, yaw, pitch, actor));
    }

    public static void stop(int playerId) {
        SCENES.remove(playerId);
        syncSoundScale();
    }

    public static void reset() {
        SCENES.clear();
        updateSoundScale(1);
    }

    public static float soundScale(SoundSource source) {
        return source == SoundSource.AMBIENT || source == SoundSource.MUSIC ? soundScale : 1;
    }

    static float hushScale(float time) {
        float quiet = AriseHand.approach(time) * (1 - (float) CubicBezier.FREIO_LONGO.ease(time, CONTACT_AT, RECOVER_AT));
        return Mth.lerp(quiet, 1, HUSH_FLOOR);
    }

    static boolean stages(Vec3 corpse) {
        return SCENES.values().stream().anyMatch(scene -> scene.cinematic.corpse().equals(corpse));
    }

    static Optional<Scene> local() {
        Player player = Minecraft.getInstance().player;
        return player == null ? Optional.empty() : Optional.ofNullable(SCENES.get(player.getId()));
    }

    public static boolean active() {
        return local().isPresent();
    }

    static boolean cinematicActive() {
        return active() || SummonReveal.introActive();
    }

    private static boolean seenFromInside(Scene scene) {
        return firstPerson().filter(scene::equals).isPresent();
    }

    static Optional<Scene> firstPerson() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.getCameraEntity() == minecraft.player && minecraft.options.getCameraType().isFirstPerson()
                ? local() : Optional.empty();
    }

    static Optional<BossCorpses.Look> look(BossCorpses.Corpse corpse, float partialTick) {
        return SCENES.values().stream().filter(scene -> scene.cinematic.corpse().equals(corpse.position())).findFirst()
                .map(scene -> outcome(scene, scene.seconds(partialTick)));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            reset();
            return;
        }
        if (!Minecraft.getInstance().isPaused()) {
            SCENES.values().removeIf(scene -> scene.level != level || !advance(level, scene));
            syncSoundScale();
        }
        if (active()) {
            Minecraft.getInstance().getToasts().clear();
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || SCENES.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        for (Scene scene : SCENES.values()) {
            scene.actor.filter(actor -> !seenFromInside(scene)).ifPresent(actor -> {
                float time = scene.seconds(partialTick);
                scene.frameTime = time;
                scene.footDrop = plantFeet(actor, scene, time, partialTick) + AriseHand.kneelDrop(scene, time);
                Vec3 feet = AriseHand.feet(scene, AriseHand.side(actor), time);
                holdForFrame(actor, feet);
                Vec3 at = feet.subtract(camera);
                PoseStack pose = new PoseStack();
                pose.translate(at.x, at.y, at.z);
                Vec3 forward = Vec3.directionFromRotation(0, actor.yBodyRot);
                pose.mulPose(Axis.of(forward.toVector3f()).rotationDegrees((float) (3 * scene.weightShift(time) * AriseHand.side(actor))));
                dispatcher.render(actor, 0, 0, 0, Mth.rotLerp(partialTick, actor.yRotO, actor.getYRot()),
                        partialTick, pose, buffers, dispatcher.getPackedLightCoords(actor, partialTick));
            });
        }
        firstPerson().ifPresent(scene -> AriseHand.draw(buffers, camera, scene, scene.seconds(partialTick),
                dispatcher.getPackedLightCoords(minecraft.player, partialTick)));
        buffers.endBatch();
    }

    public static boolean hides(Entity entity) {
        if (SCENES.isEmpty() || !(entity instanceof AbstractClientPlayer)) {
            return false;
        }
        Scene scene = SCENES.get(entity.getId());
        return scene != null && scene.level == entity.level() && !scene.plays(entity);
    }

    @SubscribeEvent
    public static void hideActorName(RenderNameTagEvent event) {
        if (SCENES.values().stream().anyMatch(scene -> scene.plays(event.getEntity()))) {
            event.setCanRender(TriState.FALSE);
        }
    }

    @SubscribeEvent
    public static void lockMovement(MovementInputUpdateEvent event) {
        if (cinematicActive()) {
            Input input = event.getInput();
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
        }
    }

    @SubscribeEvent
    public static void lockInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (cinematicActive()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void reachingHand(RenderHandEvent event) {
        if (cinematicActive()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void frameContact(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) {
            float partialTick = (float) event.getPartialTick();
            firstPerson().ifPresentOrElse(
                    scene -> event.setFOV(AriseCamera.fov(scene, event.getFOV(), scene.seconds(partialTick))),
                    () -> SummonReveal.intro().ifPresent(
                            intro -> event.setFOV(AriseCamera.introFov(intro, event.getFOV(), intro.seconds(partialTick)))));
        }
    }

    private static boolean advance(ClientLevel level, Scene scene) {
        float time = scene.seconds(0);
        if (time >= scene.endAt()) {
            if (scene.cinematic.success()) {
                BossCorpses.release(scene.cinematic.corpse());
            }
            return false;
        }
        scene.actor.ifPresent(actor -> walk(actor, scene, time));
        playFootsteps(level, scene, time);
        emit(level, scene, time);
        scene.previous = time;
        return true;
    }

    public static double footDrop(Entity entity) {
        return playedBy(entity).map(scene -> scene.footDrop).orElse(0.0);
    }

    static Optional<Scene> playedBy(Entity entity) {
        if (SCENES.isEmpty()) {
            return Optional.empty();
        }
        return SCENES.values().stream().filter(scene -> scene.plays(entity)).findFirst();
    }

    private static void holdForFrame(RemotePlayer actor, Vec3 feet) {
        double ground = Math.round(feet.y * GROUND_SNAP) / GROUND_SNAP;
        actor.setPos(feet.x, ground, feet.z);
        actor.xOld = feet.x;
        actor.yOld = ground;
        actor.zOld = feet.z;
    }

    private static double plantFeet(RemotePlayer actor, Scene scene, float time, float partialTick) {
        double steps = scene.totalSteps(time);
        double pace = steps - scene.totalSteps(time - seconds(1));
        float swing = (float) Mth.clamp(pace * 8, 0, 1) * MAX_LEG_SWING;
        var animation = actor.walkAnimation;
        var pose = (WalkAnimationStateAccessor) animation;
        animation.setSpeed(swing);
        pose.celestialskilltree$setPreviousSpeed(swing);
        pose.celestialskilltree$setPosition((float) steps * VANILLA_WALK_ANGLE + swing * (1 - partialTick));
        double legPitch = Math.abs(Math.cos(steps * Math.PI)) * 1.4 * swing;
        double footDepth = (12 * Math.cos(legPitch) + 2 * Math.sin(legPitch)) / 16;
        return Math.max(0, 0.75 - footDepth);
    }

    private static void walk(RemotePlayer actor, Scene scene, float time) {
        float side = AriseHand.side(actor);
        Vec3 at = AriseHand.feet(scene, side, time);
        actor.yBodyRotO = actor.yBodyRot;
        actor.yHeadRotO = actor.yHeadRot;
        actor.setOldPosAndRot();
        actor.setPos(at);
        float previous = scene.previous;
        Vec3 eye = actor.getEyePosition().subtract(0, AriseHand.kneelDrop(scene, time), 0);
        Vec3 gaze = AriseHand.gazeTarget(scene, at, side, AriseHand.slim(actor), time);
        actor.setYRot(scene.bodyYaw(time, AriseCinematics.yawToward(eye, scene.chest())));
        actor.yBodyRot = actor.getYRot();
        actor.yHeadRot = scene.headYaw(time, AriseCinematics.yawToward(eye, gaze));
        actor.setXRot(scene.headPitch(time, AriseCinematics.pitchToward(eye, gaze)));
        actor.tickCount++;
        float rejectAt = scene.rejectAt();
        if (previous < RAISE_START && time >= RAISE_START) {
            actor.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            actor.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            PlayerGestures.playOn(actor, scene.kneels() ? KNEEL : TOUCH, scene.scriptTicks());
        } else if (previous < rejectAt && time >= rejectAt) {
            int offset = Math.max(0, scene.scriptTicks() - Math.round(rejectAt * SharedConstants.TICKS_PER_SECOND));
            PlayerGestures.playOn(actor, scene.failed() ? RECOIL : PRESS, offset);
        } else if (time >= RAISE_START && !(scene.resists() && time >= seconds(RESIST_HOLD_TICK) && time < rejectAt)) {
            PlayerGestures.tick(actor);
        }
    }

    private static void playFootsteps(ClientLevel level, Scene scene, float time) {
        float previousTime = scene.previous;
        boolean step = (int) scene.footsteps(previousTime) < (int) scene.footsteps(time);
        boolean finalStep = scene.stepsIn() && previousTime < CONTACT_AT && time >= CONTACT_AT;
        if (step || finalStep) {
            Vec3 feet = scene.walkerAt(time);
            BlockPos below = BlockPos.containing(feet.add(0, -0.12, 0));
            var block = level.getBlockState(below);
            if (!block.isAir()) {
                SoundType sound = block.getSoundType(level, below, null);
                level.playLocalSound(feet.x, feet.y, feet.z, sound.getStepSound(), SoundSource.PLAYERS,
                        sound.getVolume() * (finalStep ? 0.20f : 0.29f), sound.getPitch(), false);
            }
        }
    }

    private static void emit(ClientLevel level, Scene scene, float time) {
        Vec3 corpse = scene.cinematic.corpse();
        int color = scene.cinematic.color();
        float height = scene.height();
        if (!scene.cinematic.success() && time >= FAIL_PEAK + FAIL_SHAKE && time < RETURN_AT) {
            SoulStreams.rise(level, corpse.add(0, height * FAIL_CORRUPTION, 0), SMOKE_SPREAD, 3, true);
        }
        if (scene.cinematic.success() && time >= scene.returnAt() && time < scene.dissolveEndAt()) {
            SoulStreams.rise(level, corpse, SMOKE_SPREAD, 2, false);
        }
        if (scene.resists() && scene.previous < RESIST_START && time >= RESIST_START) {
            Vec3 crown = scene.crown();
            SoulStreams.burst(level, crown, color);
            level.playLocalSound(crown.x, crown.y, crown.z, ModSounds.ARISE_RESIST.get(), SoundSource.PLAYERS, RESIST_VOLUME, RESIST_PITCH,
                    false);
        }
        scene.actor.ifPresent(actor -> emitAtHand(level, scene, actor, time, color));
    }

    private static void emitAtHand(ClientLevel level, Scene scene, RemotePlayer actor, float time, int color) {
        float side = AriseHand.side(actor);
        Vec3 hand = AriseHand.handPoint(scene, AriseHand.feet(scene, side, time), side, AriseHand.slim(actor), time);
        Vec3 soul = scene.chest();
        if (time >= INSPECT_AT && time < CONTACT_AT) {
            SoulStreams.wisp(level, soul, hand, (time - INSPECT_AT) * WISP_RATE % 1, color);
        }
        if (observerBeamActive(seenFromInside(scene), scene.failed(), time, scene.resistOffset())) {
            double phase = (time - INSPECT_AT) * OBSERVER_BEAM_RATE % 1;
            SoulStreams.wisp(level, hand, soul, phase, color);
            SoulStreams.wisp(level, hand, soul, (phase + 0.5) % 1, color);
        }
        if (scene.previous < CONTACT_AT && time >= CONTACT_AT) {
            Vec3 touch = scene.contact(side);
            SoulStreams.burst(level, touch, color);
            SoundEvent touchSound = BuiltInRegistries.SOUND_EVENT.getOptional(scene.staging.touchSound()).orElseGet(ModSounds.ARISE_TOUCH);
            level.playLocalSound(touch.x, touch.y, touch.z, touchSound, SoundSource.PLAYERS, TOUCH_VOLUME, TOUCH_PITCH, false);
        }
        if (scene.failed() && scene.previous < REJECT_AT && time >= REJECT_AT) {
            SoulStreams.burst(level, scene.contact(side), color);
        }
        float returnAt = scene.returnAt();
        float startleAt = scene.startleAt();
        if (scene.cinematic.success() && time < startleAt) {
            float absorbing = AriseHand.absorbing(scene, time);
            if (absorbing > 0) {
                Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                double radius = Mth.lerp(absorbing, VORTEX_START_RADIUS, VORTEX_END_RADIUS);
                double length = Mth.lerp(absorbing, VORTEX_START_LENGTH, VORTEX_END_LENGTH);
                SoulStreams.vortex(level, hand, soul.subtract(hand), radius, length, time * VORTEX_SPIN, color, camera,
                        VORTEX_CAMERA_CLEARANCE);
            }
            if (time >= returnAt) {
                SoulStreams.wisp(level, soul, hand, (time - returnAt) / (startleAt - returnAt), color);
            }
        }
        if (scene.cinematic.success() && time >= scene.shakeStartAt() && time < scene.shakeEndAt()) {
            float flick = AriseHand.shakeFlick(scene, time);
            if (Math.abs(flick) > 0.15f) {
                Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                Vec3 right = new Vec3(-scene.outward.z, 0, scene.outward.x);
                Vec3 away = right.scale(side * Math.signum(flick)).add(0, -0.35, 0).subtract(scene.outward.scale(0.35));
                SoulStreams.fling(level, hand, away, color, camera, VORTEX_CAMERA_CLEARANCE);
            }
        }
    }

    static Vec3 pushbackOffset(Vec3 ready, Vec3 end, boolean failed, float time) {
        if (!failed) {
            return Vec3.ZERO;
        }
        Vec3 target = AriseCinematics.pushbackSpot(ready, end);
        double push = CubicBezier.FREIO_LONGO.ease(time, REJECT_AT, REJECT_SETTLED);
        return target.subtract(end).scale(push);
    }

    static boolean observerBeamActive(boolean inside, boolean failed, float time, float resistOffset) {
        if (inside || time < INSPECT_AT) {
            return false;
        }
        float end = failed ? REJECT_AT : STARTLE_AT + resistOffset;
        return time < end;
    }

    static float resistRise(float time) {
        return (float) CubicBezier.FREIO_LONGO.ease(time, RESIST_START, RESIST_PEAK);
    }

    static float resistStare(float time, float rejectAt) {
        return resistRise(time) * (1 - (float) CubicBezier.PICO_SUAVE.ease(time, RESIST_YIELD, rejectAt));
    }

    static float resistCorruption(float time, float corruptedAt) {
        if (time < RESIST_START) {
            return RESIST_CORRUPTION * (float) CubicBezier.GEO_ALL_DAY.ease(time, CONTACT_AT, RESIST_START);
        }
        if (time < RESIST_YIELD) {
            float struggle = (time - RESIST_START) / (RESIST_YIELD - RESIST_START);
            return RESIST_CORRUPTION - 0.04f * Mth.sin(struggle * Mth.PI);
        }
        return Mth.lerp((float) CubicBezier.GEO_ALL_DAY.ease(time, RESIST_YIELD, corruptedAt), RESIST_CORRUPTION, 1f);
    }

    static float headJolt(float time) {
        double kick = CubicBezier.PASSA_E_VOLTA.ease(time, CONTACT_AT, HEAD_JOLT_PEAK);
        double settle = CubicBezier.PASSA_E_VOLTA.ease(time, HEAD_JOLT_PEAK, HEAD_JOLT_END);
        return (float) (HEAD_JOLT_DEGREES * kick * (1 - settle));
    }

    private static BossCorpses.Look outcome(Scene scene, float time) {
        int color = scene.cinematic.color();
        float jolt = headJolt(time);
        float side = scene.side();
        Vec3 contact = scene.contact(side);
        if (scene.cinematic.success()) {
            float returnAt = scene.returnAt();
            float opacity = 1 - (float) CubicBezier.GEO_ALL_DAY.ease(time, returnAt, scene.dissolveEndAt());
            if (scene.resists()) {
                float corruption = resistCorruption(time, scene.corruptedAt());
                float rise = scene.resistRise(time);
                float lift = (float) CubicBezier.PASSA_E_VOLTA.ease(time, HEAD_LIFT_START + scene.resistOffset(), returnAt);
                float slump = 1 - Math.max(rise, lift);
                float stare = scene.resistStare(time);
                Vec3 playerEye = AriseHand.feet(scene, side, time).add(0, Player.DEFAULT_EYE_HEIGHT - AriseHand.kneelDrop(scene, time), 0);
                float starePitch = AriseCinematics.pitchToward(scene.crown(), playerEye);
                boolean resisting = time >= RESIST_START && time < RESIST_SHAKE_END;
                Vec3 shake = resisting ? new Vec3(Math.sin(time * 83) * RESIST_SHAKE, 0, Math.cos(time * 79) * RESIST_SHAKE) : Vec3.ZERO;
                return new BossCorpses.Look(slump, jolt, stare, starePitch, corruption, opacity, shake, contact, color);
            }
            float corruption = (float) CubicBezier.GEO_ALL_DAY.ease(time, CONTACT_AT, CORRUPTED_AT);
            float lift = (float) CubicBezier.PASSA_E_VOLTA.ease(time, HEAD_LIFT_START, RETURN_AT);
            return new BossCorpses.Look(1 - lift, jolt, 0, 0, corruption, opacity, Vec3.ZERO, contact, color);
        }
        float corruption = time < FAIL_PEAK ? FAIL_CORRUPTION * (float) CubicBezier.GEO_ALL_DAY.ease(time, CONTACT_AT, FAIL_PEAK)
                : FAIL_CORRUPTION * (1 - (float) CubicBezier.FREIO_LONGO.ease(time, FAIL_PEAK + FAIL_SHAKE, RETURN_AT));
        boolean shaking = time >= FAIL_PEAK && time < FAIL_PEAK + FAIL_SHAKE;
        Vec3 shake = shaking ? new Vec3(Math.sin(time * 97) * SHAKE, 0, Math.cos(time * 89) * SHAKE) : Vec3.ZERO;
        return new BossCorpses.Look(1, jolt, 0, 0, corruption, 1, shake, contact, color);
    }

    private static void syncSoundScale() {
        updateSoundScale(local().map(scene -> hushScale(scene.seconds(0))).orElse(1f));
    }

    private static void updateSoundScale(float target) {
        if (Math.abs(target - soundScale) < HUSH_EPSILON && (target != 1 || soundScale == 1)) {
            return;
        }
        soundScale = target;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.options == null || minecraft.getSoundManager() == null) {
            return;
        }
        applyCategoryVolume(minecraft, SoundSource.AMBIENT);
        applyCategoryVolume(minecraft, SoundSource.MUSIC);
    }

    private static void applyCategoryVolume(Minecraft minecraft, SoundSource source) {
        minecraft.getSoundManager().updateSourceVolume(source, minecraft.options.getSoundSourceVolume(source));
    }

    private static RemotePlayer actor(ClientLevel level, AbstractClientPlayer player, Vec3 start) {
        RemotePlayer actor = new RemotePlayer(level, player.getGameProfile());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            actor.setItemSlot(slot, player.getItemBySlot(slot).copy());
        }
        actor.getEntityData().set(SKIN_PARTS, player.getEntityData().get(SKIN_PARTS));
        actor.setMainArm(player.getMainArm());
        actor.moveTo(start.x, start.y, start.z, player.getYRot(), player.getXRot());
        actor.yBodyRot = actor.yBodyRotO = actor.yHeadRot = actor.yHeadRotO = player.getYRot();
        return actor;
    }

    private static float seconds(int ticks) {
        return ticks / (float) SharedConstants.TICKS_PER_SECOND;
    }

    private static float cue(String name) {
        return seconds(Objects.requireNonNull(CUES.get(name), name));
    }

    private static float pressCue(String name) {
        return seconds(Objects.requireNonNull(PRESS_CUES.get(name), name));
    }

    private static Map<String, Integer> loadCues(String animation) {
        String path = "/assets/" + CelestialSkillTree.MODID + "/player_animations/" + animation + ".json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(AriseScene.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            var emote = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("emote");
            Map<String, Integer> cues = new HashMap<>();
            emote.getAsJsonArray("moves").forEach(element -> {
                var keyframe = element.getAsJsonObject();
                if (keyframe.has("comment")) {
                    cues.put(keyframe.get("comment").getAsString(), keyframe.get("tick").getAsInt());
                }
            });
            return Map.copyOf(cues);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static EntityDataAccessor<Byte> skinParts() {
        try {
            return (EntityDataAccessor<Byte>) ObfuscationReflectionHelper.findField(Player.class, "DATA_PLAYER_MODE_CUSTOMISATION").get(null);
        } catch (IllegalAccessException unreachable) {
            throw new IllegalStateException(unreachable);
        }
    }
}
