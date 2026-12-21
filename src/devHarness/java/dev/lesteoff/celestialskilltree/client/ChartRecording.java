package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.SkillTreeScreen;
import dev.lesteoff.celestialskilltree.client.screen.TreeScreenQa;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.nio.file.Path;
import java.util.function.Consumer;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class ChartRecording {
    private static ShortRecorder recorder;
    private static int frame;
    private static double duration;
    private static Consumer<SkillTreeScreen> director = screen -> {
    };

    private ChartRecording() {
    }

    static SkillTreeScreen open(int width, int height, double revealEnd) {
        frame = 0;
        TreeScreenQa.paceReveal(1.0, ChartRecording::time);
        recorder = new ShortRecorder(folder(), width, height);
        SkillTreeScreen screen = new SkillTreeScreen();
        Minecraft.getInstance().setScreen(screen);
        VisualQa.hideTutorial();
        TreeScreenQa.hoverNothing(screen);
        TreeScreenQa.fit(screen);
        double speed = Math.max(1.0, TreeScreenQa.revealRadius(screen) / (revealEnd - TreeScreenQa.revealGrowSeconds()));
        TreeScreenQa.paceReveal(speed, ChartRecording::time);
        return screen;
    }

    static void direct(double seconds, Consumer<SkillTreeScreen> perFrame) {
        duration = seconds;
        director = perFrame;
    }

    static boolean done() {
        return time() >= duration;
    }

    static double time() {
        return (double) frame / ShortRecorder.FPS;
    }

    static Path finish() {
        if (recorder == null) {
            return null;
        }
        Path result = recorder.finish();
        recorder = null;
        return result;
    }

    static void cleanup() {
        finish();
        TreeScreenQa.restoreReveal();
    }

    static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve(FrameRecorder.MEDIA_DIRECTORY).resolve("short");
    }

    @SubscribeEvent
    public static void beforeFrame(RenderFrameEvent.Pre event) {
        if (recorder != null && Minecraft.getInstance().screen instanceof SkillTreeScreen screen) {
            director.accept(screen);
        }
    }

    @SubscribeEvent
    public static void afterFrame(RenderFrameEvent.Post event) {
        if (recorder != null && !done()) {
            recorder.capture((frame + 0.5) / ShortRecorder.FPS);
            frame++;
        }
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (recorder != null && event.getSound() != null) {
            Vec3 listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            recorder.hear(time(), event.getSound(), listener);
        }
    }
}
