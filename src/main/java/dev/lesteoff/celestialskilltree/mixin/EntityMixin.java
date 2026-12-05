package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.BackportedAttributes;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @ModifyVariable(method = "setSecondsOnFire", at = @At(value = "LOAD", ordinal = 1), index = 2, require = 0)
    private int celestialskilltree$burningTime(int fireTicks) {
        if ((Object) this instanceof LivingEntity living) {
            return Mth.floor(fireTicks * BackportedAttributes.value(living, ModAttributes.BURNING_TIME));
        }
        return fireTicks;
    }
}
