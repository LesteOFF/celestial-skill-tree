package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.platform.Window;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class ScreenAnchor {
    private static Frame frame;

    record Frame(Matrix4f projection, Matrix4f view, Vec3 camera, float partialTick) {
        Vector4f clip(double x, double y, double z) {
            return new Vector4f((float) x, (float) y, (float) z, 1).mul(view).mul(projection);
        }
    }

    private ScreenAnchor() {
    }

    public static Optional<Vec2> of(Vec3 world) {
        Window window = Minecraft.getInstance().getWindow();
        return project(world).filter(spot -> spot.x >= 0 && spot.y >= 0 && spot.x <= window.getGuiScaledWidth() && spot.y <= window.getGuiScaledHeight());
    }

    public static Optional<Vec2> clamped(Vec3 world) {
        Window window = Minecraft.getInstance().getWindow();
        return frame().map(seen -> {
            Vec3 near = world.subtract(seen.camera());
            Vector4f clip = seen.clip(near.x, near.y, near.z);
            float x = clip.x() / Math.abs(clip.w());
            float y = clip.y() / Math.abs(clip.w());
            float farthest = Math.max(Math.abs(x), Math.abs(y));
            float pull = farthest > 0 && (clip.w() < 0 || farthest > 1) ? 1 / farthest : 1;
            return new Vec2((x * pull + 1) / 2 * window.getGuiScaledWidth(), (1 - y * pull) / 2 * window.getGuiScaledHeight());
        });
    }

    public static Optional<Vec2> project(Vec3 world) {
        Window window = Minecraft.getInstance().getWindow();
        return frame().map(seen -> {
            Vec3 near = world.subtract(seen.camera());
            return seen.clip(near.x, near.y, near.z);
        }).filter(clip -> clip.w() > 0).map(clip -> new Vec2((clip.x() / clip.w() + 1) / 2 * window.getGuiScaledWidth(),
                (1 - clip.y() / clip.w()) / 2 * window.getGuiScaledHeight()));
    }

    public static Vec3 position(Entity entity) {
        return frame().map(seen -> entity.getPosition(seen.partialTick())).orElseGet(entity::position);
    }

    static Optional<Frame> frame() {
        return Minecraft.getInstance().level == null ? Optional.empty() : Optional.ofNullable(frame);
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            frame = new Frame(new Matrix4f(event.getProjectionMatrix()), new Matrix4f(event.getModelViewMatrix()),
                    event.getCamera().getPosition(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
    }
}
