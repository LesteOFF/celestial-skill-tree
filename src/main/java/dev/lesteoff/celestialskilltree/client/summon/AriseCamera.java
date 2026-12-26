package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class AriseCamera {
    private static final float BLEND = 0.7f;
    private static final double WALK_BOB = 0.046;
    private static final double WALK_SWAY = 0.037;
    private static final double CONTACT_FOV = 85;
    private static final double INTRO_FOV = 82;
    private static final double INTRO_DIP = 0.08;
    private static final double FLINCH_DISTANCE = 0.06;
    private static final double REDUCED_MOTION = 0.25;
    private static final double EFFORT_CROUCH = 0.03;
    private static final float EFFORT_PITCH = 3;
    private static final float MIN_PITCH = -48f;
    private static final float MAX_PITCH = 55f;
    private static final float HIGH_HAND_THRESHOLD = 12f;
    private static final float MAX_PITCH_ABOVE_HAND = 20f;
    private static final float MAX_PITCH_BELOW_HAND = 20f;

    public record Pose(Vec3 position, float yaw, float pitch, float roll) {
    }

    private AriseCamera() {
    }

    public static Optional<Pose> shot(Pose vanilla, float partialTick) {
        return AriseScene.firstPerson()
                .map(scene -> blend(vanilla, scene, scene.seconds(partialTick)))
                .or(() -> SummonReveal.intro().map(intro -> introShot(vanilla, intro, partialTick)));
    }

    static double fov(AriseScene.Scene scene, double vanilla, float time) {
        if (!ClientConfig.CINEMATIC_FOV.get() || ClientConfig.REDUCED_MOTION.get()) {
            return vanilla;
        }
        return Mth.lerp(AriseHand.approach(time) * AriseHand.raised(scene, time), vanilla, Math.max(vanilla, CONTACT_FOV));
    }

    static double introFov(SummonReveal.Intro intro, double vanilla, float time) {
        if (!ClientConfig.CINEMATIC_FOV.get() || ClientConfig.REDUCED_MOTION.get()) {
            return vanilla;
        }
        return Mth.lerp(intro.barsShown(time), vanilla, Math.max(vanilla, INTRO_FOV));
    }

    private static Pose introShot(Pose vanilla, SummonReveal.Intro intro, float partialTick) {
        float time = intro.seconds(partialTick);
        float weight = (float) intro.barsShown(time);
        double dip = -INTRO_DIP * calm() * (1 - intro.rise(time));
        Vec3 eye = vanilla.position().add(0, dip * weight, 0);
        Vec3 target = intro.target(partialTick);
        Vec3 delta = target.subtract(eye);
        float targetYaw = delta.horizontalDistanceSqr() < 0.04 ? vanilla.yaw() : AriseCinematics.yawToward(eye, target);
        float targetPitch = Mth.clamp(AriseCinematics.pitchToward(eye, target), MIN_PITCH, MAX_PITCH);
        return new Pose(eye, Mth.rotLerp(weight, vanilla.yaw(), targetYaw), Mth.lerp(weight, vanilla.pitch(), targetPitch), 0);
    }

    private static double sway() {
        return ClientConfig.CAMERA_SWAY.get() * calm();
    }

    private static double calm() {
        return ClientConfig.REDUCED_MOTION.get() ? REDUCED_MOTION : 1;
    }

    private static Pose blend(Pose vanilla, AriseScene.Scene scene, float time) {
        float exit = (float) (1 - CubicBezier.PICO_SUAVE.ease(time, scene.exitAt(), scene.endAt()));
        double positionWeight = CubicBezier.PICO_SUAVE.ease(time / BLEND) * exit;
        Pose eyes = eyes(scene, time);
        return new Pose(vanilla.position().lerp(eyes.position(), positionWeight), Mth.rotLerp(exit, vanilla.yaw(), eyes.yaw()),
                Mth.lerp(exit, vanilla.pitch(), eyes.pitch()), eyes.roll() * exit);
    }

    private static Pose eyes(AriseScene.Scene scene, float time) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        float side = AriseHand.side(player);
        boolean slim = AriseHand.slim(player);
        Vec3 feet = AriseHand.feet(scene, side, time);
        Vec3 outward = scene.outward();
        Vec3 right = new Vec3(-outward.z, 0, outward.x);
        double steps = scene.footsteps(time);
        double stride = steps * Math.PI;
        double pace = Mth.clamp((steps - scene.footsteps(time - 1f / SharedConstants.TICKS_PER_SECOND)) * 8, 0, 1);
        double sway = Math.sin(stride) * pace * sway();
        double bob = -Math.cos(2 * stride) * pace * WALK_BOB * sway();
        float recoil = AriseHand.flinch(time);
        float rejected = AriseHand.rejected(scene, time);
        float effort = AriseHand.strain(scene, time);
        float shock = AriseHand.startle(scene, time);
        double step = scene.stepsIn() ? scene.stepProgress(time) : 0;
        double stepBob = Math.sin(Math.PI * step) * 0.035 * sway();
        double shift = scene.weightShift(time);
        double rise = bob + stepBob + breath(scene, time) * sway() + recoil * 0.04 - shift * 0.027 - effort * EFFORT_CROUCH
                + shock * 0.025 * calm();
        Vec3 eye = feet.add(0, Player.DEFAULT_EYE_HEIGHT - AriseHand.kneelDrop(scene, time) + rise, 0)
                .add(right.scale(WALK_SWAY * sway - side * (shift * 0.069 + rejected * 0.04 + shock * 0.03 * calm())))
                .add(outward.scale(FLINCH_DISTANCE * recoil + rejected * 0.08 + shock * 0.06 * calm()));
        Vec3 target = AriseHand.gazeTarget(scene, feet, side, slim, time);
        Vec3 hand = AriseHand.handPoint(scene, feet, side, slim, time);
        float yaw = scene.headYaw(time, AriseCinematics.yawToward(eye, target)) - side * 1.8f * rejected;
        float rawPitch = scene.headPitch(time, AriseCinematics.pitchToward(eye, target)) - 3.8f * recoil + 4 * rejected
                + EFFORT_PITCH * effort - 2.0f * shock * (float) calm();
        float pitch = framePitch(rawPitch, AriseCinematics.pitchToward(eye, hand), AriseHand.raised(scene, time));
        float roll = (float) (0.65 * (sway - side * shift) + side * (1.8 * AriseHand.gazeAtHand(scene, time) - 1.2 * recoil - 1.6 * rejected));
        return new Pose(eye, yaw, pitch, roll);
    }

    static float framePitch(float pitch, float handPitch, float raised) {
        float bounded = Mth.clamp(pitch, MIN_PITCH, MAX_PITCH);
        float high = Mth.clamp(-handPitch / HIGH_HAND_THRESHOLD, 0f, 1f) * raised;
        if (high <= 0) {
            return bounded;
        }
        float framed = Mth.clamp(pitch, Math.max(MIN_PITCH, handPitch - MAX_PITCH_ABOVE_HAND),
                Math.min(MAX_PITCH, handPitch + MAX_PITCH_BELOW_HAND));
        return Mth.lerp(high, bounded, framed);
    }

    private static double breath(AriseScene.Scene scene, float time) {
        double progress = Mth.clamp((time - AriseScene.RAISE_START) / (AriseScene.CONTACT_AT - AriseScene.RAISE_START), 0, 1);
        double phase = 2 * Math.PI * progress * (2 + 2.2 * progress);
        double envelope = AriseHand.raised(scene, time)
                * (1 - CubicBezier.FREIO_LONGO.ease(time, AriseScene.CONTACT_AT, AriseScene.RECOVER_AT));
        return Math.sin(phase) * envelope * Mth.lerp(progress, 0.034, 0.023);
    }

}
