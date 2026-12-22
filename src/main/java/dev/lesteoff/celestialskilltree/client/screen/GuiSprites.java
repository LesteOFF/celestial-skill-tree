package dev.lesteoff.celestialskilltree.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class GuiSprites {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ResourceLocation, Sprite> SPRITES = new HashMap<>();

    private GuiSprites() {
    }

    public static void blit(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        if (width > 0 && height > 0) {
            Sprite resolved = SPRITES.computeIfAbsent(sprite, GuiSprites::load);
            resolved.scaling().draw(graphics, resolved.texture(), x, y, width, height);
        }
    }

    public static void clearCache() {
        SPRITES.clear();
    }

    public static boolean exists(ResourceLocation sprite) {
        return Minecraft.getInstance().getResourceManager().getResource(texture(sprite)).isPresent();
    }

    private static ResourceLocation texture(ResourceLocation sprite) {
        return new ResourceLocation(sprite.getNamespace(), "textures/gui/sprites/" + sprite.getPath() + ".png");
    }

    private static Sprite load(ResourceLocation sprite) {
        ResourceLocation texture = texture(sprite);
        ResourceLocation metadata = new ResourceLocation(texture.getNamespace(), texture.getPath() + ".mcmeta");
        return new Sprite(texture, Minecraft.getInstance().getResourceManager().getResource(metadata)
                .flatMap(resource -> readScaling(texture, metadata, resource)).orElse(Stretch.INSTANCE));
    }

    private static Optional<Scaling> readScaling(ResourceLocation texture, ResourceLocation metadata, Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (GsonHelper.isObjectNode(root, "animation")) {
                return Optional.of(filmstrip(texture, root.getAsJsonObject("animation")));
            }
            JsonObject gui = GsonHelper.getAsJsonObject(root, "gui", new JsonObject());
            return Optional.of(GsonHelper.isObjectNode(gui, "scaling") ? scaling(gui.getAsJsonObject("scaling")) : Stretch.INSTANCE);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Invalid GUI sprite metadata {}", metadata, e);
            return Optional.empty();
        }
    }

    private static Filmstrip filmstrip(ResourceLocation texture, JsonObject animation) throws IOException {
        int frameCount = frameCount(texture, animation);
        int defaultTime = GsonHelper.getAsInt(animation, "frametime", 1);
        List<Integer> timeline = new ArrayList<>();
        for (JsonElement frame : GsonHelper.getAsJsonArray(animation, "frames", new JsonArray())) {
            boolean timed = frame.isJsonObject();
            int index = timed ? GsonHelper.getAsInt(frame.getAsJsonObject(), "index") : frame.getAsInt();
            int time = timed ? GsonHelper.getAsInt(frame.getAsJsonObject(), "time", defaultTime) : defaultTime;
            timeline.addAll(Collections.nCopies(time, index));
        }
        for (int index = 0; index < frameCount && !animation.has("frames"); index++) {
            timeline.addAll(Collections.nCopies(defaultTime, index));
        }
        return new Filmstrip(List.copyOf(timeline), frameCount);
    }

    private static int frameCount(ResourceLocation texture, JsonObject animation) throws IOException {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(texture); NativeImage image = NativeImage.read(stream)) {
            return image.getHeight() / GsonHelper.getAsInt(animation, "height", image.getWidth());
        }
    }

    private static Scaling scaling(JsonObject json) {
        String type = GsonHelper.getAsString(json, "type", "stretch");
        if (type.equals("stretch")) {
            return Stretch.INSTANCE;
        }
        int width = GsonHelper.getAsInt(json, "width");
        int height = GsonHelper.getAsInt(json, "height");
        return type.equals("tile") ? new Tile(width, height) : new NineSlice(width, height, border(json.get("border")));
    }

    private static Border border(JsonElement json) {
        if (json.isJsonPrimitive()) {
            int size = json.getAsInt();
            return new Border(size, size, size, size);
        }
        JsonObject sides = json.getAsJsonObject();
        return new Border(GsonHelper.getAsInt(sides, "left"), GsonHelper.getAsInt(sides, "top"),
                GsonHelper.getAsInt(sides, "right"), GsonHelper.getAsInt(sides, "bottom"));
    }

    private static void tile(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height,
                             int u, int v, int tileWidth, int tileHeight, int textureWidth, int textureHeight) {
        if (width <= 0 || height <= 0 || tileWidth <= 0 || tileHeight <= 0) {
            return;
        }
        for (int dx = 0; dx < width; dx += tileWidth) {
            int pieceWidth = Math.min(tileWidth, width - dx);
            for (int dy = 0; dy < height; dy += tileHeight) {
                int pieceHeight = Math.min(tileHeight, height - dy);
                graphics.blit(texture, x + dx, y + dy, pieceWidth, pieceHeight, u, v, pieceWidth, pieceHeight, textureWidth, textureHeight);
            }
        }
    }

    private record Sprite(ResourceLocation texture, Scaling scaling) {
    }

    private interface Scaling {
        void draw(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height);
    }

    private enum Stretch implements Scaling {
        INSTANCE;

        @Override
        public void draw(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
            graphics.blit(texture, x, y, width, height, 0, 0, 1, 1, 1, 1);
        }
    }

    private record Filmstrip(List<Integer> timeline, int frameCount) implements Scaling {
        private static final long MILLIS_PER_TICK = 50;

        @Override
        public void draw(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
            int frame = timeline.get((int) (Util.getMillis() / MILLIS_PER_TICK % timeline.size()));
            graphics.blit(texture, x, y, width, height, 0, frame, 1, 1, 1, frameCount);
        }
    }

    private record Tile(int tileWidth, int tileHeight) implements Scaling {
        @Override
        public void draw(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
            tile(graphics, texture, x, y, width, height, 0, 0, tileWidth, tileHeight, tileWidth, tileHeight);
        }
    }

    private record Border(int left, int top, int right, int bottom) {
    }

    private record NineSlice(int spriteWidth, int spriteHeight, Border border) implements Scaling {
        @Override
        public void draw(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
            int left = Math.min(border.left(), width / 2);
            int right = Math.min(border.right(), width / 2);
            int top = Math.min(border.top(), height / 2);
            int bottom = Math.min(border.bottom(), height / 2);
            int[] destX = {x, x + left, x + width - right};
            int[] destWidth = {left, width - left - right, right};
            int[] srcU = {0, left, spriteWidth - right};
            int[] srcWidth = {left, spriteWidth - left - right, right};
            int[] destY = {y, y + top, y + height - bottom};
            int[] destHeight = {top, height - top - bottom, bottom};
            int[] srcV = {0, top, spriteHeight - bottom};
            int[] srcHeight = {top, spriteHeight - top - bottom, bottom};
            for (int column = 0; column < 3; column++) {
                for (int row = 0; row < 3; row++) {
                    tile(graphics, texture, destX[column], destY[row], destWidth[column], destHeight[row],
                            srcU[column], srcV[row], srcWidth[column], srcHeight[row], spriteWidth, spriteHeight);
                }
            }
        }
    }
}
