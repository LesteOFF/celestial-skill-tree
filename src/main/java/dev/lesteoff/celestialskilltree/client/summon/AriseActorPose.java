package dev.lesteoff.celestialskilltree.client.summon;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;

public final class AriseActorPose {
    private AriseActorPose() {
    }

    public static void apply(HumanoidModel<?> model, Entity entity) {
        if (entity instanceof AbstractClientPlayer actor) {
            AriseScene.playedBy(entity).ifPresent(scene -> pose(model, actor, scene, scene.frameTime()));
        }
    }

    private static void pose(HumanoidModel<?> model, AbstractClientPlayer actor, AriseScene.Scene scene, float time) {
        float side = AriseHand.side(actor);
        float kneel = AriseHand.kneel(scene, time);
        if (kneel > 0) {
            ModelPart frontLeg = side > 0 ? model.leftLeg : model.rightLeg;
            ModelPart backLeg = side > 0 ? model.rightLeg : model.leftLeg;
            blend(frontLeg, AriseHand.kneelLegPose(true, side), kneel);
            blend(backLeg, AriseHand.kneelLegPose(false, side), kneel);
        }
        float raised = AriseHand.raised(scene, time);
        if (raised <= 0) {
            return;
        }
        ModelPart main = side > 0 ? model.rightArm : model.leftArm;
        ModelPart free = side > 0 ? model.leftArm : model.rightArm;
        AriseHand.Angles reach = AriseHand.mainPose(scene, AriseHand.feet(scene, side, time), side, AriseHand.slim(actor), time);
        blend(main, reach, raised);
        blend(free, AriseHand.freePose(scene, side, time), raised);
    }

    private static void blend(ModelPart arm, AriseHand.Angles target, float weight) {
        new AriseHand.Angles(arm.xRot, arm.yRot, arm.zRot).lerp(target, weight).applyTo(arm);
    }
}
