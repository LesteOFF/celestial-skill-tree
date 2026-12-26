package dev.lesteoff.celestialskilltree.client.classes;

import dev.lesteoff.celestialskilltree.client.render.BackgroundRenderer;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.client.gui.GuiGraphics;

public interface ClassTreeSkin {
    ClassTreeSkin DEFAULT = new ClassTreeSkin() {
    };

    default void renderBackground(GuiGraphics graphics, int width, int height, Camera camera, double seconds) {
        BackgroundRenderer.render(graphics, width, height, camera.centerX(), camera.centerY(), seconds);
    }

    default String frame(SkillNodeDefinition node) {
        return node.frame();
    }

    default String icon(SkillNodeDefinition node) {
        return node.icon();
    }
}
