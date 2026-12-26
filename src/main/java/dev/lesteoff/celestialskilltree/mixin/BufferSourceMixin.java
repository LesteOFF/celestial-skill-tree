package dev.lesteoff.celestialskilltree.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.lesteoff.celestialskilltree.client.summon.HologramRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiBufferSource.BufferSource.class)
public abstract class BufferSourceMixin {
    @Inject(method = "getBuffer", at = @At("HEAD"), cancellable = true)
    private void celestialskilltree$shadowStrayDraws(RenderType type, CallbackInfoReturnable<VertexConsumer> answer) {
        HologramRenderer.reroute((MultiBufferSource) (Object) this, type).ifPresent(answer::setReturnValue);
    }
}
