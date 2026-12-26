package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.client.summon.MarkGlow;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "doEntityOutline", at = @At("RETURN"))
    private void celestialskilltree$drawMarkGlow(CallbackInfo callback) {
        MarkGlow.render();
    }
}
