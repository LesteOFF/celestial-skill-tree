package dev.lesteoff.celestialskilltree.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lesteoff.celestialskilltree.client.summon.AriseScene;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
public abstract class AriseSoundMixin {
    @ModifyReturnValue(method = "getVolume", at = @At("RETURN"))
    private float celestialskilltree$hushDuringArise(float volume, SoundSource source) {
        return volume * AriseScene.soundScale(source);
    }
}
