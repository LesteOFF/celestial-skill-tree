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
    static final int SMALL_SIZE = 12;
    private static final String FOLDER = "hud/icon/editor/";
    private static final Map<String, Optional<ResourceLocation>> KNOWN = new HashMap<>();
    static final ResourceLocation PLUS = line("plus");
    static final ResourceLocation MINUS = line("minus");
    static final ResourceLocation CHECK = line("check");
    static final ResourceLocation CLOSE = line("close");
    static final ResourceLocation TRASH = line("trash");
    static final ResourceLocation LINK = line("link");
    static final ResourceLocation MOVE = line("move");
    static final ResourceLocation UNDO = line("undo");
    static final ResourceLocation REDO = line("redo");
    static final ResourceLocation RELOAD = line("reload");
    static final ResourceLocation UP = line("up");
    static final ResourceLocation DOWN = line("down");
    static final ResourceLocation CHEVRON = line("chev");
    static final ResourceLocation SEARCH = line("search");
    static final ResourceLocation HELP = line("help");
    static final ResourceLocation COPY = line("copy");
    static final ResourceLocation MORE = line("more");
    static final ResourceLocation PANEL_LEFT = line("panel_left");
    static final ResourceLocation PANEL_RIGHT = line("panel_right");

    static ResourceLocation line(String name) {
        return ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "hud/icon/line/" + name);
    }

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
        draw(graphics, icon, x, y, SIZE);
    }

    static void draw(GuiGraphics graphics, ResourceLocation icon, int x, int y, int size) {
        RenderSystem.enableBlend();
        graphics.blitSprite(icon, x, y, size, size);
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
