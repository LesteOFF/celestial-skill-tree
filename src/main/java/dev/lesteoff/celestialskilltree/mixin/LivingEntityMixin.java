package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.BackportedAttributes;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    private LivingEntity celestialskilltree$self() {
        return (LivingEntity) (Object) this;
    }

    @ModifyConstant(method = "getJumpPower", constant = @Constant(floatValue = 0.42F), require = 0)
    private float celestialskilltree$jumpStrength(float vanilla) {
        return (float) BackportedAttributes.value(celestialskilltree$self(), ModAttributes.JUMP_STRENGTH);
    }

    @ModifyVariable(method = "travel", at = @At(value = "LOAD", ordinal = 0), index = 11, require = 0)
    private float celestialskilltree$waterMovementEfficiency(float depthStrider) {
        return BackportedAttributes.depthStriderWithWaterEfficiency(celestialskilltree$self(), depthStrider);
    }

    @Inject(method = "getBlockSpeedFactor", at = @At("RETURN"), cancellable = true)
    private void celestialskilltree$movementEfficiency(CallbackInfoReturnable<Float> callback) {
        double efficiency = BackportedAttributes.value(celestialskilltree$self(), ModAttributes.MOVEMENT_EFFICIENCY);
        if (efficiency > 0) {
            callback.setReturnValue(Mth.lerp((float) efficiency, callback.getReturnValue(), 1.0F));
        }
    }

    @Inject(method = "decreaseAirSupply", at = @At("HEAD"), cancellable = true)
    private void celestialskilltree$oxygenBonus(int air, CallbackInfoReturnable<Integer> callback) {
        double bonus = BackportedAttributes.value(celestialskilltree$self(), ModAttributes.OXYGEN_BONUS);
        if (bonus > 0) {
            callback.setReturnValue(BackportedAttributes.keepsAir(celestialskilltree$self(), bonus) ? air : air - 1);
        }
    }
}
