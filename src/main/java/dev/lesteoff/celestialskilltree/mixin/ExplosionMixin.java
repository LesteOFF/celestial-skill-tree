package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.BackportedAttributes;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @ModifyArg(method = "explode", index = 1, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/ProtectionEnchantment;getExplosionKnockbackAfterDampener(Lnet/minecraft/world/entity/LivingEntity;D)D"))
    private double celestialskilltree$explosionKnockbackResistance(LivingEntity entity, double knockback) {
        return knockback * (1.0 - BackportedAttributes.value(entity, ModAttributes.EXPLOSION_KNOCKBACK_RESISTANCE));
    }
}
