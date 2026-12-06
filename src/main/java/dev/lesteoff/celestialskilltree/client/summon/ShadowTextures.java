package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.platform.NativeImage;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import org.lwjgl.opengl.GL11;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

final class ShadowTextures {
    private static final int OPAQUE_BLACK = 0xFF000000;
    private static final Map<ResourceLocation, Optional<ResourceLocation>> SKINS = new HashMap<>();
    private static final Map<ResourceLocation, Optional<ResourceLocation>> EYES = new HashMap<>();
    private static final Map<ResourceLocation, Optional<ResourceLocation>> FEATURES = new HashMap<>();

    private ShadowTextures() {
    }

    static Optional<ResourceLocation> skin(ResourceLocation texture) {
        return SKINS.computeIfAbsent(texture, key -> register("skin", key, ShadowTextures::shell));
    }

    static Optional<ResourceLocation> eyes(ResourceLocation texture) {
        return EYES.computeIfAbsent(texture, key -> register("eyes", key, ShadowTextures::lit));
    }

    static Optional<ResourceLocation> features(ResourceLocation texture) {
        return FEATURES.computeIfAbsent(texture, key -> register("features", key, ShadowTextures::featureGlow));
    }

    private static Optional<ResourceLocation> register(String kind, ResourceLocation source, UnaryOperator<NativeImage> derive) {
        return read(source).map(image -> {
            try (image) {
                ResourceLocation location = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID,
                        "shadow/" + kind + "/" + source.getNamespace() + "/" + source.getPath());
                Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(derive.apply(image)));
                return location;
            }
        });
    }

    private static Optional<NativeImage> read(ResourceLocation location) {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            return fromGpu(location);
        }
        try (InputStream stream = resource.get().open()) {
            return Optional.of(NativeImage.read(stream));
        } catch (IOException | RuntimeException unreadable) {
            CelestialSkillTree.LOGGER.warn("Shadow texture {} cannot be read", location, unreadable);
            return Optional.empty();
        }
    }

    private static Optional<NativeImage> fromGpu(ResourceLocation location) {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(location, MissingTextureAtlasSprite.getTexture());
        if (texture == MissingTextureAtlasSprite.getTexture()) {
            return Optional.empty();
        }
        RenderSystem.bindTexture(texture.getId());
        int width = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (width <= 0 || height <= 0) {
            return Optional.empty();
        }
        NativeImage image = new NativeImage(width, height, false);
        image.downloadTexture(0, false);
        return Optional.of(image);
    }

    private static NativeImage shell(NativeImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = source.getPixelRGBA(x, y);
            }
        }
        int[] skin = ShadowSkin.build(pixels, width, height);
        NativeImage shell = new NativeImage(width * 2, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width * 2; x++) {
                shell.setPixelRGBA(x, y, skin[y * width * 2 + x]);
            }
        }
        return shell;
    }

    private static NativeImage lit(NativeImage source) {
        NativeImage glow = new NativeImage(source.getWidth(), source.getHeight(), false);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int abgr = source.getPixelRGBA(x, y);
                int light = ShadowSkin.luma(abgr) * (abgr >>> 24) / 255;
                glow.setPixelRGBA(x, y, OPAQUE_BLACK | light << 16 | light << 8 | light);
            }
        }
        return glow;
    }

    private static NativeImage featureGlow(NativeImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = source.getPixelRGBA(x, y);
            }
        }
        int[] mask = ShadowSkin.eyeMask(pixels, width, height);
        NativeImage glow = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                glow.setPixelRGBA(x, y, mask[y * width + x]);
            }
        }
        return glow;
    }
}
