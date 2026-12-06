package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
final class QaVideo {
    private static final int FRAMES_PER_SECOND = 30;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private static final int FINISH_SECONDS = 60;
    private static final String DIRECTORY = "videos";
    private static Recording recording;

    private QaVideo() {
    }

    static void start(String name) {
        stop();
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        recording = new Recording(videoDirectory().resolve(name + ".mp4"), target.width, target.height);
    }

    static boolean stop() {
        if (recording == null) {
            return false;
        }
        Recording finished = recording;
        recording = null;
        return finished.finish();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (recording != null) {
            recording.capture(Minecraft.getInstance().getMainRenderTarget());
        }
    }

    private static Path videoDirectory() {
        Path directory = Minecraft.getInstance().gameDirectory.toPath().resolve(DIRECTORY);
        try {
            return Files.createDirectories(directory);
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }

    private static final class Recording {
        private final Path file;
        private final int width;
        private final int height;
        private final Process encoder;
        private final OutputStream frames;
        private final ExecutorService writer = Executors.newSingleThreadExecutor();
        private final long startedAt = System.nanoTime();
        private long written;

        private Recording(Path file, int width, int height) {
            this.file = file;
            this.width = width;
            this.height = height;
            try {
                encoder = new ProcessBuilder(command(file, width, height))
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(file.resolveSibling(file.getFileName() + ".log").toFile())
                        .start();
            } catch (IOException missingEncoder) {
                throw new UncheckedIOException("ffmpeg must be on the PATH to record QA videos", missingEncoder);
            }
            frames = encoder.getOutputStream();
            CelestialSkillTree.LOGGER.info("recording {} at {}x{}", file, width, height);
        }

        private static List<String> command(Path file, int width, int height) {
            return List.of("ffmpeg", "-y", "-loglevel", "warning", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", width + "x" + height,
                    "-framerate", String.valueOf(FRAMES_PER_SECOND), "-i", "-", "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "18", "-pix_fmt", "yuv420p", file.toString());
        }

        private void capture(RenderTarget target) {
            long due = (System.nanoTime() - startedAt) * FRAMES_PER_SECOND / NANOS_PER_SECOND + 1;
            if (due <= written || target.width != width || target.height != height) {
                return;
            }
            long copies = due - written;
            written = due;
            byte[] frame = pixels(target);
            writer.execute(() -> write(frame, copies));
        }

        private static byte[] pixels(RenderTarget target) {
            try (NativeImage image = Screenshot.takeScreenshot(target)) {
                int[] rgba = image.getPixelsRGBA();
                ByteBuffer bytes = ByteBuffer.allocate(rgba.length * Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN);
                bytes.asIntBuffer().put(rgba);
                return bytes.array();
            }
        }

        private void write(byte[] frame, long copies) {
            try {
                for (long copy = 0; copy < copies; copy++) {
                    frames.write(frame);
                }
            } catch (IOException brokenPipe) {
                CelestialSkillTree.LOGGER.error("ffmpeg stopped taking frames for {}", file, brokenPipe);
            }
        }

        private boolean finish() {
            writer.execute(this::closeFrames);
            writer.shutdown();
            try {
                boolean drained = writer.awaitTermination(FINISH_SECONDS, TimeUnit.SECONDS);
                boolean encoded = encoder.waitFor(FINISH_SECONDS, TimeUnit.SECONDS) && encoder.exitValue() == 0;
                CelestialSkillTree.LOGGER.info("recorded {} frames into {}", written, file);
                return drained && encoded && Files.size(file) > 0;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            } catch (IOException missing) {
                return false;
            }
        }

        private void closeFrames() {
            try {
                frames.close();
            } catch (IOException alreadyClosed) {
                CelestialSkillTree.LOGGER.warn("could not close the frame pipe of {}", file, alreadyClosed);
            }
        }
    }
}
