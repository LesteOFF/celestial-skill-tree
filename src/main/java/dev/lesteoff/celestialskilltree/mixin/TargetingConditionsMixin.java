package dev.lesteoff.celestialskilltree.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TargetingConditions.class)
public abstract class TargetingConditionsMixin {
    @WrapOperation(method = "test", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;canAttackType(Lnet/minecraft/world/entity/EntityType;)Z"))
    private boolean celestialskilltree$alliesAttackAnyType(LivingEntity attacker, EntityType<?> type, Operation<Boolean> original) {
        return Allies.isAlly(attacker) || original.call(attacker, type);
    }
}
