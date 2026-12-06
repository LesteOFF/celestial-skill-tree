package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class AriseHand {
    private static final float PIXEL = 1 / 16f;
    private static final float PLAYER_SCALE = 0.9375f;
    private static final float MODEL_TOP = 1.501f;
    private static final float SHOULDER_ASIDE = 5;
    private static final float HAND_CENTER = 8;
    private static final float FINGERTIP = 10;
    private static final float INSPECT_PITCH = -1.25f;
    private static final float INSPECT_INWARD = 0.55f;
    private static final float INSPECT_SWAY = 0.12f;
    private static final float GUARD_PITCH = -0.9f;
    private static final float GUARD_INWARD = 0.45f;
    private static final float FLINCH_LIFT = 0.32f;
    private static final float EFFORT_PUSH = 0.07f;
    private static final float HANG_PITCH = -0.28f;
    private static final float BRACE_PITCH = -0.6f;
    private static final float BRACE_INWARD = 0.25f;
    private static final float HANG_ROLL = 0.08f;
    private static final float MAX_LEAN = 0.8f;
    private static final double MIN_BOSS_CLEARANCE = 0.32;
    private static final double BOSS_GAZE_SHARE = 0.08;
    private static final double WATCH_GAZE_SHARE = 0.75;
    static final double CROWN_SHARE = 0.85;
    private static final float ARM_CORRUPT_LENGTH = 12 * PIXEL * PLAYER_SCALE;
    private static final float INSPECT_HOLD = 0.6f;
    private static final float ABSORB_LEAD = 0.25f;
    private static final float GAZE_LEAVES_HAND = 0.5f;
    private static final float STARTLE_PEAK_OFFSET = 0.16f;
    private static final float STARTLE_PITCH = 0.28f;
    private static final float STARTLE_OUTWARD = 0.24f;
    private static final int SHAKE_COUNT = 3;
    private static final float[] SHAKE_AMPLITUDES = {1.0f, 0.95f, 0.80f};
    private static final float SHAKE_PITCH = 0.46f;
    private static final float SHAKE_OUTWARD = 0.74f;
    static final float KNEEL_DROP = 0.46f;
    private static final Angles KNEEL_FRONT_LEG = new Angles(-56f * Mth.DEG_TO_RAD, -8f * Mth.DEG_TO_RAD, -4f * Mth.DEG_TO_RAD);
    private static final Angles KNEEL_BACK_LEG = new Angles(50f * Mth.DEG_TO_RAD, 6f * Mth.DEG_TO_RAD, 4f * Mth.DEG_TO_RAD);

    record Angles(float pitch, float yaw, float roll) {
        static final Angles REST = new Angles(0, 0, 0);

        Angles lerp(Angles to, float share) {
            return new Angles(Mth.lerp(share, pitch, to.pitch), Mth.lerp(share, yaw, to.yaw), Mth.lerp(share, roll, to.roll));
        }

        Angles plusPitch(float extra) {
            return new Angles(pitch + extra, yaw, roll);
        }

        Angles offset(float extraPitch, float extraYaw) {
            return new Angles(pitch + extraPitch, yaw + extraYaw, roll);
        }

        void applyTo(ModelPart part) {
            part.xRot = pitch;
            part.yRot = yaw;
            part.zRot = roll;
        }
    }

    private AriseHand() {
    }

    static float side(LivingEntity entity) {
        return entity.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
    }

    static float raised(AriseScene.Scene scene, float time) {
        double up = CubicBezier.PICO_SUAVE.ease(time, AriseScene.RAISE_START, AriseScene.INSPECT_AT);
        double down = scene.failed() ? CubicBezier.FREIO_LONGO.ease(time, AriseScene.LOWER_START, AriseScene.RETURN_AT)
                : CubicBezier.PICO_SUAVE.ease(time, scene.exitAt(), scene.endAt());
        return (float) (up * (1 - down));
    }

    static float kneel(AriseScene.Scene scene, float time) {
        return kneel(scene.kneels(), scene.failed(), time, scene.exitAt(), scene.endAt());
    }

    static float kneel(boolean kneels, boolean failed, float time, float exitAt, float endAt) {
        if (!kneels) {
            return 0;
        }
        double down = CubicBezier.PICO_SUAVE.ease(time, AriseScene.WALK_END, AriseScene.INSPECT_AT + INSPECT_HOLD);
        double up = failed ? CubicBezier.FREIO_LONGO.ease(time, AriseScene.REJECT_AT, AriseScene.RETURN_AT)
                : CubicBezier.PICO_SUAVE.ease(time, exitAt, endAt);
        return (float) (down * (1 - up));
    }

    static float kneelDrop(AriseScene.Scene scene, float time) {
        return KNEEL_DROP * kneel(scene, time);
    }

    static Angles kneelLegPose(boolean front, float side) {
        Angles base = front ? KNEEL_FRONT_LEG : KNEEL_BACK_LEG;
        return side >= 0 ? base : new Angles(base.pitch(), -base.yaw(), -base.roll());
    }

    static float startle(AriseScene.Scene scene, float time) {
        return scene.failed() ? 0 : startle(time - scene.resistOffset());
    }

    static float startle(float time) {
        float peak = AriseScene.STARTLE_AT + STARTLE_PEAK_OFFSET;
        return (float) (CubicBezier.FREIO_LONGO.ease(time, AriseScene.STARTLE_AT, peak)
                * (1 - CubicBezier.PICO_SUAVE.ease(time, peak, AriseScene.SHAKE_START + 0.12f)));
    }

    static float shakeFlick(AriseScene.Scene scene, float time) {
        return scene.failed() ? 0 : shakeFlick(time - scene.resistOffset());
    }

    static float shakeFlick(float time) {
        if (time <= AriseScene.SHAKE_START || time >= AriseScene.SHAKE_END) {
            return 0;
        }
        float step = (AriseScene.SHAKE_END - AriseScene.SHAKE_START) / SHAKE_COUNT;
        float total = 0;
        for (int index = 0; index < SHAKE_COUNT; index++) {
            float from = AriseScene.SHAKE_START + index * step;
            float mid = from + step * 0.42f;
            float to = from + step;
            double out = CubicBezier.PICO.ease(time, from, mid);
            double back = CubicBezier.PASSA_E_VOLTA.ease(time, mid, to);
            total += (float) (SHAKE_AMPLITUDES[index] * out * (1 - back));
        }
        return total;
    }

    static float handCorruption(AriseScene.Scene scene, float time) {
        return handCorruption(scene.failed(), time - scene.resistOffset());
    }

    static float handCorruption(boolean failed, float time) {
        if (failed || time >= AriseScene.SHAKE_END) {
            return 0;
        }
        double appear = CubicBezier.PICO_SUAVE.ease(time, AriseScene.ABSORB_START, AriseScene.STARTLE_AT);
        float step = (AriseScene.SHAKE_END - AriseScene.SHAKE_START) / SHAKE_COUNT;
        double shed = 0.25 * CubicBezier.FREIO_LONGO.ease(time, AriseScene.SHAKE_START, AriseScene.SHAKE_START + step)
                + 0.375 * CubicBezier.FREIO_LONGO.ease(time, AriseScene.SHAKE_START + step, AriseScene.SHAKE_START + 2 * step)
                + 0.375 * CubicBezier.FREIO_LONGO.ease(time, AriseScene.SHAKE_START + 2 * step, AriseScene.SHAKE_END);
        return (float) Mth.clamp(appear * (1 - shed), 0, 1);
    }

    static float approach(float time) {
        if (time < AriseScene.WITHDRAW_START) {
            return 0.55f * (float) CubicBezier.PICO_SUAVE.ease(time, AriseScene.INSPECT_AT + INSPECT_HOLD, AriseScene.FIRST_REACH);
        }
        if (time < AriseScene.REACH_AGAIN) {
            return Mth.lerp((float) CubicBezier.FREIO_LONGO.ease(time, AriseScene.WITHDRAW_START, AriseScene.STEP_START), 0.55f, 0.30f);
        }
        return Mth.lerp((float) CubicBezier.PICO.ease(time, AriseScene.REACH_AGAIN, AriseScene.CONTACT_AT), 0.30f, 1);
    }

    static float flinch(float time) {
        return (float) (CubicBezier.FREIO_LONGO.ease(time, AriseScene.CONTACT_AT, AriseScene.FLINCH_AT)
                * (1 - CubicBezier.PICO_SUAVE.ease(time, AriseScene.FLINCH_AT, AriseScene.RECOVER_AT)));
    }

    static float rejected(AriseScene.Scene scene, float time) {
        if (!scene.failed()) {
            return 0;
        }
        double retreat = CubicBezier.FREIO_LONGO.ease(time, AriseScene.REJECT_AT, AriseScene.REJECT_PEAK);
        double guard = CubicBezier.PICO_SUAVE.ease(time, AriseScene.REJECT_PEAK, AriseScene.REJECT_SETTLED);
        return (float) (retreat * (1 - 0.28 * guard));
    }

    static float strain(AriseScene.Scene scene, float time) {
        if (scene.failed()) {
            return 0;
        }
        return (float) (CubicBezier.PICO_SUAVE.ease(time, AriseScene.RECOVER_AT, AriseScene.REJECT_AT)
                * (1 - CubicBezier.FREIO_LONGO.ease(time, scene.returnAt(), scene.startleAt())));
    }

    static float gazeAtHand(AriseScene.Scene scene, float time) {
        float checking = 1 - (float) CubicBezier.PICO_SUAVE.ease(approach(time), GAZE_LEAVES_HAND, 1);
        return raised(scene, time) * Math.max(checking, absorbing(scene, time));
    }

    static float absorbing(AriseScene.Scene scene, float time) {
        if (scene.failed()) {
            return 0;
        }
        float returnAt = scene.returnAt();
        return (float) CubicBezier.PICO_SUAVE.ease(time, returnAt - ABSORB_LEAD, returnAt + ABSORB_LEAD);
    }

    static Vec3 feet(AriseScene.Scene scene, float side, float time) {
        Vec3 walker = scene.walkerAt(time);
        if (scene.kneels()) {
            return walker.add(scene.pushback(time));
        }
        Vec3 shoulder = shoulder(scene, walker, side, false, time);
        Vec3 toward = scene.contact(side).subtract(shoulder);
        double horizontal = toward.horizontalDistance();
        double reach = FINGERTIP * PIXEL * PLAYER_SCALE;
        double rise = Math.min(Math.abs(toward.y), reach);
        double rawLean = Mth.clamp(horizontal - Math.sqrt(reach * reach - rise * rise), 0, MAX_LEAN);
        double clearance = walker.subtract(scene.corpse()).horizontalDistance() - (scene.frontRadius() + MIN_BOSS_CLEARANCE);
        double lean = Math.min(rawLean, Math.max(0, clearance));
        double release = scene.failed() ? 1 - CubicBezier.FREIO_LONGO.ease(time, AriseScene.REJECT_AT, AriseScene.REJECT_SETTLED) : 1;
        double weight = CubicBezier.GEO_ALL_DAY.ease(approach(time)) * raised(scene, time) * (1 - absorbing(scene, time)) * release;
        Vec3 leaned = horizontal < 1.0E-4 ? walker : walker.add(toward.x / horizontal * lean * weight, 0, toward.z / horizontal * lean * weight);
        return leaned.add(scene.pushback(time));
    }

    static float bodyYaw(AriseScene.Scene scene, Vec3 feet) {
        return AriseCinematics.yawToward(feet, scene.chest());
    }

    static Angles mainPose(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, float time) {
        Angles pose = calmMainPose(scene, feet, side, slim, time);
        if (scene.failed()) {
            return pose;
        }
        float shock = startle(scene, time);
        float flick = shakeFlick(scene, time);
        return pose.offset(-STARTLE_PITCH * shock + SHAKE_PITCH * flick, side * (STARTLE_OUTWARD * shock + SHAKE_OUTWARD * flick));
    }

    private static Angles calmMainPose(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, float time) {
        double hold = CubicBezier.PICO_SUAVE.ease(time, AriseScene.INSPECT_AT, AriseScene.CONTACT_AT);
        float sway = INSPECT_SWAY * Mth.sin((float) (hold * Mth.TWO_PI * 1.5));
        Angles inspect = new Angles(INSPECT_PITCH, -side * (INSPECT_INWARD + sway), 0);
        Angles pose = inspect.lerp(toward(scene, feet, side, slim, scene.contact(side), time), approach(time));
        pose = pose.lerp(new Angles(GUARD_PITCH, -side * GUARD_INWARD, 0), rejected(scene, time)).lerp(inspect, absorbing(scene, time));
        return pose.plusPitch(FLINCH_LIFT * flinch(time) - EFFORT_PUSH * strain(scene, time));
    }

    static Angles freePose(AriseScene.Scene scene, float side, float time) {
        double withdraw = CubicBezier.FREIO_LONGO.ease(time, AriseScene.WITHDRAW_START, AriseScene.STEP_START)
                * (1 - CubicBezier.PICO_SUAVE.ease(time, AriseScene.REACH_AGAIN, AriseScene.CONTACT_AT));
        float startleAt = scene.startleAt();
        double alarm = scene.failed() ? 0 : CubicBezier.FREIO_LONGO.ease(time, startleAt, startleAt + STARTLE_PEAK_OFFSET)
                * (1 - CubicBezier.PICO_SUAVE.ease(time, scene.shakeEndAt(), scene.exitAt()));
        float brace = (float) Math.max(Math.max(withdraw, rejected(scene, time)), 0.75 * alarm);
        return new Angles(Mth.lerp(brace, HANG_PITCH, BRACE_PITCH), side * BRACE_INWARD * brace, -side * HANG_ROLL);
    }

    static Vec3 handPoint(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, float time) {
        Angles pose = Angles.REST.lerp(mainPose(scene, feet, side, slim, time), raised(scene, time));
        return armPoint(scene, feet, side, slim, pose, HAND_CENTER, time);
    }

    static Vec3 gazeTarget(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, float time) {
        double rise = CubicBezier.GEO_ALL_DAY.ease(time, AriseScene.RECOVER_AT + scene.resistOffset(), scene.corruptedAt());
        double watch = Math.max(rise, scene.resistRise(time) * 0.85) * (1 - rejected(scene, time));
        Vec3 crown = scene.crown();
        Vec3 boss = scene.contact(side).lerp(crown, Mth.lerp(watch, BOSS_GAZE_SHARE, WATCH_GAZE_SHARE));
        Angles steady = Angles.REST.lerp(calmMainPose(scene, feet, side, slim, time), raised(scene, time));
        return boss.lerp(armPoint(scene, feet, side, slim, steady, HAND_CENTER, time), gazeAtHand(scene, time));
    }

    static void draw(MultiBufferSource buffers, Vec3 camera, AriseScene.Scene scene, float time, int light) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        float raised = raised(scene, time);
        if (player == null || raised <= 0
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }
        float side = side(player);
        boolean slim = slim(player);
        Vec3 feet = feet(scene, side, time);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        PoseStack pose = bodyPose(scene, bodyOrigin(scene, feet, time).subtract(camera), feet);
        Angles main = Angles.REST.lerp(mainPose(scene, feet, side, slim, time), raised);
        Angles free = Angles.REST.lerp(freePose(scene, side, time), raised);
        boolean right = side > 0;
        float corruption = handCorruption(scene, time);
        ModelPart mainArm = right ? model.rightArm : model.leftArm;
        ModelPart mainSleeve = right ? model.rightSleeve : model.leftSleeve;
        PlayerModelPart mainSetting = right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE;
        ModelPart freeArm = right ? model.leftArm : model.rightArm;
        ModelPart freeSleeve = right ? model.leftSleeve : model.rightSleeve;
        PlayerModelPart freeSetting = right ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE;
        if (corruption <= 0) {
            renderArm(player, buffers, pose, mainArm, mainSleeve, mainSetting, main, light);
            renderArm(player, buffers, pose, freeArm, freeSleeve, freeSetting, free, light);
            return;
        }
        Vec3 tip = armPoint(scene, feet, side, slim, main, FINGERTIP, time).subtract(camera);
        CorruptionLayer.Front front = CorruptionLayer.Front.limb(tip, ARM_CORRUPT_LENGTH, corruption);
        renderCorruptedArm(player, pose, mainArm, mainSleeve, mainSetting, main, light, front, scene.color());
        renderArm(player, buffers, pose, freeArm, freeSleeve, freeSetting, free, light);
    }

    private static void renderArm(AbstractClientPlayer player, MultiBufferSource buffers, PoseStack pose, ModelPart arm, ModelPart sleeve,
                                  PlayerModelPart sleeveSetting, Angles angles, int light) {
        ResourceLocation texture = player.getSkin().texture();
        angles.applyTo(arm);
        arm.render(pose, buffers.getBuffer(RenderType.entitySolid(texture)), light, OverlayTexture.NO_OVERLAY);
        if (player.isModelPartShown(sleeveSetting)) {
            sleeve.copyFrom(arm);
            sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void renderCorruptedArm(AbstractClientPlayer player, PoseStack pose, ModelPart arm, ModelPart sleeve,
                                           PlayerModelPart sleeveSetting, Angles angles, int light, CorruptionLayer.Front front, int color) {
        ResourceLocation texture = player.getSkin().texture();
        angles.applyTo(arm);
        boolean hasSleeve = player.isModelPartShown(sleeveSetting);
        if (hasSleeve) {
            sleeve.copyFrom(arm);
        }
        ShadowBuffers plain = new ShadowBuffers((type, consumer) -> CorruptionLayer.mask(type, consumer, front, false));
        arm.render(pose, plain.getBuffer(RenderType.entitySolid(texture)), light, OverlayTexture.NO_OVERLAY);
        if (hasSleeve) {
            sleeve.render(pose, plain.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
        }
        plain.draw();

        int argb = HologramRenderer.tint(color, 0, 1);
        ShadowBuffers shadow = new ShadowBuffers((type, consumer) -> CorruptionLayer.mask(type, consumer, front, true));
        ShadowArmor.Look look = HologramRenderer.armorLook(argb, PLAYER_SCALE * PIXEL);
        var shadowSkin = ShadowTextures.skin(texture);
        if (shadowSkin.isPresent()) {
            RenderType shadowType = RenderType.entityTranslucent(shadowSkin.get());
            VertexConsumer armShadow = ShadowArmor.skin(shadow.getBuffer(shadowType), look);
            arm.render(pose, armShadow, light, OverlayTexture.NO_OVERLAY);
            if (hasSleeve) {
                VertexConsumer sleeveShadow = ShadowArmor.skin(shadow.getBuffer(shadowType), look);
                sleeve.render(pose, sleeveShadow, light, OverlayTexture.NO_OVERLAY);
            }
        } else {
            arm.render(pose, shadow.getBuffer(RenderType.entitySolid(texture)), light, OverlayTexture.NO_OVERLAY, argb);
            if (hasSleeve) {
                sleeve.render(pose, shadow.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY, argb);
            }
        }
        shadow.draw();
    }

    private static Angles toward(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, Vec3 target, float time) {
        float bodyYaw = bodyYaw(scene, feet);
        Vec3 forward = Vec3.directionFromRotation(0, bodyYaw);
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 direction = target.subtract(shoulder(scene, feet, side, slim, time));
        double ahead = direction.dot(forward);
        double aside = direction.dot(right);
        float elevation = (float) Mth.atan2(direction.y, Math.sqrt(ahead * ahead + aside * aside));
        return new Angles(-(Mth.HALF_PI + elevation), (float) Mth.atan2(aside, ahead), 0);
    }

    private static Vec3 shoulder(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, float time) {
        return armPoint(scene, feet, side, slim, Angles.REST, 0, time);
    }

    private static Vec3 armPoint(AriseScene.Scene scene, Vec3 feet, float side, boolean slim, Angles angles, float along, float time) {
        PoseStack pose = bodyPose(scene, bodyOrigin(scene, feet, time), feet);
        pose.translate(-side * SHOULDER_ASIDE * PIXEL, shoulderHeight(slim) * PIXEL, 0);
        pose.mulPose(new Quaternionf().rotationZYX(angles.roll(), angles.yaw(), angles.pitch()));
        Vector3f point = pose.last().pose().transformPosition(new Vector3f(-side * handCenter(slim) * PIXEL, along * PIXEL, 0));
        return new Vec3(point.x(), point.y(), point.z());
    }

    private static Vec3 bodyOrigin(AriseScene.Scene scene, Vec3 feet, float time) {
        return feet.subtract(0, kneelDrop(scene, time), 0);
    }

    private static PoseStack bodyPose(AriseScene.Scene scene, Vec3 origin, Vec3 feet) {
        PoseStack pose = new PoseStack();
        pose.translate(origin.x, origin.y, origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw(scene, feet)));
        pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
        pose.translate(0, -MODEL_TOP, 0);
        return pose;
    }

    private static float shoulderHeight(boolean slim) {
        return slim ? 2.5f : 2;
    }

    private static float handCenter(boolean slim) {
        return slim ? 0.5f : 1;
    }

    static boolean slim(AbstractClientPlayer player) {
        return player.getSkin().model() == PlayerSkin.Model.SLIM;
    }
}
