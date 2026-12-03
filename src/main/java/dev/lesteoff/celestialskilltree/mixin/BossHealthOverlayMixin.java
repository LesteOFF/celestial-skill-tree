package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.client.summon.AllyBossBars;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin {
    @Shadow
    @Final
    Map<UUID, LerpingBossEvent> events;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void celestialskilltree$dropAllyBars(ClientboundBossEventPacket packet, CallbackInfo info) {
        AllyBossBars.forgetHidden(events);
        if (AllyBossBars.swallows(packet)) {
            info.cancel();
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void celestialskilltree$forgetAllyBars(CallbackInfo info) {
        AllyBossBars.forgetHidden(events);
    }
}
