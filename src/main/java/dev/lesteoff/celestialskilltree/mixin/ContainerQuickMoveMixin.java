package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.effects.food.CookingEvents;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class ContainerQuickMoveMixin {
    @Shadow
    @Final
    public NonNullList<Slot> slots;

    @Inject(method = "doClick", at = @At("HEAD"))
    private void celestialskilltree$startClick(int slotId, int button, ClickType clickType, Player player, CallbackInfo callback) {
        CookingEvents.resumeAll();
    }

    @Inject(method = "doClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private void celestialskilltree$markBeforeQuickMove(int slotId, int button, ClickType clickType, Player player, CallbackInfo callback) {
        CookingEvents.beforeQuickMove(slots.get(slotId), player);
    }

    @Inject(method = "doClick", at = @At("RETURN"))
    private void celestialskilltree$endClick(int slotId, int button, ClickType clickType, Player player, CallbackInfo callback) {
        CookingEvents.finishClick();
    }
}
