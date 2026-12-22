package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackDurabilityMixin {
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void celestialskilltree$preventDurabilityLoss(int damage, RandomSource random, ServerPlayer player,
                                                          CallbackInfoReturnable<Boolean> callback) {
        if (damage > 0 && player != null && LegendaryEffects.preventsDurabilityLoss(player)) {
            callback.setReturnValue(false);
        }
    }
}
