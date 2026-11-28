package dev.lesteoff.celestialskilltree.client.screen;

import net.minecraft.resources.ResourceLocation;

record ButtonSprites(ResourceLocation enabled, ResourceLocation disabled, ResourceLocation enabledFocused) {
    ResourceLocation get(boolean active, boolean focused) {
        if (!active) {
            return disabled;
        }
        return focused ? enabledFocused : enabled;
    }
}
