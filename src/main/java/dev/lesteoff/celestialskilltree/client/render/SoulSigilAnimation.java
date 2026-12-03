package dev.lesteoff.celestialskilltree.client.render;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

public final class SoulSigilAnimation {
    private SoulSigilAnimation() {
    }

    public static final AnimationDefinition RISE = AnimationDefinition.Builder.withLength(2.0F)
        .addAnimation("root", new AnimationChannel(AnimationChannel.Targets.SCALE,
            new Keyframe(0.0F, KeyframeAnimations.scaleVec(1.0F, 1.0F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.5F, KeyframeAnimations.scaleVec(1.0F, 1.0F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.5625F, KeyframeAnimations.scaleVec(0.99805F, 0.99805F, 0.99805F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.625F, KeyframeAnimations.scaleVec(0.98438F, 0.98438F, 0.98438F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.6875F, KeyframeAnimations.scaleVec(0.94727F, 0.94727F, 0.94727F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.75F, KeyframeAnimations.scaleVec(0.875F, 0.875F, 0.875F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.8125F, KeyframeAnimations.scaleVec(0.75586F, 0.75586F, 0.75586F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.875F, KeyframeAnimations.scaleVec(0.57812F, 0.57812F, 0.57812F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.9375F, KeyframeAnimations.scaleVec(0.33008F, 0.33008F, 0.33008F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(2.0F, KeyframeAnimations.scaleVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("outer_ring", new AnimationChannel(AnimationChannel.Targets.ROTATION,
            new Keyframe(0.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.2F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.3F, KeyframeAnimations.degreeVec(0.0F, 0.26239F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.4F, KeyframeAnimations.degreeVec(0.0F, 2.09913F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 7.08455F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.6F, KeyframeAnimations.degreeVec(0.0F, 16.793F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.7F, KeyframeAnimations.degreeVec(0.0F, 32.79883F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.8F, KeyframeAnimations.degreeVec(0.0F, 56.67638F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.9F, KeyframeAnimations.degreeVec(0.0F, 90.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.0F, KeyframeAnimations.degreeVec(0.0F, 123.32362F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.1F, KeyframeAnimations.degreeVec(0.0F, 147.20117F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.2F, KeyframeAnimations.degreeVec(0.0F, 163.207F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.3F, KeyframeAnimations.degreeVec(0.0F, 172.91545F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.4F, KeyframeAnimations.degreeVec(0.0F, 177.90087F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.5F, KeyframeAnimations.degreeVec(0.0F, 179.73761F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.6F, KeyframeAnimations.degreeVec(0.0F, 180.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("outer_ring", new AnimationChannel(AnimationChannel.Targets.SCALE,
            new Keyframe(0.0F, KeyframeAnimations.scaleVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.05F, KeyframeAnimations.scaleVec(0.4213F, 0.4213F, 0.4213F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.1F, KeyframeAnimations.scaleVec(0.7037F, 0.7037F, 0.7037F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.15F, KeyframeAnimations.scaleVec(0.875F, 0.875F, 0.875F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.2F, KeyframeAnimations.scaleVec(0.96296F, 0.96296F, 0.96296F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.25F, KeyframeAnimations.scaleVec(0.99537F, 0.99537F, 0.99537F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.3F, KeyframeAnimations.scaleVec(1.0F, 1.0F, 1.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("inner_ring", new AnimationChannel(AnimationChannel.Targets.ROTATION,
            new Keyframe(0.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.2F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.3F, KeyframeAnimations.degreeVec(0.0F, -0.39359F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.4F, KeyframeAnimations.degreeVec(0.0F, -3.14869F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, -10.62682F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.6F, KeyframeAnimations.degreeVec(0.0F, -25.1895F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.7F, KeyframeAnimations.degreeVec(0.0F, -49.19825F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.8F, KeyframeAnimations.degreeVec(0.0F, -85.01458F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.9F, KeyframeAnimations.degreeVec(0.0F, -135.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.0F, KeyframeAnimations.degreeVec(0.0F, -184.98542F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.1F, KeyframeAnimations.degreeVec(0.0F, -220.80175F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.2F, KeyframeAnimations.degreeVec(0.0F, -244.8105F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.3F, KeyframeAnimations.degreeVec(0.0F, -259.37318F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.4F, KeyframeAnimations.degreeVec(0.0F, -266.85131F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.5F, KeyframeAnimations.degreeVec(0.0F, -269.60641F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.6F, KeyframeAnimations.degreeVec(0.0F, -270.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("inner_ring", new AnimationChannel(AnimationChannel.Targets.SCALE,
            new Keyframe(0.0F, KeyframeAnimations.scaleVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.05F, KeyframeAnimations.scaleVec(0.4213F, 0.4213F, 0.4213F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.1F, KeyframeAnimations.scaleVec(0.7037F, 0.7037F, 0.7037F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.15F, KeyframeAnimations.scaleVec(0.875F, 0.875F, 0.875F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.2F, KeyframeAnimations.scaleVec(0.96296F, 0.96296F, 0.96296F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.25F, KeyframeAnimations.scaleVec(0.99537F, 0.99537F, 0.99537F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.3F, KeyframeAnimations.scaleVec(1.0F, 1.0F, 1.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("pillar", new AnimationChannel(AnimationChannel.Targets.SCALE,
            new Keyframe(0.0F, KeyframeAnimations.scaleVec(1.0F, 1.0F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.3F, KeyframeAnimations.scaleVec(1.0F, 1.0F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.375F, KeyframeAnimations.scaleVec(1.0F, 11.79803F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.45F, KeyframeAnimations.scaleVec(1.0F, 20.80093F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.525F, KeyframeAnimations.scaleVec(1.0F, 28.17188F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.6F, KeyframeAnimations.scaleVec(1.0F, 34.07407F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.675F, KeyframeAnimations.scaleVec(1.0F, 38.67072F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.75F, KeyframeAnimations.scaleVec(1.0F, 42.125F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.825F, KeyframeAnimations.scaleVec(1.0F, 44.60012F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.9F, KeyframeAnimations.scaleVec(1.0F, 46.25926F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.975F, KeyframeAnimations.scaleVec(1.0F, 47.26562F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.05F, KeyframeAnimations.scaleVec(1.0F, 47.78241F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.125F, KeyframeAnimations.scaleVec(1.0F, 47.9728F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.2F, KeyframeAnimations.scaleVec(1.0F, 48.0F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.24F, KeyframeAnimations.scaleVec(1.0F, 47.616F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.28F, KeyframeAnimations.scaleVec(1.0F, 44.928F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.32F, KeyframeAnimations.scaleVec(1.0F, 37.632F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.36F, KeyframeAnimations.scaleVec(1.0F, 23.424F, 1.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(1.4F, KeyframeAnimations.scaleVec(1.0F, 0.0F, 1.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("rune_01", new AnimationChannel(AnimationChannel.Targets.POSITION,
            new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.4F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.44F, KeyframeAnimations.posVec(0.0F, 3.904F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.48F, KeyframeAnimations.posVec(0.0F, 6.272F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.52F, KeyframeAnimations.posVec(0.0F, 7.488F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.56F, KeyframeAnimations.posVec(0.0F, 7.936F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.6F, KeyframeAnimations.posVec(0.0F, 8.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("rune_02", new AnimationChannel(AnimationChannel.Targets.POSITION,
            new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.46F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 3.904F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.54F, KeyframeAnimations.posVec(0.0F, 6.272F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.58F, KeyframeAnimations.posVec(0.0F, 7.488F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.62F, KeyframeAnimations.posVec(0.0F, 7.936F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.66F, KeyframeAnimations.posVec(0.0F, 8.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("rune_03", new AnimationChannel(AnimationChannel.Targets.POSITION,
            new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.52F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.56F, KeyframeAnimations.posVec(0.0F, 3.904F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.6F, KeyframeAnimations.posVec(0.0F, 6.272F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.64F, KeyframeAnimations.posVec(0.0F, 7.488F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.68F, KeyframeAnimations.posVec(0.0F, 7.936F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.72F, KeyframeAnimations.posVec(0.0F, 8.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("rune_04", new AnimationChannel(AnimationChannel.Targets.POSITION,
            new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.58F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.62F, KeyframeAnimations.posVec(0.0F, 3.904F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.66F, KeyframeAnimations.posVec(0.0F, 6.272F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.7F, KeyframeAnimations.posVec(0.0F, 7.488F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.74F, KeyframeAnimations.posVec(0.0F, 7.936F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.78F, KeyframeAnimations.posVec(0.0F, 8.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("rune_05", new AnimationChannel(AnimationChannel.Targets.POSITION,
            new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.64F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.68F, KeyframeAnimations.posVec(0.0F, 3.904F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.72F, KeyframeAnimations.posVec(0.0F, 6.272F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.76F, KeyframeAnimations.posVec(0.0F, 7.488F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.8F, KeyframeAnimations.posVec(0.0F, 7.936F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.84F, KeyframeAnimations.posVec(0.0F, 8.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .addAnimation("rune_06", new AnimationChannel(AnimationChannel.Targets.POSITION,
            new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.7F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.74F, KeyframeAnimations.posVec(0.0F, 3.904F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.78F, KeyframeAnimations.posVec(0.0F, 6.272F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.82F, KeyframeAnimations.posVec(0.0F, 7.488F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.86F, KeyframeAnimations.posVec(0.0F, 7.936F, 0.0F), AnimationChannel.Interpolations.LINEAR),
            new Keyframe(0.9F, KeyframeAnimations.posVec(0.0F, 8.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)
        ))
        .build();

}
