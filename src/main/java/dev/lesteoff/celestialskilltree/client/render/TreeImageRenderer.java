package dev.lesteoff.celestialskilltree.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.lesteoff.celestialskilltree.client.screen.Camera;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class TreeImageRenderer {
    private static final double MIN_TEXT_SCALE = 0.25;
    private static final float ITEM_PIXELS = 16f;
    private static final Map<String, Optional<Vec2>> DIMENSION_CACHE = new HashMap<>();

    private TreeImageRenderer() {
    }

    public static void render(GuiGraphics graphics, Font font, List<TreeImage> images, Camera camera) {
        if (images == null || images.isEmpty()) {
            return;
        }
        for (TreeImage image : images) {
            double cx = camera.toScreenX(image.position().x());
            double cy = camera.toScreenY(image.position().y());
            double sw = image.width() * camera.zoomValue();
            double sh = image.height() * camera.zoomValue();
            double radius = Math.hypot(sw, sh) / 2.0;
            if (cx + radius < camera.left() || cx - radius > camera.right()
                    || cy + radius < camera.top() || cy - radius > camera.bottom()) {
                continue;
            }
            graphics.pose().pushPose();
            graphics.pose().translate(cx, cy, 0);
            if (image.rotation() != 0.0) {
                graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) image.rotation()));
            }
            if (image.hasTexture()) {
                renderTexture(graphics, image.texture(), sw, sh);
            }
            if (image.hasText()) {
                renderText(graphics, font, image, sw, sh);
            }
            graphics.pose().popPose();
        }
    }

    private static void renderTexture(GuiGraphics graphics, String textureId, double sw, double sh) {
        ResourceLocation loc = ResourceLocation.tryParse(textureId);
        if (loc == null) {
            return;
        }
        if (loc.getPath().endsWith(".png")) {
            graphics.flush();
            Matrix4f pose = graphics.pose().last().pose();
            float hw = (float) (sw / 2.0);
            float hh = (float) (sh / 2.0);
            GuiBlend.begin();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, loc);
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buffer.vertex(pose, -hw, -hh, 0).uv(0f, 0f).color(1f, 1f, 1f, 1f).endVertex();
            buffer.vertex(pose, -hw, hh, 0).uv(0f, 1f).color(1f, 1f, 1f, 1f).endVertex();
            buffer.vertex(pose, hw, hh, 0).uv(1f, 1f).color(1f, 1f, 1f, 1f).endVertex();
            buffer.vertex(pose, hw, -hh, 0).uv(1f, 0f).color(1f, 1f, 1f, 1f).endVertex();
            BufferUploader.drawWithShader(buffer.end());
            GuiBlend.end();
            return;
        }
        if (BuiltInRegistries.ITEM.containsKey(loc)) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(loc));
            if (!stack.isEmpty()) {
                graphics.pose().pushPose();
                graphics.pose().scale((float) (sw / ITEM_PIXELS), (float) (sh / ITEM_PIXELS), 1f);
                graphics.renderItem(stack, -8, -8);
                graphics.flush();
                RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
                graphics.pose().popPose();
            }
        }
    }

    private static void renderText(GuiGraphics graphics, Font font, TreeImage image, double sw, double sh) {
        Component line = Component.translatableWithFallback(image.text(), image.text());
        float scale = (float) Math.max(MIN_TEXT_SCALE, sh / Math.max(1, font.lineHeight));
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1f);
        int textWidth = font.width(line);
        double boxWidth = sw / scale;
        int x = switch (image.align()) {
            case "left" -> (int) Math.round(-boxWidth / 2.0);
            case "right" -> (int) Math.round(boxWidth / 2.0 - textWidth);
            default -> -textWidth / 2;
        };
        graphics.flush();
        RenderSystem.depthMask(false);
        graphics.drawString(font, line, x, -font.lineHeight / 2, Palette.TEXT, true);
        graphics.flush();
        RenderSystem.depthMask(true);
        graphics.pose().popPose();
    }

    public static Optional<Vec2> textureDimensions(String textureId) {
        if (textureId == null || textureId.isEmpty()) {
            return Optional.empty();
        }
        return DIMENSION_CACHE.computeIfAbsent(textureId, TreeImageRenderer::loadDimensions);
    }

    private static Optional<Vec2> loadDimensions(String textureId) {
        ResourceLocation loc = ResourceLocation.tryParse(textureId);
        if (loc == null) {
            return Optional.empty();
        }
        if (loc.getPath().endsWith(".png")) {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(loc);
            if (resource.isEmpty()) {
                return Optional.empty();
            }
            try (InputStream stream = resource.get().open(); NativeImage image = NativeImage.read(stream)) {
                return Optional.of(new Vec2(image.getWidth(), image.getHeight()));
            } catch (IOException ignored) {
                return Optional.empty();
            }
        }
        if (BuiltInRegistries.ITEM.containsKey(loc)) {
            return Optional.of(new Vec2(16, 16));
        }
        return Optional.empty();
    }
}
