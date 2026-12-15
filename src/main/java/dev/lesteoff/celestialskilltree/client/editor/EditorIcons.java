package dev.lesteoff.celestialskilltree.client.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class EditorIcons {
    static final int SIZE = 16;
    private static final String FOLDER = "hud/icon/editor/";
    private static final Map<String, Optional<ResourceLocation>> KNOWN = new HashMap<>();

    private EditorIcons() {
    }

    static Optional<ResourceLocation> field(String field) {
        return sprite("field_" + field);
    }

    static Optional<ResourceLocation> value(String value) {
        return sprite("value_" + value);
    }

    static ResourceLocation ui(String name) {
        return sprite("ui_" + name).orElse(MissingTextureAtlasSprite.getLocation());
    }

    static void draw(GuiGraphics graphics, ResourceLocation icon, int x, int y) {
        RenderSystem.enableBlend();
        graphics.blitSprite(icon, x, y, SIZE, SIZE);
        RenderSystem.disableBlend();
    }

    static void forget() {
        KNOWN.clear();
    }

    private static Optional<ResourceLocation> sprite(String name) {
        return KNOWN.computeIfAbsent(name, missing -> {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, FOLDER + name);
            boolean present = !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name()
                    .equals(MissingTextureAtlasSprite.getLocation());
            return present ? Optional.of(id) : Optional.empty();
        });
    }
}
