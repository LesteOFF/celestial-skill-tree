package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.summon.AnimationAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.entity.AnimationMonster.LLibrary_Monster", remap = false)
public abstract class CataclysmAnimationMixin {
    @Inject(method = "setAnimation", at = @At("HEAD"), cancellable = true, require = 0)
    private void celestialskilltree$holdCommandedAttack(@Coerce Object animation, CallbackInfo info) {
        if (AnimationAbilities.blocks(this, animation)) {
            info.cancel();
        }
    }
}
