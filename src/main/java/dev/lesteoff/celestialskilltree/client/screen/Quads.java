package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.function.Consumer;
import java.util.function.Supplier;

final class Quads {
    private final BufferBuilder buffer;
    private final Matrix4f pose;

    private Quads(BufferBuilder buffer, Matrix4f pose) {
        this.buffer = buffer;
        this.pose = pose;
    }

    static void draw(GuiGraphics graphics, Supplier<ShaderInstance> shader, ResourceLocation texture, Consumer<Quads> drawing) {
        graphics.flush();
        Quads quads = new Quads(Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR),
                graphics.pose().last().pose());
        drawing.accept(quads);
        MeshData mesh = quads.buffer.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.setShader(shader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferUploader.drawWithShader(mesh);
        RenderSystem.disableBlend();
    }

    void add(double left, double top, double right, double bottom, double u0, double v0, double u1, double v1, int color) {
        corner(left, top, u0, v0, color);
        corner(left, bottom, u0, v1, color);
        corner(right, bottom, u1, v1, color);
        corner(right, top, u1, v0, color);
    }

    private void corner(double x, double y, double u, double v, int color) {
        buffer.addVertex(pose, (float) x, (float) y, 0).setUv((float) u, (float) v).setColor(color);
    }
}
