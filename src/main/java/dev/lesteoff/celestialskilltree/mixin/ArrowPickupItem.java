package dev.lesteoff.celestialskilltree.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractArrow.class)
public interface ArrowPickupItem {
    @Invoker("getPickupItem")
    ItemStack celestialskilltree$pickupItem();
}
