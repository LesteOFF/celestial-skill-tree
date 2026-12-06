package dev.lesteoff.celestialskilltree.client.summon;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.lesteoff.celestialskilltree.effects.summon.AriseCinematics;
import dev.lesteoff.celestialskilltree.effects.summon.AriseStaging;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.BiConsumer;

public final class AriseQaChecks {
    private AriseQaChecks() {
    }

    public static void verifyAll(BiConsumer<String, Boolean> expect) {
        verifySoundsAndStaging(expect);
        verifyAudioCurves(expect);
        verifyHandAndSpiral(expect);
        verifyCorruptionAndEyes(expect);
        verifyPushbackAndObserverBeam(expect);
        verifyKneelHighAndResist(expect);
        verifyAllyIntro(expect);
    }

    private static void verifySoundsAndStaging(BiConsumer<String, Boolean> expect) {
        expect.accept("wither uses the default arise.touch sound",
                ModSounds.ARISE_TOUCH.getId().equals(AriseStaging.of("minecraft:wither").touchSound()));
        expect.accept("warden uses its custom touch_sound from the data map",
                ModSounds.ARISE_TOUCH_WARDEN.getId().equals(AriseStaging.of("minecraft:warden").touchSound()));
        expect.accept("unknown touch_sound id is rejected by AriseStaging.CODEC",
                AriseStaging.CODEC.parse(JsonOps.INSTANCE,
                        JsonParser.parseString("{\"touch_sound\":\"celestialskilltree:unknown_arise_sound\"}")).isError());
        expect.accept("malformed touch_sound id is rejected by AriseStaging.CODEC",
                AriseStaging.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"touch_sound\":\"not a sound\"}")).isError());
        expect.accept("namespace-less touch_sound id is rejected by AriseStaging.CODEC",
                AriseStaging.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"touch_sound\":\"arise.touch\"}")).isError());

        AriseStaging golem = AriseStaging.of("minecraft:iron_golem");
        AriseStaging evoker = AriseStaging.of("minecraft:evoker");
        AriseStaging giant = AriseStaging.automatic(3.0f, 5.5f);
        AriseStaging ghast = AriseStaging.automatic(4.0f, 4.0f);
        expect.accept("iron golem without staging entry uses calculated values instead of Wither DEFAULT",
                !golem.equals(AriseStaging.DEFAULT) && golem.hover() == 0 && golem.chestDepth() == 0);
        expect.accept("automatic staging adapts margins, chest surface and touch height to entity size",
                golem.chestSurface() > evoker.chestSurface() && golem.readyMargin() > evoker.readyMargin()
                        && golem.readyMargin() > golem.contactMargin() && giant.touchHeight() < evoker.touchHeight()
                        && giant.touchHeight() * 5.5f > 1.62f && giant.touchHeight() * 5.5f <= 1.90f
                        && ghast.chestSurface() >= 2.20f && ghast.contactMargin() >= 0.70f && ghast.bodyTilt() <= 8f);
    }

    private static void verifyAudioCurves(BiConsumer<String, Boolean> expect) {
        float before = AriseScene.hushScale(AriseScene.INSPECT_AT);
        float atContact = AriseScene.hushScale(AriseScene.CONTACT_AT - 0.02f);
        float after = AriseScene.hushScale(AriseScene.RECOVER_AT + 0.05f);
        expect.accept("pre-contact hush drops before contact and recovers after",
                before == 1f && atContact < 0.2f && after == 1f);
        expect.accept("head jolt pulses at contact and settles back to zero",
                AriseScene.headJolt(AriseScene.CONTACT_AT - 0.1f) == 0f
                        && AriseScene.headJolt(AriseScene.FLINCH_AT) < -15f
                        && AriseScene.headJolt(AriseScene.RECOVER_AT + 0.35f) == 0f);
        expect.accept("players sound category is never hushed", AriseScene.soundScale(SoundSource.PLAYERS) == 1f);
    }

    private static void verifyHandAndSpiral(BiConsumer<String, Boolean> expect) {
        Vec3 tip = new Vec3(0, 1.2, 0.5);
        Vec3 shoulder = new Vec3(0, 1.4, 0.0);
        CorruptionLayer.Front none = CorruptionLayer.Front.limb(tip, 0.7f, 0);
        CorruptionLayer.Front partial = CorruptionLayer.Front.limb(tip, 0.7f, 0.4f);
        CorruptionLayer.Front full = CorruptionLayer.Front.limb(tip, 0.7f, 1);
        expect.accept("hand shadow corruption spreads from the fingertips along the arm without vanishing it",
                !none.shows(tip.x, tip.y, tip.z, true)
                        && none.shows(tip.x, tip.y, tip.z, false)
                        && partial.shows(tip.x, tip.y, tip.z, true)
                        && !partial.shows(shoulder.x, shoulder.y, shoulder.z, true)
                        && full.shows(shoulder.x, shoulder.y, shoulder.z, true));
        expect.accept("hand corruption rises on absorption, holds through the startle, and sheds during the arm shakes",
                AriseHand.handCorruption(false, AriseScene.ABSORB_START - 0.1f) == 0f
                        && AriseHand.handCorruption(false, AriseScene.STARTLE_AT) > 0.99f
                        && AriseHand.handCorruption(false, AriseScene.SHAKE_START) > 0.99f
                        && AriseHand.handCorruption(false, (AriseScene.SHAKE_START + AriseScene.SHAKE_END) * 0.5f) > 0.2f
                        && AriseHand.handCorruption(false, (AriseScene.SHAKE_START + AriseScene.SHAKE_END) * 0.5f) < 0.8f
                        && AriseHand.handCorruption(false, AriseScene.SHAKE_END) == 0f
                        && AriseHand.handCorruption(true, AriseScene.STARTLE_AT) == 0f);
        expect.accept("startle and arm shake activate only during their cues",
                AriseHand.startle(AriseScene.STARTLE_AT + 0.12f) > 0.7f
                        && AriseHand.shakeFlick(AriseScene.SHAKE_START + 0.15f) > 0.5f
                        && AriseHand.shakeFlick(AriseScene.SHAKE_END + 0.05f) == 0f);

        Vec3 camera = new Vec3(0, 1.62, 0);
        Vec3 hand = new Vec3(0.2, 1.25, 0.45);
        Vec3 axis = new Vec3(0, 0.1, 1);
        List<Vec3> wide = SoulStreams.spiralPoints(hand, axis, 0.26, 0.36, 1.5, camera, 0.38);
        List<Vec3> tight = SoulStreams.spiralPoints(hand, axis, 0.05, 0.08, 1.5, camera, 0.38);
        double wideSpread = wide.stream().mapToDouble(point -> point.distanceTo(hand)).average().orElse(0);
        double tightSpread = tight.stream().mapToDouble(point -> point.distanceTo(hand)).average().orElse(0);
        boolean safeDistance = wide.stream().allMatch(point -> point.distanceTo(camera) >= 0.38);
        List<Vec3> blocked = SoulStreams.spiralPoints(camera.add(0, 0, 0.05), axis, 0.1, 0.1, 0, camera, 0.5);
        expect.accept("absorption spiral shrinks toward the hand and never crosses the camera",
                wide.size() == 6 && tight.size() == 6 && tightSpread < wideSpread && safeDistance && blocked.isEmpty());
    }

    private static void verifyCorruptionAndEyes(BiConsumer<String, Boolean> expect) {
        Vec3 floor = Vec3.ZERO;
        Vec3 contact = new Vec3(0.19, 1.44, 0.31);
        Vec3 crown = floor.add(0, 3.5 * AriseHand.CROWN_SHARE, 0);

        CorruptionLayer.Front start = CorruptionLayer.Front.spreading(contact, floor, 0.9f, 3.5f, 0, 0);
        CorruptionLayer.Front early = CorruptionLayer.Front.spreading(contact, floor, 0.9f, 3.5f, 0.25f, 0);
        CorruptionLayer.Front failPeak = CorruptionLayer.Front.spreading(contact, floor, 0.9f, 3.5f, 0.5f, 0);
        CorruptionLayer.Front full = CorruptionLayer.Front.spreading(contact, floor, 0.9f, 3.5f, 1, 0);
        CorruptionLayer.Front gone = CorruptionLayer.Front.spreading(contact, floor, 0.9f, 3.5f, 1, 1);

        expect.accept("corruption starts at contact(side) and spreads outward to the crown",
                !start.shows(contact.x, contact.y, contact.z, true)
                        && early.shows(contact.x, contact.y, contact.z, true)
                        && !early.shows(crown.x, crown.y, crown.z, true)
                        && full.shows(crown.x, crown.y, crown.z, true)
                        && !gone.shows(contact.x, contact.y, contact.z, true)
                        && !gone.shows(crown.x, crown.y, crown.z, true));
        expect.accept("soul eyes stay off on failure peak, ignite at crown on success, and fade out on vanish",
                start.reached(crown) == 0f && failPeak.reached(crown) == 0f && full.reached(crown) > 0.99f && gone.reached(crown) == 0f);
    }

    private static void verifyPushbackAndObserverBeam(BiConsumer<String, Boolean> expect) {
        Vec3 ready = new Vec3(0, 0, -2.0);
        Vec3 end = new Vec3(0, 0, -0.8);
        Vec3 pushed = AriseCinematics.pushbackSpot(ready, end);
        Vec3 shortReady = new Vec3(0, 0, -1.0);
        expect.accept("failure pushback steps half a pace toward ready without overshooting or moving when stationary",
                Math.abs(pushed.distanceTo(end) - AriseCinematics.PUSHBACK_DISTANCE) < 1.0E-4
                        && AriseCinematics.pushbackSpot(shortReady, end).equals(shortReady)
                        && AriseCinematics.pushbackSpot(end, end).equals(end));
        Vec3 beforeReject = AriseScene.pushbackOffset(ready, end, true, AriseScene.REJECT_AT - 0.05f);
        Vec3 afterReject = AriseScene.pushbackOffset(ready, end, true, AriseScene.REJECT_SETTLED);
        Vec3 onSuccess = AriseScene.pushbackOffset(ready, end, false, AriseScene.REJECT_SETTLED);
        expect.accept("pushback offset activates only on failure from REJECT_AT and stays zero on success",
                beforeReject.lengthSqr() == 0 && Math.abs(afterReject.length() - AriseCinematics.PUSHBACK_DISTANCE) < 1.0E-4
                        && onSuccess.lengthSqr() == 0);
        expect.accept("observer beam runs only for outside viewers between inspect and outcome end",
                !AriseScene.observerBeamActive(true, false, AriseScene.CONTACT_AT, 0)
                        && !AriseScene.observerBeamActive(false, false, AriseScene.INSPECT_AT - 0.1f, 0)
                        && AriseScene.observerBeamActive(false, false, AriseScene.CONTACT_AT, 0)
                        && !AriseScene.observerBeamActive(false, true, AriseScene.REJECT_AT + 0.1f, 0)
                        && AriseScene.observerBeamActive(false, false, AriseScene.STARTLE_AT + 0.9f, 1.8f));
    }

    private static void verifyKneelHighAndResist(BiConsumer<String, Boolean> expect) {
        AriseStaging low = AriseStaging.automatic(1.4f, 0.9f);
        AriseStaging wither = AriseStaging.of("minecraft:wither");
        AriseStaging warden = AriseStaging.of("minecraft:warden");
        AriseStaging parsedKneel = AriseStaging.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"kneel\":true,\"resists\":true}")).getOrThrow();
        expect.accept("low bosses kneel automatically while tall bosses stand and codec parses kneel/resists",
                low.kneel() && !wither.kneel() && !warden.kneel() && parsedKneel.kneel() && parsedKneel.resists());
        expect.accept("kneel curve lowers after walking and rises back to standing by scene end",
                AriseHand.kneel(true, false, AriseScene.WALK_END, AriseScene.SUCCESS_EXIT_AT, AriseScene.SUCCESS_END_AT) == 0f
                        && AriseHand.kneel(true, false, AriseScene.CONTACT_AT, AriseScene.SUCCESS_EXIT_AT, AriseScene.SUCCESS_END_AT) > 0.99f
                        && AriseHand.kneel(true, false, AriseScene.SUCCESS_END_AT, AriseScene.SUCCESS_EXIT_AT, AriseScene.SUCCESS_END_AT) == 0f
                        && AriseHand.kneel(false, false, AriseScene.CONTACT_AT, AriseScene.SUCCESS_EXIT_AT, AriseScene.SUCCESS_END_AT) == 0f);
        expect.accept("arise_kneel animation resource exists for low bosses",
                AriseScene.class.getResource("/assets/celestialskilltree/player_animations/arise_kneel.json") != null);
        expect.accept("high-boss camera pitch clamp keeps raised hands framed without changing Wither pitch",
                AriseCamera.framePitch(-41f, 12f, 1f) == -41f
                        && Math.abs(AriseCamera.framePitch(-68f, -20f, 1f) - (-40f)) < 0.01f
                        && Math.abs(AriseCamera.framePitch(15f, -20f, 1f) - 0f) < 0.01f);
        float resistOffset = AriseCinematics.RESIST_TICKS / 20f;
        float resistReject = AriseScene.REJECT_AT + resistOffset;
        float resistCorrupted = AriseScene.CORRUPTED_AT + resistOffset;
        expect.accept("warden resists on success with extra server ticks while wither does not",
                warden.resists() && !wither.resists()
                        && AriseCinematics.resistTicks(warden, true) == AriseCinematics.RESIST_TICKS
                        && AriseCinematics.resistTicks(warden, false) == 0
                        && AriseCinematics.resistTicks(wither, true) == 0);
        expect.accept("boss resistance stands up, stares, holds corruption and then yields to full corruption",
                AriseScene.resistRise(AriseScene.RESIST_START - 0.05f) == 0f
                        && AriseScene.resistRise(AriseScene.RESIST_PEAK) > 0.99f
                        && AriseScene.resistStare(6.5f, resistReject) > 0.99f
                        && AriseScene.resistStare(resistReject, resistReject) == 0f
                        && AriseScene.resistCorruption(6.3f, resistCorrupted) < 0.35f
                        && AriseScene.resistCorruption(resistCorrupted, resistCorrupted) > 0.99f);
    }

    private static void verifyAllyIntro(BiConsumer<String, Boolean> expect) {
        expect.accept("ally intro bars fade in, hold during reveal and fade out cleanly",
                SummonReveal.introBars(0f) == 0.0
                        && SummonReveal.introBars(SummonReveal.INTRO_IN) > 0.99
                        && SummonReveal.introBars(SummonReveal.INTRO_EXIT) > 0.99
                        && SummonReveal.introBars(SummonReveal.INTRO_END) == 0.0);
        expect.accept("ally intro gaze rises monotonically from base to crown",
                SummonReveal.introRise(SummonReveal.INTRO_RISE_START) == 0.0
                        && SummonReveal.introRise((SummonReveal.INTRO_RISE_START + SummonReveal.INTRO_RISE_END) * 0.5f) > 0.3
                        && SummonReveal.introRise(SummonReveal.INTRO_RISE_END) > 0.99);
    }
}
