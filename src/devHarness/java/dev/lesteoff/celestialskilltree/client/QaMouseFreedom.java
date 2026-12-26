package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class QaMouseFreedom {
    private static final boolean AUTOMATED = Boolean.getBoolean("celestialskilltree.visualqa")
            || Boolean.getBoolean("celestialskilltree.gallery")
            || Boolean.getBoolean("celestialskilltree.media")
            || Boolean.getBoolean("celestialskilltree.legendarytabs")
            || Boolean.getBoolean("celestialskilltree.atlas")
            || Boolean.getBoolean("celestialskilltree.renderbench")
            || System.getProperty("celestialskilltree.mpqa") != null;
    private static boolean configured;

    private QaMouseFreedom() {
    }

    @SubscribeEvent
    public static void beforeFrame(RenderFrameEvent.Pre event) {
        keepFree();
    }

    @SubscribeEvent
    public static void beforeTick(ClientTickEvent.Pre event) {
        keepFree();
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        keepFree();
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        keepFree();
    }

    private static void keepFree() {
        if (!AUTOMATED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.options == null) {
            return;
        }
        minecraft.options.pauseOnLostFocus = false;
        minecraft.setWindowActive(false);
        if (minecraft.mouseHandler != null && minecraft.mouseHandler.isMouseGrabbed()) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (minecraft.getWindow() != null) {
            long handle = minecraft.getWindow().getWindow();
            if (!configured) {
                configured = true;
                GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
            }
            if (GLFW.glfwGetInputMode(handle, GLFW.GLFW_CURSOR) != GLFW.GLFW_CURSOR_NORMAL) {
                GLFW.glfwSetInputMode(handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            }
        }
    }
}
