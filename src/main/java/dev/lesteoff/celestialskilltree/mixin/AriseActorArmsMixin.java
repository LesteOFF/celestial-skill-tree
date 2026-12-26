package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.client.summon.AriseActorPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class AriseActorArmsMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void celestialskilltree$poseActorArms(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                                                  float headPitch, CallbackInfo callback) {
        AriseActorPose.apply((HumanoidModel<?>) (Object) this, entity);
    }
}
