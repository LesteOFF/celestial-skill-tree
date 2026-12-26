package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;

import java.util.function.Consumer;

final class Snapshot {
    private static final float NEAR = 1000;
    private static TextureTarget canvas;

    private Snapshot() {
    }

    static NativeImage of(int side, Consumer<GuiGraphics> drawing) {
        Minecraft minecraft = Minecraft.getInstance();
        if (canvas == null) {
            canvas = new TextureTarget(side, side, true, Minecraft.ON_OSX);
        } else if (canvas.width != side) {
            canvas.resize(side, side, Minecraft.ON_OSX);
        }
        canvas.setClearColor(0, 0, 0, 0);
        canvas.clear(Minecraft.ON_OSX);
        canvas.bindWrite(true);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, side, side, 0, NEAR, ClientHooks.getGuiFarPlane()), VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        try {
            GuiGraphics graphics = new GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource());
            drawing.accept(graphics);
            graphics.flush();
            return read(side);
        } finally {
            RenderSystem.restoreProjectionMatrix();
            minecraft.getMainRenderTarget().bindWrite(true);
            RenderSystem.setShaderColor(1, 1, 1, Ink.alpha());
        }
    }

    private static NativeImage read(int side) {
        NativeImage image = new NativeImage(side, side, false);
        RenderSystem.bindTexture(canvas.getColorTextureId());
        image.downloadTexture(0, false);
        image.flipY();
        return image;
    }
}
