package dev.lesteoff.celestialskilltree.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

final class ShortCamera {
    private static final double NEAREST_DEPTH = 0.1;

    private record Key(double time, double angle, double distance, double height, Vec3 target) {
        Vec3 eye() {
            double radians = Math.toRadians(angle);
            return target.add(-Math.sin(radians) * distance, height, -Math.cos(radians) * distance);
        }
    }

    private final List<Key> keys = new ArrayList<>();

    void key(double time, double angle, double distance, double height, Vec3 target) {
        keys.add(new Key(time, angle, distance, height, target));
    }

    void place(LivingEntity player, double time) {
        Key pose = poseAt(time);
        Vec3 eye = pose.eye();
        Vec3 look = pose.target().subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
        double feet = eye.y - player.getEyeHeight();
        player.setDeltaMovement(Vec3.ZERO);
        player.setPos(eye.x, feet, eye.z);
        player.xo = player.xOld = eye.x;
        player.yo = player.yOld = feet;
        player.zo = player.zOld = eye.z;
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    Optional<Vec2> project(Vec3 point, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera view = minecraft.gameRenderer.getMainCamera();
        Vec3 offset = point.subtract(view.getPosition());
        double depth = offset.dot(new Vec3(view.getLookVector()));
        if (depth < NEAREST_DEPTH) {
            return Optional.empty();
        }
        double halfHeight = depth * Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2);
        double halfWidth = halfHeight * width / height;
        double x = width / 2.0 * (1 - offset.dot(new Vec3(view.getLeftVector())) / halfWidth);
        double y = height / 2.0 * (1 - offset.dot(new Vec3(view.getUpVector())) / halfHeight);
        return Optional.of(new Vec2((float) x, (float) y));
    }

    private Key poseAt(double time) {
        int segment = 0;
        while (segment < keys.size() - 2 && time >= keys.get(segment + 1).time()) {
            segment++;
        }
        Vec3 target = new Vec3(along(segment, time, key -> key.target().x),
                along(segment, time, key -> key.target().y), along(segment, time, key -> key.target().z));
        return new Key(time, along(segment, time, Key::angle), along(segment, time, Key::distance),
                along(segment, time, Key::height), target);
    }

    private double along(int segment, double time, ToDoubleFunction<Key> value) {
        Key from = keys.get(segment);
        Key to = keys.get(segment + 1);
        double span = to.time() - from.time();
        double progress = Math.clamp((time - from.time()) / span, 0, 1);
        double squared = progress * progress;
        double cubed = squared * progress;
        return (2 * cubed - 3 * squared + 1) * value.applyAsDouble(from)
                + (cubed - 2 * squared + progress) * span * slope(segment, value)
                + (-2 * cubed + 3 * squared) * value.applyAsDouble(to)
                + (cubed - squared) * span * slope(segment + 1, value);
    }

    private double slope(int index, ToDoubleFunction<Key> value) {
        if (index == 0 || index == keys.size() - 1) {
            return 0;
        }
        double before = secant(index - 1, value);
        double after = secant(index, value);
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }

    private double secant(int segment, ToDoubleFunction<Key> value) {
        Key from = keys.get(segment);
        Key to = keys.get(segment + 1);
        return (value.applyAsDouble(to) - value.applyAsDouble(from)) / (to.time() - from.time());
    }
}
