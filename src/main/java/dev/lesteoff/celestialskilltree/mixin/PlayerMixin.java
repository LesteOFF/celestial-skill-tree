package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.BackportedAttributes;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Redirect(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getSweepingDamageRatio(Lnet/minecraft/world/entity/LivingEntity;)F"))
    private float celestialskilltree$sweepingDamageRatio(LivingEntity attacker) {
        return EnchantmentHelper.getSweepingDamageRatio(attacker)
                + (float) BackportedAttributes.value(attacker, ModAttributes.SWEEPING_DAMAGE_RATIO);
    }
}
