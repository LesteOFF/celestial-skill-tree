package dev.lesteoff.celestialskilltree.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LastHurtAccessor {
    @Accessor("lastHurt")
    float celestialskilltree$lastHurt();

    @Accessor("lastHurt")
    void celestialskilltree$setLastHurt(float amount);
}
