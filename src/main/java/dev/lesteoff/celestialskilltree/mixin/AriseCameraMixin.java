package dev.lesteoff.celestialskilltree.mixin;

import dev.lesteoff.celestialskilltree.client.summon.AriseCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class AriseCameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot, float roll);

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Inject(method = "setup", at = @At("TAIL"))
    private void celestialskilltree$ariseShot(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick,
                                              CallbackInfo callback) {
        AriseCamera.shot(new AriseCamera.Pose(getPosition(), getYRot(), getXRot(), 0), partialTick).ifPresent(shot -> {
            setPosition(shot.position());
            setRotation(shot.yaw(), shot.pitch(), shot.roll());
        });
    }
}
