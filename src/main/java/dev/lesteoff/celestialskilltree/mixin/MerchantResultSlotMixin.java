package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.food.CookingEvents;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantResultSlot.class)
public abstract class MerchantResultSlotMixin {
    @Inject(method = "checkTakeAchievements", at = @At("HEAD"))
    private void celestialskilltree$pauseCooking(ItemStack stack, CallbackInfo callback) {
        CookingEvents.pause();
    }

    @Inject(method = "checkTakeAchievements", at = @At("RETURN"))
    private void celestialskilltree$resumeCooking(ItemStack stack, CallbackInfo callback) {
        CookingEvents.resume();
    }
}
