package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

final class ShortRecorder {
    static final int FPS = 60;
    private static final int QUEUED_FRAMES = 8;
    private static final byte[] LAST_FRAME = new byte[0];

    private record Cue(long delayMillis, Path file, float volume) {
    }

    private final Path folder;
    private final BlockingQueue<byte[]> frames = new ArrayBlockingQueue<>(QUEUED_FRAMES);
    private final List<Cue> cues = new ArrayList<>();
    private final Process encoder;
    private final Thread writer;
    private int written;

    ShortRecorder(Path folder, int width, int height) {
        this.folder = folder;
        try {
            Files.createDirectories(folder);
            encoder = ffmpeg(List.of("-f", "rawvideo", "-pix_fmt", "rgba", "-s", width + "x" + height, "-r", String.valueOf(FPS),
                    "-i", "-", "-c:v", "libx264", "-preset", "fast", "-crf", "17", "-pix_fmt", "yuv420p",
                    silentVideo().toString()), "frames.log");
        } catch (IOException unstartable) {
            throw new UncheckedIOException(unstartable);
        }
        writer = new Thread(this::pipeFrames, "short-frames");
        writer.start();
    }

    void capture(double time) {
        int due = (int) (time * FPS) + 1;
        if (due <= written) {
            return;
        }
        try (NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            ByteBuffer pixels = ByteBuffer.allocate(image.getWidth() * image.getHeight() * Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN);
            pixels.asIntBuffer().put(image.getPixelsRGBA());
            for (; written < due; written++) {
                queue(pixels.array());
            }
        }
    }

    void hear(double time, SoundInstance instance, Vec3 listener) {
        if (instance.getSource() == SoundSource.MUSIC) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        instance.resolve(minecraft.getSoundManager());
        Sound sound = instance.getSound();
        float volume = audibleVolume(instance, sound, listener);
        if (volume <= 0) {
            return;
        }
        Path file = folder.resolve("sounds").resolve(sound.getPath().getNamespace() + "_" + sound.getPath().getPath().replace('/', '_'));
        try (InputStream source = minecraft.getResourceManager().open(sound.getPath())) {
            Files.createDirectories(file.getParent());
            Files.copy(source, file, StandardCopyOption.REPLACE_EXISTING);
            cues.add(new Cue(Math.round(time * 1000), file, volume));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    Path finish() {
        queue(LAST_FRAME);
        Path result = folder.resolve("short.mp4");
        try {
            writer.join();
            encoder.waitFor();
            if (cues.isEmpty()) {
                Files.copy(silentVideo(), result, StandardCopyOption.REPLACE_EXISTING);
            } else {
                ffmpeg(mixArguments(result), "mix.log").waitFor();
            }
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        return result;
    }

    private static float audibleVolume(SoundInstance instance, Sound sound, Vec3 listener) {
        float volume = Math.min(1, instance.getVolume());
        if (instance.isRelative() || instance.getAttenuation() != SoundInstance.Attenuation.LINEAR) {
            return volume;
        }
        double range = Math.max(instance.getVolume(), 1) * sound.getAttenuationDistance();
        double distance = listener.distanceTo(new Vec3(instance.getX(), instance.getY(), instance.getZ()));
        return volume * (float) Math.max(0, 1 - distance / range);
    }

    private List<String> mixArguments(Path result) {
        List<String> arguments = new ArrayList<>(List.of("-i", silentVideo().toString()));
        StringBuilder filter = new StringBuilder();
        StringBuilder inputs = new StringBuilder();
        for (int index = 0; index < cues.size(); index++) {
            Cue cue = cues.get(index);
            arguments.addAll(List.of("-i", cue.file().toString()));
            filter.append(String.format(Locale.ROOT, "[%d:a]aresample=48000,aformat=channel_layouts=stereo,adelay=%d:all=1,volume=%.3f[s%d];",
                    index + 1, cue.delayMillis(), cue.volume(), index));
            inputs.append("[s").append(index).append(']');
        }
        filter.append(inputs).append("amix=inputs=").append(cues.size()).append(":normalize=0,alimiter,apad[mix]");
        arguments.addAll(List.of("-filter_complex", filter.toString(), "-map", "0:v", "-map", "[mix]",
                "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-shortest", result.toString()));
        return arguments;
    }

    private Process ffmpeg(List<String> arguments, String log) throws IOException {
        List<String> command = new ArrayList<>(List.of("ffmpeg", "-v", "error", "-y"));
        command.addAll(arguments);
        return new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(folder.resolve(log).toFile()).start();
    }

    private Path silentVideo() {
        return folder.resolve("silent.mp4");
    }

    private void queue(byte[] frame) {
        try {
            frames.put(frame);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void pipeFrames() {
        try (OutputStream pipe = encoder.getOutputStream()) {
            for (byte[] frame = frames.take(); frame != LAST_FRAME; frame = frames.take()) {
                pipe.write(frame);
            }
        } catch (IOException broken) {
            throw new UncheckedIOException(broken);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
