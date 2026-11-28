package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.client.ConfiguredNotice;
import net.minecraft.client.gui.components.Button;
import net.minecraftforge.client.gui.ModListScreen;
import net.minecraftforge.client.gui.widget.ModListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModListScreen.class, remap = false)
public abstract class ModListScreenMixin {
    @Shadow
    private ModListWidget.ModEntry selected;

    @Shadow
    private Button configButton;

    @Inject(method = "updateCache", at = @At("TAIL"))
    private void celestialskilltree$markMissingConfigured(CallbackInfo ci) {
        ConfiguredNotice.style(configButton, selected == null ? "" : selected.getInfo().getModId());
    }
}
