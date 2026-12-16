package dev.lesteoff.celestialskilltree.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class FrameRecorder {
    static final String MEDIA_DIRECTORY = "media";

    private static final AtomicInteger PENDING_WRITES = new AtomicInteger();
    private static Path folder;
    private static int remaining;
    private static int every;
    private static int tick;
    private static int written;
    private static final List<String> cursorLines = new ArrayList<>();
    private static double cursorX = -1;
    private static double cursorY = -1;
    private static boolean cursorDown;

    private FrameRecorder() {
    }

    static void start(String name, int frames, int captureEvery) {
        folder = Minecraft.getInstance().gameDirectory.toPath().resolve(MEDIA_DIRECTORY).resolve(name);
        clear(folder);
        remaining = frames;
        every = captureEvery;
        tick = 0;
        written = 0;
        cursorLines.clear();
        cursorX = -1;
        cursorY = -1;
    }

    public static void cursor(double windowX, double windowY, boolean down) {
        cursorX = windowX;
        cursorY = windowY;
        cursorDown = down;
    }

    static boolean done() {
        return remaining == 0 && PENDING_WRITES.get() == 0;
    }

    static int frameCount(String name) {
        Path frames = Minecraft.getInstance().gameDirectory.toPath().resolve(MEDIA_DIRECTORY).resolve(name);
        try (Stream<Path> files = Files.list(frames)) {
            return (int) files.count();
        } catch (IOException missing) {
            return 0;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (remaining == 0 || tick++ % every != 0) {
            return;
        }
        NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        if (cursorX >= 0) {
            cursorLines.add(written + "," + Math.round(cursorX) + "," + Math.round(cursorY) + "," + cursorDown);
        }
        Path file = folder.resolve(String.format("frame_%04d.png", written++));
        remaining--;
        if (remaining == 0 && !cursorLines.isEmpty()) {
            writeCursor();
        }
        PENDING_WRITES.incrementAndGet();
        Util.ioPool().execute(() -> {
            try (image) {
                image.writeToFile(file);
            } catch (IOException unwritable) {
                CelestialSkillTree.LOGGER.error("could not write frame {}", file, unwritable);
            } finally {
                PENDING_WRITES.decrementAndGet();
            }
        });
    }

    private static void writeCursor() {
        try {
            Files.write(folder.resolveSibling(folder.getFileName() + "_cursor.csv"), cursorLines);
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }

    private static void clear(Path directory) {
        try {
            if (Files.exists(directory)) {
                try (Stream<Path> files = Files.list(directory)) {
                    for (Path file : files.toList()) {
                        Files.delete(file);
                    }
                }
            }
            Files.createDirectories(directory);
        } catch (IOException unclearable) {
            throw new UncheckedIOException(unclearable);
        }
    }
}
