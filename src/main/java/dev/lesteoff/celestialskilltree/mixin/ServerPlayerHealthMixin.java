package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.server.SavedHealth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerHealthMixin {
    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void celestialskilltree$rememberSavedHealth(CompoundTag saved, CallbackInfo callback) {
        if (saved.contains("Health", Tag.TAG_ANY_NUMERIC)) {
            SavedHealth.remember(((ServerPlayer) (Object) this).getUUID(), saved.getFloat("Health"));
        }
    }
}
