package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.client.summon.AriseScene;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class AriseActorOffsetMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), cancellable = true)
    private void celestialskilltree$plantActorFeet(AbstractClientPlayer player, float partialTick, CallbackInfoReturnable<Vec3> callback) {
        double drop = AriseScene.footDrop(player);
        if (drop > 0) {
            callback.setReturnValue(callback.getReturnValue().add(0, -drop, 0));
        }
    }
}
