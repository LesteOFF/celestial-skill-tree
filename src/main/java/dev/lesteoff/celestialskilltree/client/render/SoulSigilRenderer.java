package dev.lesteoff.celestialskilltree.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.entity.SoulSigil;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class SoulSigilRenderer extends EntityRenderer<SoulSigil> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID,
            "textures/entity/soul_sigil.png");
    private static final RenderType GLOW = RenderType.eyes(TEXTURE);

    private final SoulSigilModel model;

    public SoulSigilRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new SoulSigilModel(context.bakeLayer(SoulSigilModel.LAYER_LOCATION));
    }

    @Override
    public void render(SoulSigil sigil, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        float age = sigil.tickCount + partialTick;
        if (age >= SoulSigil.LIFETIME_TICKS) {
            return;
        }

        model.setupAnim(sigil, 0, 0, age, 0, 0);
        pose.pushPose();
        pose.scale(-1, -1, 1);
        model.renderToBuffer(pose, buffers.getBuffer(GLOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                0xFF000000 | sigil.color());
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(SoulSigil sigil) {
        return TEXTURE;
    }
}
