package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.food.CookingEvents;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
    @Inject(method = "checkTakeAchievements", at = @At("HEAD"))
    private void celestialskilltree$enterCraftingGrid(ItemStack stack, CallbackInfo callback) {
        CookingEvents.enterCraftingGrid();
    }

    @Inject(method = "checkTakeAchievements", at = @At("RETURN"))
    private void celestialskilltree$leaveCraftingGrid(ItemStack stack, CallbackInfo callback) {
        CookingEvents.leaveCraftingGrid();
    }
}
