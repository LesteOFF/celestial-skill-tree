package dev.lesteoff.celestialskilltree.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TargetingConditions.class)
public abstract class TargetingConditionsMixin {
    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void celestialskilltree$alliesSpareFriends(LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> result) {
        if (Allies.isAlly(attacker) && Allies.spares(attacker, target)) {
            result.setReturnValue(false);
        }
    }

    @WrapOperation(method = "test", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;canAttackType(Lnet/minecraft/world/entity/EntityType;)Z"))
    private boolean celestialskilltree$alliesAttackAnyType(LivingEntity attacker, EntityType<?> type, Operation<Boolean> original) {
        return Allies.isAlly(attacker) || original.call(attacker, type);
    }
}
