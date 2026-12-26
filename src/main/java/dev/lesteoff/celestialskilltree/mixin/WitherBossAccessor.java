package dev.lesteoff.celestialskilltree.mixin;

import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WitherBoss.class)
public interface WitherBossAccessor {
    @Accessor("xRotHeads")
    float[] celestialskilltree$xRotHeads();

    @Accessor("yRotHeads")
    float[] celestialskilltree$yRotHeads();
}
