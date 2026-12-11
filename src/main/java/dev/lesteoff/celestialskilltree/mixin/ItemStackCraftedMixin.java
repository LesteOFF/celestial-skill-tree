package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.food.CookingEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public abstract class ItemStackCraftedMixin {
    @Inject(method = "onCraftedBy", at = @At("HEAD"))
    private void celestialskilltree$markCookedFood(Level level, Player player, int amount, CallbackInfo callback) {
        CookingEvents.onCrafted((ItemStack) (Object) this, level, player);
    }
}
