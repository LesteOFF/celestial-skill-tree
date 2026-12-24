package dev.lesteoff.celestialskilltree.mixin;

import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "team.lodestar.lodestone.handlers.LodestoneAttributeEventHandler", remap = false)
public abstract class LodestoneMagicDamageMixin {
    @Redirect(method = "processAttributes", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/entity/living/LivingDamageEvent$Pre;getOriginalDamage()F"), require = 0, remap = false)
    private static float celestialskilltree$startFromTheChangedDamage(LivingDamageEvent.Pre event) {
        return event.getNewDamage();
    }
}
