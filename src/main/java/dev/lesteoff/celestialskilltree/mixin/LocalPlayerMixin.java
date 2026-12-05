package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.BackportedAttributes;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @ModifyConstant(method = "aiStep", constant = @Constant(floatValue = 0.3F), require = 0)
    private float celestialskilltree$sneakingSpeed(float vanilla) {
        return (float) BackportedAttributes.value((LocalPlayer) (Object) this, ModAttributes.SNEAKING_SPEED);
    }
}
