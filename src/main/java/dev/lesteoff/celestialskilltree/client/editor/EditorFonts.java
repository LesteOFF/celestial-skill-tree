package dev.lesteoff.celestialskilltree.client.editor;

import com.mojang.blaze3d.font.GlyphProvider;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.ResourceLocation;

final class EditorFonts {
    private static final ResourceLocation NAME = new ResourceLocation(CelestialSkillTree.MODID, "editor");
    private static final ResourceLocation FILE = new ResourceLocation(CelestialSkillTree.MODID, "editor.ttf");
    private static final float SIZE = 8;
    private static final float HALF_BASELINE_DROP = 1.5f;
    private static FontSet fontSet;
    private static Font font;
    private static int builtScale;

    private EditorFonts() {
    }

    static Font font() {
        int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
        if (font == null || scale != builtScale) {
            rebuild(scale);
        }
        return font;
    }

    private static void rebuild(int scale) {
        Minecraft minecraft = Minecraft.getInstance();
        builtScale = scale;
        try {
            FontSet next = load(minecraft, scale);
            if (fontSet != null) {
                fontSet.close();
            }
            fontSet = next;
            font = new Font(location -> next, false);
        } catch (IOException exception) {
            CelestialSkillTree.LOGGER.warn("Editor font failed to load, using the default font", exception);
            font = minecraft.font;
        }
    }

    private static TrueTypeGlyphProviderDefinition.Shift baselineShift(int scale) {
        return new TrueTypeGlyphProviderDefinition.Shift(0, Math.round(HALF_BASELINE_DROP * scale) / (float) scale);
    }

    private static FontSet load(Minecraft minecraft, int scale) throws IOException {
        GlyphProvider provider = new TrueTypeGlyphProviderDefinition(FILE, SIZE, scale, baselineShift(scale), "")
                .unpack().left().orElseThrow().load(minecraft.getResourceManager());
        FontSet set = new FontSet(minecraft.getTextureManager(), NAME);
        set.reload(List.of(provider));
        return set;
    }
}
