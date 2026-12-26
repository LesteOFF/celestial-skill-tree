package dev.lesteoff.celestialskilltree.mixin;

import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WalkAnimationState.class)
public interface WalkAnimationStateAccessor {
    @Accessor("position")
    void celestialskilltree$setPosition(float position);

    @Accessor("speedOld")
    void celestialskilltree$setPreviousSpeed(float speed);
}
