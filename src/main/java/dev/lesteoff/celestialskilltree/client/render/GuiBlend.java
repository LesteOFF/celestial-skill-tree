package dev.lesteoff.celestialskilltree.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;

final class GuiBlend {
    private GuiBlend() {
    }

    static void begin() {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }

    static void end() {
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
