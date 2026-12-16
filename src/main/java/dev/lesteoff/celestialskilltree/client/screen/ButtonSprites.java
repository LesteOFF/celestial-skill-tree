package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.resources.ResourceLocation;

public record ButtonSprites(ResourceLocation enabled, ResourceLocation disabled, ResourceLocation enabledFocused) {
    public ResourceLocation get(boolean active, boolean focused) {
        if (!active) {
            return disabled;
        }
        return focused ? enabledFocused : enabled;
    }
}
